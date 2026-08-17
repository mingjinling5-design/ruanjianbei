package com.it.g.aifix.service.ai.image;

import com.it.g.aifix.service.PromptTemplateService;
import com.it.g.aifix.service.model.OpenAiCompatibleModelService;

public class OpenAiImageDescriptionService implements ImageDescriptionService {

    private static final String FALLBACK_IMAGE_DESCRIPTION_PROMPT = """
            你是专业的设备维修技术文档工程师，请为这张维修手册图片生成详细、结构化、可检索的技术描述。
            要求：
            1. 说明图片类型：部件爆炸图、安装位置图、步骤示意图、标记图、扭矩图、接线图、警示图或其他。
            2. 描述图片中的部件、编号、箭头、标记、文字、方向和相对位置。
            3. 提取维修相关信息：部件编号与名称、安装方向、对齐标记、拆装顺序、拧紧顺序、扭矩参数、间隙参数、警示信息。
            4. 不确定的信息要标注"不确定"，不得编造。
             5. 输出格式：
             图片类型：...
             核心内容：...
             关键信息：
            - ...
             可检索关键词：
            - ...
             6. 硬性规则：若图片是数据表（温度-阻值、扭矩、故障代码、参数、接线端子等），
             必须在关键信息中用管道 Markdown 表格完整转录每一行每一列数值，
             严禁用示例行概括或跳过任何行。
            """;

    private final OpenAiCompatibleModelService openAiCompatibleModelService;
    private final PromptTemplateService promptTemplateService;
    private final String model;

    public OpenAiImageDescriptionService(
            OpenAiCompatibleModelService openAiCompatibleModelService,
            PromptTemplateService promptTemplateService,
            String model
    ) {
        this.openAiCompatibleModelService = openAiCompatibleModelService;
        this.promptTemplateService = promptTemplateService;
        this.model = model;
    }

    @Override
    public String describe(String imageUrl, String prompt) {
        String finalPrompt = prompt == null || prompt.isBlank()
                ? resolveImageDescriptionPrompt()
                : prompt.strip();
        return openAiCompatibleModelService.extractTextFromImage(imageUrl, finalPrompt, model);
    }

    private String resolveImageDescriptionPrompt() {
        return promptTemplateService != null
                ? promptTemplateService.renderOrDefault("image_description", null, FALLBACK_IMAGE_DESCRIPTION_PROMPT)
                : FALLBACK_IMAGE_DESCRIPTION_PROMPT;
    }
}
