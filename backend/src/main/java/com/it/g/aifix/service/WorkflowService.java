package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.entity.SopTemplate;
import com.it.g.aifix.dto.ChatGenerationOptions;
import com.it.g.aifix.mapper.SopTemplateMapper;
import com.it.g.aifix.service.model.LanguageModelService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Service
public class WorkflowService {

    private static final Logger log = LoggerFactory.getLogger(WorkflowService.class);
    private static final long GUIDE_MODEL_TIMEOUT_SECONDS = 6L;

    private final SopTemplateMapper sopTemplateMapper;
    private final ObjectMapper objectMapper;
    private final LanguageModelService languageModelService;
    private final PromptTemplateService promptTemplateService;

    public WorkflowService(
            SopTemplateMapper sopTemplateMapper,
            ObjectMapper objectMapper,
            LanguageModelService languageModelService,
            PromptTemplateService promptTemplateService
    ) {
        this.sopTemplateMapper = sopTemplateMapper;
        this.objectMapper = objectMapper;
        this.languageModelService = languageModelService;
        this.promptTemplateService = promptTemplateService;
    }

    public List<Map<String, String>> repairSteps() {
        List<SopTemplate> templates = sopTemplateMapper.selectList(
                new LambdaQueryWrapper<SopTemplate>()
                        .eq(SopTemplate::getDeleted, 0)
                        .eq(SopTemplate::getTemplateStatus, 1)
                        .orderByAsc(SopTemplate::getId));
        if (templates.isEmpty()) {
            return List.of();
        }
        List<Map<String, String>> steps = new ArrayList<>();
        for (SopTemplate template : templates) {
            List<Map<String, Object>> contentSteps = parseContentJson(template.getContentJson());
            if (contentSteps.isEmpty()) {
                Map<String, String> step = new LinkedHashMap<>();
                step.put("title", template.getTitle() != null ? template.getTitle() : "");
                step.put("risk", template.getInspectionLevel() != null ? template.getInspectionLevel() : "\u4f4e");
                step.put("content", "SOP\u6a21\u677f: " + template.getTemplateCode());
                step.put("tip", "");
                steps.add(step);
            } else {
                for (Map<String, Object> cs : contentSteps) {
                    Map<String, String> step = new LinkedHashMap<>();
                    step.put("title", String.valueOf(cs.getOrDefault("title", template.getTitle())));
                    step.put("risk", String.valueOf(cs.getOrDefault("risk", template.getInspectionLevel() != null ? template.getInspectionLevel() : "\u4f4e")));
                    step.put("content", String.valueOf(cs.getOrDefault("content", "")));
                    step.put("tip", String.valueOf(cs.getOrDefault("tip", "")));
                    steps.add(step);
                }
            }
        }
        return steps;
    }

    public List<Map<String, Object>> generateGuide(Map<String, Object> body) {
        String basis = body == null ? "" : String.valueOf(body.getOrDefault("basis", "\u8bbe\u5907\u6545\u969c"));
        String deviceModel = body == null ? "" : String.valueOf(body.getOrDefault("deviceModel", ""));

        String prompt = promptTemplateService.render("guide_generation",
                Map.of("basis", basis, "device_model", deviceModel));

        if (prompt == null) {
            prompt = "\u4f60\u662f\u4e00\u540d\u5de5\u4e1a\u8bbe\u5907\u68c0\u4fee\u4e13\u5bb6\u3002\u8bf7\u6839\u636e\u4ee5\u4e0b\u6545\u969c\u4fe1\u606f\uff0c\u751f\u6210\u6807\u51c6\u5316\u7ef4\u4fee\u6307\u5357\u6b65\u9aa4\uff0c\u4ee5JSON\u6570\u7ec4\u683c\u5f0f\u8fd4\u56de\u3002\n"
                    + "\u6bcf\u6b65\u5305\u542b\u5b57\u6bb5\uff1atitle\uff08\u6b65\u9aa4\u6807\u9898\uff09\u3001risk\uff08\u98ce\u9669\u7b49\u7ea7\uff1a\u9ad8/\u4e2d/\u4f4e\uff09\u3001content\uff08\u8be6\u7ec6\u64cd\u4f5c\u5185\u5bb9\uff09\u3001tip\uff08\u5b89\u5168\u63d0\u793a\uff09\u3002\n"
                    + "\u8fd4\u56de4-6\u6b65\uff0c\u53ea\u8fd4\u56deJSON\u6570\u7ec4\uff0c\u4e0d\u8981\u5176\u4ed6\u6587\u5b57\u3002\n\n"
                    + "\u6545\u969c\u63cf\u8ff0\uff1a" + basis + "\n"
                    + "\u8bbe\u5907\u578b\u53f7\uff1a" + deviceModel;
        }

        final String guidePrompt = prompt;
        CompletableFuture<String> guideFuture = CompletableFuture.supplyAsync(() -> languageModelService.chatWithoutTrace(guidePrompt, ChatGenerationOptions.none()));
        try {
            String llmResult = guideFuture.get(GUIDE_MODEL_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            List<Map<String, Object>> steps = parseGuideSteps(llmResult, basis);
            if (!steps.isEmpty()) {
                return steps;
            }
        } catch (TimeoutException e) {
            guideFuture.cancel(true);
            log.warn("generateGuide LLM\u8c03\u7528\u8d85\u65f6\uff0c\u5df2\u8fd4\u56de\u6f14\u793a\u5feb\u901fSOP");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("generateGuide LLM\u8c03\u7528\u88ab\u4e2d\u65ad\uff0c\u5df2\u8fd4\u56de\u6f14\u793a\u5feb\u901fSOP");
        } catch (Exception e) {
            log.warn("generateGuide LLM\u8c03\u7528\u5931\u8d25: {}", e.getMessage());
        }

        List<Map<String, Object>> fallback = new ArrayList<>();
        Map<String, Object> step1 = new LinkedHashMap<>();
        step1.put("id", "guide-1");
        step1.put("index", 1);
        step1.put("title", "\u505c\u673a\u65ad\u7535");
        step1.put("risk", "\u9ad8");
        step1.put("content", "\u5148\u6267\u884c\u505c\u673a\u65ad\u7535\u5e76\u6302\u724c\u4e0a\u9501\u3002\u4f9d\u636e\uff1a" + basis);
        step1.put("tip", "\u7981\u6b62\u5e26\u7535\u5f00\u76d6\u3002");
        step1.put("required", true);
        step1.put("safetyChecks", List.of("\u8bbe\u5907\u5df2\u505c\u673a", "\u4e3b\u7535\u6e90\u5df2\u65ad\u5f00", "\u6302\u724c\u4e0a\u9501\u5df2\u5b8c\u6210"));
        step1.put("status", "current");
        fallback.add(step1);

        Map<String, Object> step2 = new LinkedHashMap<>();
        step2.put("id", "guide-2");
        step2.put("index", 2);
        step2.put("title", "\u6545\u969c\u7801\u590d\u6838");
        step2.put("risk", "\u4e2d");
        step2.put("content", "\u590d\u6838\u62a5\u8b66\u8bb0\u5f55\u4e0e\u8bbe\u5907\u8fd0\u884c\u53c2\u6570\u3002");
        step2.put("tip", "\u4fdd\u7559\u539f\u59cb\u65e5\u5fd7\u3002");
        step2.put("required", true);
        step2.put("measurementFields", List.of(Map.of("name", "\u62a5\u8b66\u7801/\u5173\u952e\u53c2\u6570", "unit", "", "required", true)));
        step2.put("status", "locked");
        fallback.add(step2);

        Map<String, Object> step3 = new LinkedHashMap<>();
        step3.put("id", "guide-3");
        step3.put("index", 3);
        step3.put("title", "\u5173\u952e\u90e8\u4ef6\u68c0\u67e5");
        step3.put("risk", "\u4e2d");
        step3.put("content", "\u68c0\u67e5\u98ce\u6247\u3001\u6ee4\u7f51\u3001\u8f74\u627f\u548c\u6e29\u5ea6\u4f20\u611f\u5668\u3002");
        step3.put("tip", "\u5148\u5916\u89c2\u540e\u6d4b\u91cf\u3002");
        step3.put("required", true);
        step3.put("status", "locked");
        fallback.add(step3);

        Map<String, Object> step4 = new LinkedHashMap<>();
        step4.put("id", "guide-4");
        step4.put("index", 4);
        step4.put("title", "\u8bd5\u8fd0\u884c\u5f52\u6863");
        step4.put("risk", "\u4f4e");
        step4.put("content", "\u590d\u4f4d\u540e\u8bd5\u8fd0\u884c\u5e76\u8bb0\u5f55\u7ed3\u679c\u3002");
        step4.put("tip", "\u8fde\u7eed\u89c2\u5bdf\u4e0d\u5c11\u4e8e 10 \u5206\u949f\u3002");
        step4.put("required", true);
        step4.put("measurementFields", List.of(Map.of("name", "\u590d\u6d4b\u7ed3\u8bba", "unit", "", "required", true)));
        step4.put("status", "locked");
        fallback.add(step4);

        return fallback;
    }

    private List<Map<String, Object>> parseContentJson(String contentJson) {
        if (contentJson == null || contentJson.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(contentJson, new TypeReference<List<Map<String, Object>>>() {});
        } catch (Exception e) {
            log.debug("SOP contentJson\u89e3\u6790\u5931\u8d25: {}", e.getMessage());
            return List.of();
        }
    }

    private List<Map<String, Object>> parseGuideSteps(String llmResult, String basis) {
        if (llmResult == null || llmResult.isBlank()) {
            return List.of();
        }
        try {
            String json = extractJsonArray(llmResult);
            List<Map<String, Object>> rawSteps = objectMapper.readValue(json, new TypeReference<List<Map<String, Object>>>() {});
            List<Map<String, Object>> steps = new ArrayList<>();
            for (int i = 0; i < rawSteps.size(); i++) {
                Map<String, Object> raw = rawSteps.get(i);
                Map<String, Object> step = new LinkedHashMap<>();
                step.put("id", "guide-" + (i + 1));
                step.put("index", i + 1);
                step.put("title", String.valueOf(raw.getOrDefault("title", "\u6b65\u9aa4" + (i + 1))));
                step.put("risk", String.valueOf(raw.getOrDefault("risk", "\u4e2d")));
                step.put("content", String.valueOf(raw.getOrDefault("content", "")));
                step.put("tip", String.valueOf(raw.getOrDefault("tip", "")));
                step.put("required", raw.getOrDefault("required", Boolean.TRUE));
                step.put("safetyChecks", raw.getOrDefault("safetyChecks", List.of()));
                step.put("measurementFields", raw.getOrDefault("measurementFields", List.of()));
                step.put("status", i == 0 ? "current" : "locked");
                steps.add(step);
            }
            return steps;
        } catch (Exception e) {
            log.debug("generateGuide LLM\u7ed3\u679c\u89e3\u6790\u5931\u8d25: {}", e.getMessage());
            return List.of();
        }
    }

    private String extractJsonArray(String text) {
        int start = text.indexOf('[');
        int end = text.lastIndexOf(']');
        if (start >= 0 && end > start) {
            return text.substring(start, end + 1);
        }
        return text;
    }
}
