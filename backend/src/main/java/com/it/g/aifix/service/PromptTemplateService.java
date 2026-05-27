package com.it.g.aifix.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Prompt 模板加载与渲染服务。
 * <p>
 * 启动时从 classpath:prompts/ 目录加载所有 .txt 模板文件，
 * 文件名（去掉扩展名）作为模板 key。支持 {{variable}} 占位符替换。
 * </p>
 */
@Service
public class PromptTemplateService {

    private static final Logger log = LoggerFactory.getLogger(PromptTemplateService.class);
    private static final String TEMPLATE_LOCATION = "classpath:prompts/*.txt";

    private final Map<String, String> templates = new ConcurrentHashMap<>();

    @PostConstruct
    public void loadTemplates() {
        try {
            PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
            Resource[] resources = resolver.getResources(TEMPLATE_LOCATION);
            for (Resource resource : resources) {
                String filename = resource.getFilename();
                if (filename == null || !filename.endsWith(".txt")) {
                    continue;
                }
                String templateName = filename.substring(0, filename.length() - 4);
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
                    String content = reader.lines().collect(Collectors.joining("\n"));
                    templates.put(templateName, content);
                    log.info("已加载 Prompt 模板: {}", templateName);
                } catch (Exception e) {
                    log.warn("加载 Prompt 模板 '{}' 失败，已跳过: {}", filename, e.getMessage());
                }
            }
            log.info("Prompt 模板加载完成，共 {} 个模板", templates.size());
        } catch (Exception e) {
            log.warn("扫描 Prompt 模板目录失败，将使用代码中的默认值: {}", e.getMessage());
        }
    }

    /**
     * 渲染模板，将 {{variable}} 替换为对应值。
     *
     * @param templateName 模板名（不含 .txt 扩展名）
     * @param variables    变量映射
     * @return 渲染后的文本；模板不存在时返回 null
     */
    public String render(String templateName, Map<String, String> variables) {
        String template = templates.get(templateName);
        if (template == null) {
            log.warn("Prompt 模板 '{}' 未找到，返回 null", templateName);
            return null;
        }
        if (variables == null || variables.isEmpty()) {
            return template;
        }
        String result = template;
        for (Map.Entry<String, String> entry : variables.entrySet()) {
            result = result.replace(
                    "{{" + entry.getKey() + "}}",
                    entry.getValue() == null ? "" : entry.getValue());
        }
        return result;
    }

    /**
     * 渲染模板，模板不存在时返回 fallback 默认值。
     */
    public String renderOrDefault(String templateName, Map<String, String> variables, String fallback) {
        String result = render(templateName, variables);
        return result != null ? result : fallback;
    }

    /**
     * 创建一个不加载任何模板的空实例，适用于测试场景。
     */
    public static PromptTemplateService empty() {
        return new PromptTemplateService();
    }
}
