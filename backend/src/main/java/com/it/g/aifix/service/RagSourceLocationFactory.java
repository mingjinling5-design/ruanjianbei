package com.it.g.aifix.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.dto.RagSourceLocation;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.KnowledgeDocumentChunk;
import com.it.g.aifix.entity.KnowledgeDocumentImage;
import com.it.g.aifix.util.CommonUtils;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class RagSourceLocationFactory {

    private final ObjectMapper objectMapper;

    public RagSourceLocationFactory(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public RagSourceLocation fromChunk(KnowledgeDocument document, KnowledgeDocumentChunk chunk) {
        if (chunk == null) {
            return null;
        }
        String sourceUrl = buildDocumentSourceUrl(document, chunk);
        String viewerUrl = buildChunkViewerUrl(chunk);
        return new RagSourceLocation(
                chunk.getDocumentId(),
                chunk.getId(),
                chunk.getChunkIndex(),
                null,
                document == null ? null : document.getFileName(),
                document == null ? null : document.getFileType(),
                chunk.getSourceType(),
                chunk.getPageNumber(),
                chunk.getSectionTitle(),
                chunk.getTextStartOffset(),
                chunk.getTextEndOffset(),
                parseJsonOrText(chunk.getBboxJson()),
                sourceUrl,
                firstNonBlank(viewerUrl, chunk.getSourceLocation(), buildLegacyViewerUrl(sourceUrl, chunk.getAnchor()))
        );
    }

    public RagSourceLocation fromImage(KnowledgeDocument document, KnowledgeDocumentImage image) {
        if (image == null) {
            return null;
        }
        String sourceUrl = firstNonBlank(image.getImageUrl(), document == null ? null : document.getFileUrl());
        return new RagSourceLocation(
                image.getDocumentId(),
                image.getChunkId(),
                null,
                image.getId(),
                firstNonBlank(image.getFileName(), document == null ? null : document.getFileName()),
                document == null ? null : document.getFileType(),
                "IMAGE_DESCRIPTION",
                image.getPageNo(),
                image.getSectionTitle(),
                null,
                null,
                null,
                sourceUrl,
                firstNonBlank(buildImageViewerUrl(image), sourceUrl)
        );
    }

    public Object parseJsonOrText(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, Object.class);
        } catch (Exception exception) {
            return json;
        }
    }

    private String buildDocumentSourceUrl(KnowledgeDocument document, KnowledgeDocumentChunk chunk) {
        Long documentId = chunk == null ? null : chunk.getDocumentId();
        if (documentId != null) {
            return "/api/knowledge/documents/" + documentId + "/file";
        }
        return firstNonBlank(chunk == null ? null : chunk.getSourceUrl(), document == null ? null : document.getFileUrl());
    }

    private String buildChunkViewerUrl(KnowledgeDocumentChunk chunk) {
        if (chunk == null || chunk.getDocumentId() == null) {
            return null;
        }
        Map<String, String> params = new LinkedHashMap<>();
        putParam(params, "documentId", chunk.getDocumentId());
        putParam(params, "page", chunk.getPageNumber());
        putParam(params, "chunkId", chunk.getId());
        putParam(params, "anchor", chunk.getAnchor());
        return buildViewerUrl(params);
    }

    private String buildImageViewerUrl(KnowledgeDocumentImage image) {
        if (image == null || image.getDocumentId() == null) {
            return null;
        }
        Map<String, String> params = new LinkedHashMap<>();
        putParam(params, "documentId", image.getDocumentId());
        putParam(params, "page", image.getPageNo());
        putParam(params, "chunkId", image.getChunkId());
        putParam(params, "imageId", image.getId());
        return buildViewerUrl(params);
    }

    private String buildViewerUrl(Map<String, String> params) {
        if (params.isEmpty()) {
            return null;
        }
        StringBuilder builder = new StringBuilder("/knowledge/viewer");
        int index = 0;
        for (Map.Entry<String, String> entry : params.entrySet()) {
            builder.append(index == 0 ? "?" : "&")
                    .append(urlEncode(entry.getKey()))
                    .append("=")
                    .append(urlEncode(entry.getValue()));
            index++;
        }
        return builder.toString();
    }

    private void putParam(Map<String, String> params, String key, Object value) {
        if (value != null && !String.valueOf(value).isBlank()) {
            params.put(key, String.valueOf(value));
        }
    }

    private String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private String buildLegacyViewerUrl(String sourceUrl, String anchor) {
        if (sourceUrl == null || sourceUrl.isBlank()) {
            return anchor;
        }
        if (anchor == null || anchor.isBlank()) {
            return sourceUrl;
        }
        return sourceUrl + "#" + anchor;
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }
}
