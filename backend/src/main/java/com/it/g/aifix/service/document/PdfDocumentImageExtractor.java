package com.it.g.aifix.service.document;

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
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
public class PdfDocumentImageExtractor implements DocumentImageExtractor {

    private static final String IMAGE_ASSET_DIR = "document-images";

    private final StorageProperties storageProperties;

    public PdfDocumentImageExtractor(StorageProperties storageProperties) {
        this.storageProperties = storageProperties;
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
                        continue;
                    }
                    String fileName = "page-" + pageNo + "-img-" + imageIndex + ".png";
                    Path target = documentImageDir.resolve(fileName).normalize();
                    if (!target.startsWith(documentImageDir)) {
                        throw new IllegalStateException("Invalid extracted image path");
                    }
                    if (!ImageIO.write(bufferedImage, "png", target.toFile())) {
                        throw new IllegalStateException("No ImageIO writer found for PNG");
                    }
                    extractedImages.add(new ExtractedDocumentImage(
                            imageKey(document.getId(), pageNo, imageIndex),
                            publicUrl(document.getId(), fileName),
                            fileName,
                            target,
                            pageNo,
                            imageIndex,
                            bufferedImage.getWidth(),
                            bufferedImage.getHeight()
                    ));
                    imageIndex++;
                }
                pageNo++;
            }
        }
        return extractedImages;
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
