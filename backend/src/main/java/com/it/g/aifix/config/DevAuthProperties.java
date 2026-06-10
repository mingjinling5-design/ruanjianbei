package com.it.g.aifix.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "aifix.dev-auth")
public record DevAuthProperties(
        boolean enabled,
        String key,
        String userUsername,
        String userPassword,
        String adminUsername,
        String adminPassword
) {
}
