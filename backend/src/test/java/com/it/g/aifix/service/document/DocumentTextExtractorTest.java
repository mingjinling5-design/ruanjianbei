package com.it.g.aifix.service.document;

import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.service.ai.ocr.OcrService;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DocumentTextExtractorTest {

    @TempDir
    Path tempDir;

    @Test
    void txtExtractorReadsUtf8Text() throws Exception {
        Path source = tempDir.resolve("manual.txt");
        Files.writeString(source, "TXT manual torque value 20N.m", StandardCharsets.UTF_8);

        String text = new TxtDocumentTextExtractor().extractText(document("TXT", "manual.txt"), source);

        assertThat(text).contains("torque value");
    }

    @Test
    void pdfExtractorReadsNativeText() throws Exception {
        Path source = tempDir.resolve("manual.pdf");
        writePdf(source, "PDF native maintenance text tighten bolt to 25 N m.");

        String text = new PdfDocumentTextExtractor((imageUrl, prompt) -> {
            throw new AssertionError("OCR should not be called for native text PDF");
        }, null).extractText(document("PDF", "manual.pdf"), source);

        assertThat(text).contains("native maintenance text");
    }

    @Test
    void pdfExtractorUsesOcrWhenNativeTextIsEmpty() throws Exception {
        Path source = tempDir.resolve("scan.pdf");
        try (PDDocument pdf = new PDDocument()) {
            pdf.addPage(new PDPage());
            pdf.save(source.toFile());
        }
        OcrService ocrService = (imageUrl, prompt) -> {
            assertThat(imageUrl).startsWith("data:image/png;base64,");
            return "OCR extracted maintenance warning text";
        };

        String text = new PdfDocumentTextExtractor(ocrService, null).extractText(document("PDF", "scan.pdf"), source);

        assertThat(text).contains("[OCR Page 1]");
        assertThat(text).contains("maintenance warning");
    }

    @Test
    void pdfExtractorReportsOcrFailureWhenNoTextCanBeExtracted() throws Exception {
        Path source = tempDir.resolve("scan-failed.pdf");
        try (PDDocument pdf = new PDDocument()) {
            pdf.addPage(new PDPage());
            pdf.save(source.toFile());
        }
        OcrService ocrService = (imageUrl, prompt) -> {
            throw new IllegalStateException("mock OCR unavailable");
        };

        assertThatThrownBy(() -> new PdfDocumentTextExtractor(ocrService, null).extractText(document("PDF", "scan-failed.pdf"), source))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("OCR failed")
                .hasMessageContaining("mock OCR unavailable");
    }

    @Test
    void wordExtractorReadsDocxText() throws Exception {
        Path source = tempDir.resolve("manual.docx");
        try (XWPFDocument document = new XWPFDocument();
             OutputStream outputStream = Files.newOutputStream(source)) {
            XWPFParagraph paragraph = document.createParagraph();
            paragraph.createRun().setText("DOCX maintenance procedure align timing mark.");
            document.write(outputStream);
        }

        String text = new WordDocumentTextExtractor().extractText(document("WORD", "manual.docx"), source);

        assertThat(text).contains("align timing mark");
    }

    private void writePdf(Path source, String text) throws Exception {
        try (PDDocument pdf = new PDDocument()) {
            PDPage page = new PDPage();
            pdf.addPage(page);
            try (PDPageContentStream contentStream = new PDPageContentStream(pdf, page)) {
                contentStream.beginText();
                contentStream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                contentStream.newLineAtOffset(50, 700);
                contentStream.showText(text);
                contentStream.endText();
            }
            pdf.save(source.toFile());
        }
    }

    private KnowledgeDocument document(String fileType, String fileName) {
        KnowledgeDocument document = new KnowledgeDocument();
        document.setFileType(fileType);
        document.setFileName(fileName);
        return document;
    }
}
