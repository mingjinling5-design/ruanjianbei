package com.it.g.aifix.service.document;

import java.nio.file.Path;

public record ExtractedDocumentImage(
        String imageKey,
        String imageUrl,
        String fileName,
        Path filePath,
        Integer pageNo,
        Integer imageIndex,
        Integer width,
        Integer height
) {
}
