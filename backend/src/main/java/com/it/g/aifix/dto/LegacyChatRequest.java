package com.it.g.aifix.dto;

import java.util.ArrayList;
import java.util.List;

public class LegacyChatRequest {

    private String conversationId;
    private String question;
    private String prompt;
    private Long deviceId;
    private Boolean useKnowledge;
    private Integer topK;
    private Integer imageTopK;
    private Boolean returnEvidence;
    private String imageUrl;
    private List<String> imageUrls;

    public String normalizedPrompt() {
        String value = firstNonBlank(question, prompt);
        return value == null ? "" : value;
    }

    public String getConversationId() {
        return conversationId;
    }

    public void setConversationId(String conversationId) {
        this.conversationId = conversationId;
    }

    public String getQuestion() {
        return question;
    }

    public void setQuestion(String question) {
        this.question = question;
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

    public Boolean getReturnEvidence() {
        return returnEvidence;
    }

    public void setReturnEvidence(Boolean returnEvidence) {
        this.returnEvidence = returnEvidence;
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

    private String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first.strip();
        }
        if (second != null && !second.isBlank()) {
            return second.strip();
        }
        return null;
    }
}
