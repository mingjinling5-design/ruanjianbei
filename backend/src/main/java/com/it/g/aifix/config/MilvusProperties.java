package com.it.g.aifix.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "aifix.milvus")
public record MilvusProperties(
        String uri,
        String host,
        Integer port,
        String token,
        String database,
        String collection,
        String imageCollection,
        String visualImageCollection,
        Boolean autoCreateCollection,
        Long connectTimeoutMs,
        Long rpcDeadlineMs
) {

    public String endpointDescription() {
        if (uri != null && !uri.isBlank()) {
            return uri;
        }
        return host + ":" + port;
    }

    public String resolvedUri() {
        if (uri != null && !uri.isBlank()) {
            return uri;
        }
        String resolvedHost = host == null || host.isBlank() ? "localhost" : host;
        int resolvedPort = port == null ? 19530 : port;
        return "http://" + resolvedHost + ":" + resolvedPort;
    }

    public String resolvedDatabase() {
        return shouldUseDatabase() ? database.strip() : null;
    }

    public boolean shouldUseDatabase() {
        return database != null
                && !database.isBlank()
                && !"default".equalsIgnoreCase(database.strip());
    }

    public String resolvedCollection() {
        return collection == null || collection.isBlank() ? "aifix_knowledge_chunks" : collection;
    }

    public String resolvedImageCollection() {
        return imageCollection == null || imageCollection.isBlank() ? "aifix_knowledge_images" : imageCollection;
    }

    public String resolvedVisualImageCollection() {
        return visualImageCollection == null || visualImageCollection.isBlank()
                ? "aifix_knowledge_images_visual_1024"
                : visualImageCollection;
    }

    public boolean shouldAutoCreateCollection() {
        return autoCreateCollection == null || autoCreateCollection;
    }

    public long resolvedConnectTimeoutMs() {
        return connectTimeoutMs == null || connectTimeoutMs <= 0 ? 10_000L : connectTimeoutMs;
    }

    public long resolvedRpcDeadlineMs() {
        return rpcDeadlineMs == null || rpcDeadlineMs <= 0 ? 60_000L : rpcDeadlineMs;
    }
}
