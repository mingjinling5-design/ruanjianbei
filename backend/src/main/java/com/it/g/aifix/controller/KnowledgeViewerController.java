package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.dto.response.KnowledgeChunkContextResponse;
import com.it.g.aifix.dto.response.KnowledgeDocumentOutlineResponse;
import com.it.g.aifix.dto.response.KnowledgePageOcrResponse;
import com.it.g.aifix.dto.response.KnowledgeViewerResponse;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.service.KnowledgeViewerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/knowledge/documents")
@Tag(name = "知识文档查看器", description = "知识库原文预览、chunk 上下文、OCR/bbox 和目录接口")
public class KnowledgeViewerController {

    private final KnowledgeViewerService knowledgeViewerService;

    public KnowledgeViewerController(KnowledgeViewerService knowledgeViewerService) {
        this.knowledgeViewerService = knowledgeViewerService;
    }

    /**
     * Returns metadata needed by the frontend document viewer.
     *
     * @param documentId knowledge document id
     * @return viewer metadata wrapped by the unified API response
     */
    @GetMapping("/{documentId}/viewer")
    @RequireRoles({RoleCodes.USER, RoleCodes.ADMINISTRATOR})
    @Operation(summary = "获取文档预览元数据", description = "返回原文件地址、viewer 路由、默认页码和预览能力标记。")
    public ApiResponse<KnowledgeViewerResponse> viewer(
            @Parameter(description = "Knowledge document id", example = "1")
            @PathVariable Long documentId
    ) {
        return ApiResponse.success(knowledgeViewerService.viewer(documentId));
    }

    /**
     * Streams the original knowledge document file.
     *
     * @param documentId knowledge document id
     * @return original document file resource
     */
    @GetMapping("/{documentId}/file")
    @RequireRoles({RoleCodes.USER, RoleCodes.ADMINISTRATOR})
    @Operation(summary = "获取知识库原文件", description = "以 inline 方式返回 PDF/Word/TXT/图片原始文件。")
    public ResponseEntity<Resource> file(
            @Parameter(description = "Knowledge document id", example = "1")
            @PathVariable Long documentId
    ) {
        KnowledgeViewerService.DocumentFilePayload payload = knowledgeViewerService.documentFile(documentId);
        ContentDisposition contentDisposition = safeInline(payload.contentType())
                ? ContentDisposition.inline()
                .filename(payload.fileName(), StandardCharsets.UTF_8)
                .build()
                : ContentDisposition.attachment()
                .filename(payload.fileName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(payload.contentType()))
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, contentDisposition.toString())
                .body(payload.resource());
    }

    private boolean safeInline(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return false;
        }
        MediaType mediaType = MediaType.parseMediaType(contentType);
        return !MediaType.APPLICATION_OCTET_STREAM.includes(mediaType);
    }

    /**
     * Returns target chunk and neighbor chunks for source highlighting.
     *
     * @param documentId knowledge document id
     * @param chunkId    target chunk id
     * @param before     number of previous chunks
     * @param after      number of next chunks
     * @return chunk context wrapped by the unified API response
     */
    @GetMapping("/{documentId}/chunks/{chunkId}/context")
    @RequireRoles({RoleCodes.USER, RoleCodes.ADMINISTRATOR})
    @Operation(summary = "获取 chunk 上下文", description = "返回目标 chunk、前后文、定位信息和相关图片。")
    public ApiResponse<KnowledgeChunkContextResponse> chunkContext(
            @Parameter(description = "Knowledge document id", example = "1")
            @PathVariable Long documentId,
            @Parameter(description = "Text chunk id", example = "345")
            @PathVariable Long chunkId,
            @RequestParam(required = false) Integer before,
            @RequestParam(required = false) Integer after
    ) {
        return ApiResponse.success(knowledgeViewerService.chunkContext(documentId, chunkId, before, after));
    }

    /**
     * Returns OCR and bbox metadata for one document page.
     *
     * @param documentId knowledge document id
     * @param pageNumber page number
     * @return page OCR metadata wrapped by the unified API response
     */
    @GetMapping("/{documentId}/pages/{pageNumber}/ocr")
    @RequireRoles({RoleCodes.USER, RoleCodes.ADMINISTRATOR})
    @Operation(summary = "获取页面 OCR/bbox", description = "返回指定页的 chunk、OCR 元数据、bbox 高亮和抽取图片。")
    public ApiResponse<KnowledgePageOcrResponse> pageOcr(
            @Parameter(description = "Knowledge document id", example = "1")
            @PathVariable Long documentId,
            @Parameter(description = "Page number", example = "23")
            @PathVariable Integer pageNumber
    ) {
        return ApiResponse.success(knowledgeViewerService.pageOcr(documentId, pageNumber));
    }

    /**
     * Returns generated document outline from section/page/paragraph anchors.
     *
     * @param documentId knowledge document id
     * @return document outline wrapped by the unified API response
     */
    @GetMapping("/{documentId}/outline")
    @RequireRoles({RoleCodes.USER, RoleCodes.ADMINISTRATOR})
    @Operation(summary = "获取文档目录/章节", description = "基于 sectionTitle、页码和段落 anchor 生成 viewer 导航目录。")
    public ApiResponse<KnowledgeDocumentOutlineResponse> outline(
            @Parameter(description = "Knowledge document id", example = "1")
            @PathVariable Long documentId
    ) {
        return ApiResponse.success(knowledgeViewerService.outline(documentId));
    }
}
