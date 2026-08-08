package com.it.g.aifix.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "aifix.document-image")
public record DocumentImageFilterProperties(
        Boolean enabled,
        Integer minWidth,
        Integer minHeight,
        Integer minArea,
        Boolean dedupeEnabled
) {

    public boolean resolvedEnabled() {
        return enabled == null || enabled;
    }

    public int resolvedMinWidth() {
        return minWidth == null || minWidth <= 0 ? 64 : minWidth;
    }

    public int resolvedMinHeight() {
        return minHeight == null || minHeight <= 0 ? 64 : minHeight;
    }

    public int resolvedMinArea() {
        return minArea == null || minArea <= 0 ? 64 * 64 : minArea;
    }

    public boolean resolvedDedupeEnabled() {
        return dedupeEnabled == null || dedupeEnabled;
    }
}