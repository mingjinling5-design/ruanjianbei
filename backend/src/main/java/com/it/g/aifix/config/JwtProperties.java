package com.it.g.aifix.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "aifix.jwt")
public record JwtProperties(String secret, Long expireHours) {
}
