package com.it.g.aifix.service.ai.image;

public class NoopImageDescriptionService implements ImageDescriptionService {

    @Override
    public String describe(String imageUrl, String prompt) {
        return "";
    }
}
