package com.it.g.aifix.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "aifix.milvus")
public record MilvusProperties(
        String uri,
        String host,
        Integer port,
        String token,
        String database,
        String collection
) {

    public String endpointDescription() {
        if (uri != null && !uri.isBlank()) {
            return uri;
        }
        return host + ":" + port;
    }
}
