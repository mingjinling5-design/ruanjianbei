package com.it.g.aifix.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "aifix.storage")
public record StorageProperties(String uploadDir, String publicPrefix) {
}
