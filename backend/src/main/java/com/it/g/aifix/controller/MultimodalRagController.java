package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.domain.RoleCodes;
import com.it.g.aifix.dto.HybridRetrievalResponse;
import com.it.g.aifix.dto.HybridSearchRequest;
import com.it.g.aifix.dto.response.KnowledgeDocumentImageResponse;
import com.it.g.aifix.security.RequireRoles;
import com.it.g.aifix.service.KnowledgeDocumentImageService;
import com.it.g.aifix.service.MultimodalRagApiService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.util.List;

@RestController
@RequestMapping("/api/knowledge")
@Tag(name = "Multimodal RAG", description = "Knowledge document image assets and hybrid retrieval debug APIs")
public class MultimodalRagController {

    private final KnowledgeDocumentImageService imageService;
    private final MultimodalRagApiService multimodalRagApiService;

    public MultimodalRagController(
            KnowledgeDocumentImageService imageService,
            MultimodalRagApiService multimodalRagApiService
    ) {
        this.imageService = imageService;
        this.multimodalRagApiService = multimodalRagApiService;
    }

    /**
     * List image assets extracted from one knowledge document.
     *
     * @param documentId knowledge document id
     * @return image asset list wrapped by the unified API response
     */
    @GetMapping("/documents/{documentId}/images")
    @Operation(summary = "List document images", description = "Returns image assets extracted from a knowledge document.")
    public ApiResponse<List<KnowledgeDocumentImageResponse>> listDocumentImages(
            @Parameter(description = "Knowledge document id", example = "12")
            @PathVariable Long documentId
    ) {
        return ApiResponse.success(imageService.listResponsesByDocumentId(documentId));
    }

    /**
     * Get one knowledge document image asset detail.
     *
     * @param imageId image asset id
     * @return image asset detail wrapped by the unified API response
     */
    @GetMapping("/images/{imageId}")
    @Operation(summary = "Get image detail", description = "Returns one document image asset with description and vector status.")
    public ApiResponse<KnowledgeDocumentImageResponse> getImage(
            @Parameter(description = "Image asset id", example = "1")
            @PathVariable Long imageId
    ) {
        return ApiResponse.success(imageService.getResponseById(imageId));
    }

    @GetMapping("/images/{imageId}/file")
    @RequireRoles({RoleCodes.USER, RoleCodes.ADMINISTRATOR})
    @Operation(summary = "Download document image", description = "Returns an authenticated image asset stream.")
    public ResponseEntity<Resource> imageFile(@PathVariable Long imageId) {
        var file = imageService.loadImage(imageId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .body(file.resource());
    }

    /**
     * Regenerate AI description for one knowledge document image.
     *
     * @param imageId image asset id
     * @return updated image asset detail wrapped by the unified API response
     */
    @PostMapping("/images/{imageId}/describe")
    @RequireRoles({RoleCodes.ADMINISTRATOR})
    @Operation(summary = "Regenerate image description", description = "Calls the configured image description model and refreshes searchable text.")
    public ApiResponse<KnowledgeDocumentImageResponse> describeImage(
            @Parameter(description = "Image asset id", example = "1")
            @PathVariable Long imageId
    ) {
        return ApiResponse.success(imageService.regenerateDescription(imageId));
    }

    /**
     * Reindex one knowledge document image into the image vector collection.
     *
     * @param imageId image asset id
     * @return updated image asset detail wrapped by the unified API response
     */
    @PostMapping("/images/{imageId}/reindex")
    @RequireRoles({RoleCodes.ADMINISTRATOR})
    @Operation(summary = "Reindex image vector", description = "Embeds the image description/searchable text and upserts it into the image vector collection.")
    public ApiResponse<KnowledgeDocumentImageResponse> reindexImage(
            @Parameter(description = "Image asset id", example = "1")
            @PathVariable Long imageId
    ) {
        return ApiResponse.success(imageService.reindex(imageId));
    }

    /**
     * Debug text and image evidence hybrid retrieval.
     *
     * @param request hybrid retrieval request
     * @return text, image, and merged RAG evidences wrapped by the unified API response
     */
    @PostMapping("/search/hybrid")
    @RequireRoles({RoleCodes.USER, RoleCodes.ADMINISTRATOR})
    @Operation(summary = "Hybrid text-image retrieval", description = "Debug endpoint for text chunks, image evidences, and reranked merged evidences.")
    public ApiResponse<HybridRetrievalResponse> hybridSearch(@Valid @RequestBody HybridSearchRequest request) {
        return ApiResponse.success(multimodalRagApiService.hybridSearch(request));
    }
}
