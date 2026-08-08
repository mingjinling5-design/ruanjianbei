package com.it.g.aifix.service.document;

import com.it.g.aifix.config.DocumentImageFilterProperties;
import com.it.g.aifix.config.StorageProperties;
import com.it.g.aifix.entity.KnowledgeDocument;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.graphics.PDXObject;
import org.apache.pdfbox.pdmodel.graphics.form.PDFormXObject;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class PdfDocumentImageExtractor implements DocumentImageExtractor {

    private static final Logger log = LoggerFactory.getLogger(PdfDocumentImageExtractor.class);
    private static final String IMAGE_ASSET_DIR = "document-images";

    private final StorageProperties storageProperties;
    private final DocumentImageFilterProperties filterProperties;

    public PdfDocumentImageExtractor(
            StorageProperties storageProperties,
            DocumentImageFilterProperties filterProperties
    ) {
        this.storageProperties = storageProperties;
        this.filterProperties = filterProperties == null ? new DocumentImageFilterProperties(null, null, null, null, null) : filterProperties;
    }

    @Override
    public boolean supports(KnowledgeDocument document) {
        return document != null && "PDF".equalsIgnoreCase(document.getFileType());
    }

    @Override
    public List<ExtractedDocumentImage> extractImages(KnowledgeDocument document, Path sourcePath) throws Exception {
        if (document == null || document.getId() == null || sourcePath == null || !Files.exists(sourcePath)) {
            return List.of();
        }

        Path uploadDir = Path.of(storageProperties.uploadDir()).toAbsolutePath().normalize();
        Path documentImageDir = uploadDir.resolve(IMAGE_ASSET_DIR).resolve("doc-" + document.getId()).normalize();
        if (!documentImageDir.startsWith(uploadDir)) {
            throw new IllegalStateException("Invalid document image storage path");
        }
        recreateDirectory(documentImageDir);

        boolean filterEnabled = filterProperties.resolvedEnabled();
        boolean dedupeEnabled = filterProperties.resolvedDedupeEnabled();
        Set<String> seenImageMd5 = new HashSet<>();
        int filteredCount = 0;
        int duplicateCount = 0;

        List<ExtractedDocumentImage> extractedImages = new ArrayList<>();
        try (PDDocument pdf = Loader.loadPDF(sourcePath.toFile())) {
            int pageNo = 1;
            for (PDPage page : pdf.getPages()) {
                List<PDImageXObject> pageImages = new ArrayList<>();
                collectImages(page.getResources(), pageImages);
                int imageIndex = 1;
                for (PDImageXObject image : pageImages) {
                    BufferedImage bufferedImage = image.getImage();
                    if (bufferedImage == null) {
                        imageIndex++;
                        continue;
                    }
                    int width = bufferedImage.getWidth();
                    int height = bufferedImage.getHeight();
                    if (filterEnabled && !passesFilter(width, height)) {
                        log.debug("Skipping small/decorative PDF image page={} index={} size={}x{} of document {}",
                                pageNo, imageIndex, width, height, document.getId());
                        filteredCount++;
                        imageIndex++;
                        continue;
                    }

                    byte[] pngBytes = toPngBytes(bufferedImage);
                    String md5 = md5Hex(pngBytes);
                    if (dedupeEnabled && !seenImageMd5.add(md5)) {
                        log.debug("Skipping duplicate PDF image page={} index={} md5={} of document {}",
                                pageNo, imageIndex, md5, document.getId());
                        duplicateCount++;
                        imageIndex++;
                        continue;
                    }

                    String fileName = "page-" + pageNo + "-img-" + imageIndex + ".png";
                    Path target = documentImageDir.resolve(fileName).normalize();
                    if (!target.startsWith(documentImageDir)) {
                        throw new IllegalStateException("Invalid extracted image path");
                    }
                    Files.write(target, pngBytes);
                    extractedImages.add(new ExtractedDocumentImage(
                            imageKey(document.getId(), pageNo, imageIndex),
                            publicUrl(document.getId(), fileName),
                            fileName,
                            target,
                            pageNo,
                            imageIndex,
                            width,
                            height
                    ));
                    imageIndex++;
                }
                pageNo++;
            }
        }
        if (filteredCount > 0 || duplicateCount > 0) {
            log.info("PDF image extraction for document {}: kept {}, filtered {}, deduplicated {}",
                    document.getId(), extractedImages.size(), filteredCount, duplicateCount);
        }
        return extractedImages;
    }

    private boolean passesFilter(int width, int height) {
        return width >= filterProperties.resolvedMinWidth()
                && height >= filterProperties.resolvedMinHeight()
                && (long) width * height >= filterProperties.resolvedMinArea();
    }

    private byte[] toPngBytes(BufferedImage image) throws Exception {
        try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            if (!ImageIO.write(image, "png", outputStream)) {
                throw new IllegalStateException("No ImageIO writer found for PNG");
            }
            return outputStream.toByteArray();
        }
    }

    private String md5Hex(byte[] bytes) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("MD5");
        byte[] hash = digest.digest(bytes);
        StringBuilder hex = new StringBuilder(hash.length * 2);
        for (byte b : hash) {
            hex.append(String.format("%02x", b));
        }
        return hex.toString();
    }

    private void collectImages(PDResources resources, List<PDImageXObject> images) throws Exception {
        if (resources == null) {
            return;
        }
        for (COSName name : resources.getXObjectNames()) {
            PDXObject xObject = resources.getXObject(name);
            if (xObject instanceof PDImageXObject image) {
                images.add(image);
            } else if (xObject instanceof PDFormXObject form) {
                collectImages(form.getResources(), images);
            }
        }
    }

    private void recreateDirectory(Path directory) throws Exception {
        if (Files.exists(directory)) {
            try (var paths = Files.walk(directory)) {
                paths.sorted(Comparator.reverseOrder())
                        .forEach(path -> {
                            try {
                                Files.delete(path);
                            } catch (Exception exception) {
                                throw new IllegalStateException("Failed to clean document image directory", exception);
                            }
                        });
            }
        }
        Files.createDirectories(directory);
    }

    private String imageKey(Long documentId, int pageNo, int imageIndex) {
        return "doc-" + documentId + "-page-" + pageNo + "-img-" + imageIndex;
    }

    private String publicUrl(Long documentId, String fileName) {
        String prefix = storageProperties.publicPrefix();
        String normalizedPrefix = prefix == null || prefix.isBlank() ? "/files" : prefix.strip();
        if (normalizedPrefix.endsWith("/")) {
            normalizedPrefix = normalizedPrefix.substring(0, normalizedPrefix.length() - 1);
        }
        return normalizedPrefix + "/" + IMAGE_ASSET_DIR + "/doc-" + documentId + "/" + fileName.toLowerCase(Locale.ROOT);
    }
}