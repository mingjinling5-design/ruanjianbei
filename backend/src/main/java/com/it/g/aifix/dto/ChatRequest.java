package com.it.g.aifix.dto;

import jakarta.validation.constraints.NotBlank;

import java.util.ArrayList;
import java.util.List;

public class ChatRequest {

    private String conversationId;

    @NotBlank
    private String prompt;

    private Long deviceId;
    private Boolean useKnowledge;
    private Integer topK;
    private Integer imageTopK;
    private Long workOrderId;
    private String imageUrl;
    private List<String> imageUrls;

    public ChatRequest() {
    }

    public ChatRequest(String conversationId, String prompt, Long deviceId,
                       Boolean useKnowledge, Integer topK, Integer imageTopK,
                       Long workOrderId, String imageUrl, List<String> imageUrls) {
        this.conversationId = conversationId;
        this.prompt = prompt;
        this.deviceId = deviceId;
        this.useKnowledge = useKnowledge;
        this.topK = topK;
        this.imageTopK = imageTopK;
        this.workOrderId = workOrderId;
        this.imageUrl = imageUrl;
        this.imageUrls = imageUrls;
    }

    public String getConversationId() {
        return conversationId;
    }

    public void setConversationId(String conversationId) {
        this.conversationId = conversationId;
    }

    public String getPrompt() {
        return prompt;
    }

    public void setPrompt(String prompt) {
        this.prompt = prompt;
    }

    public Long getDeviceId() {
        return deviceId;
    }

    public void setDeviceId(Long deviceId) {
        this.deviceId = deviceId;
    }

    public Boolean getUseKnowledge() {
        return useKnowledge;
    }

    public void setUseKnowledge(Boolean useKnowledge) {
        this.useKnowledge = useKnowledge;
    }

    public Integer getTopK() {
        return topK;
    }

    public void setTopK(Integer topK) {
        this.topK = topK;
    }

    public Integer getImageTopK() {
        return imageTopK;
    }

    public void setImageTopK(Integer imageTopK) {
        this.imageTopK = imageTopK;
    }

    public Long getWorkOrderId() {
        return workOrderId;
    }

    public void setWorkOrderId(Long workOrderId) {
        this.workOrderId = workOrderId;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public List<String> getImageUrls() {
        return imageUrls;
    }

    public void setImageUrls(List<String> imageUrls) {
        this.imageUrls = imageUrls;
    }

    /**
     * 合并 imageUrl 和 imageUrls 为统一的列表，去重并保持顺序。
     */
    public List<String> allImageUrls() {
        List<String> all = new ArrayList<>();
        if (imageUrl != null && !imageUrl.isBlank()) {
            all.add(imageUrl.strip());
        }
        if (imageUrls != null) {
            for (String url : imageUrls) {
                if (url != null && !url.isBlank()) {
                    String stripped = url.strip();
                    if (!all.contains(stripped)) {
                        all.add(stripped);
                    }
                }
            }
        }
        return all;
    }
}
