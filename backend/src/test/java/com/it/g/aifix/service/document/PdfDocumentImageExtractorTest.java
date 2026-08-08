package com.it.g.aifix.service.document;

import com.it.g.aifix.config.DocumentImageFilterProperties;
import com.it.g.aifix.config.StorageProperties;
import com.it.g.aifix.entity.KnowledgeDocument;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PdfDocumentImageExtractorTest {

    @TempDir
    Path tempDir;

    @Test
    void filtersSmallImagesAndDeduplicatesIdenticalImagesByDefault() throws Exception {
        Path source = tempDir.resolve("manual.pdf");
        writePdfWithImages(source);

        PdfDocumentImageExtractor extractor = new PdfDocumentImageExtractor(
                new StorageProperties(tempDir.toString(), "/files"),
                new DocumentImageFilterProperties(null, null, null, null, null)
        );

        List<ExtractedDocumentImage> images = extractor.extractImages(document(), source);

        assertThat(images).hasSize(2);
        assertThat(images).extracting(ExtractedDocumentImage::pageNo).containsExactly(1, 2);
        assertThat(images).extracting(ExtractedDocumentImage::imageIndex).containsExactly(2, 2);
        assertThat(images).extracting(ExtractedDocumentImage::width).containsExactly(100, 120);
        assertThat(images).extracting(ExtractedDocumentImage::height).containsExactly(100, 90);
        assertThat(Files.exists(images.get(0).filePath())).isTrue();
        assertThat(Files.exists(images.get(1).filePath())).isTrue();
        assertThat(Files.exists(tempDir.resolve("document-images/doc-1/page-1-img-1.png"))).isFalse();
    }

    @Test
    void keepsAllImagesWhenFilterAndDedupeDisabled() throws Exception {
        Path source = tempDir.resolve("manual.pdf");
        writePdfWithImages(source);

        PdfDocumentImageExtractor extractor = new PdfDocumentImageExtractor(
                new StorageProperties(tempDir.toString(), "/files"),
                new DocumentImageFilterProperties(false, null, null, null, false)
        );

        List<ExtractedDocumentImage> images = extractor.extractImages(document(), source);

        assertThat(images).hasSize(4);
        assertThat(images).extracting(ExtractedDocumentImage::pageNo).containsExactly(1, 1, 2, 2);
        assertThat(images).extracting(ExtractedDocumentImage::imageIndex).containsExactly(1, 2, 1, 2);
        assertThat(Files.exists(tempDir.resolve("document-images/doc-1/page-1-img-1.png"))).isTrue();
        assertThat(Files.exists(tempDir.resolve("document-images/doc-1/page-2-img-1.png"))).isTrue();
    }

    private void writePdfWithImages(Path source) throws Exception {
        byte[] small = pngBytes(32, 32, 10);
        byte[] big1 = pngBytes(100, 100, 20);
        byte[] big2 = pngBytes(120, 90, 30);
        try (PDDocument pdf = new PDDocument()) {
            PDPage page1 = new PDPage();
            pdf.addPage(page1);
            try (PDPageContentStream cs = new PDPageContentStream(pdf, page1)) {
                cs.drawImage(PDImageXObject.createFromByteArray(pdf, small, "small"), 50, 600, 32, 32);
                cs.drawImage(PDImageXObject.createFromByteArray(pdf, big1, "big1"), 50, 400, 100, 100);
            }
            PDPage page2 = new PDPage();
            pdf.addPage(page2);
            try (PDPageContentStream cs = new PDPageContentStream(pdf, page2)) {
                cs.drawImage(PDImageXObject.createFromByteArray(pdf, big1, "big1dup"), 50, 600, 100, 100);
                cs.drawImage(PDImageXObject.createFromByteArray(pdf, big2, "big2"), 50, 400, 120, 90);
            }
            pdf.save(source.toFile());
        }
    }

    private byte[] pngBytes(int width, int height, int seed) throws Exception {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, width, height);
        g.setColor(new Color(seed % 256, (seed * 2) % 256, (seed * 3) % 256));
        g.fillRect(width / 4, height / 4, width / 2, height / 2);
        g.dispose();
        try (ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", bos);
            return bos.toByteArray();
        }
    }

    private KnowledgeDocument document() {
        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(1L);
        document.setFileType("PDF");
        document.setFileName("manual.pdf");
        return document;
    }
}