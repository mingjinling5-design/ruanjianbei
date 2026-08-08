package com.it.g.aifix.dto;

import java.util.List;

/** 以图搜图响应：mode=visual/visual_text/description_fallback。 */
public record VisualImageSearchResponse(
        String mode,
        boolean visualModelAvailable,
        boolean visualCollectionAvailable,
        boolean fallbackUsed,
        String queryText,
        List<VisualImageSearchItem> items
) {
}
