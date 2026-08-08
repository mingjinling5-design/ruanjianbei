package com.it.g.aifix.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "aifix.task")
public record AiTaskProperties(
        Integer concurrency,
        Integer queueCapacity
) {

    public int resolvedConcurrency() {
        return concurrency == null || concurrency <= 0 ? 4 : concurrency;
    }

    public int resolvedQueueCapacity() {
        return queueCapacity == null || queueCapacity < 0 ? 200 : queueCapacity;
    }
}