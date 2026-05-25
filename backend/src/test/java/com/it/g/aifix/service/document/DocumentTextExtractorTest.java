package com.it.g.aifix.service.document;

import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.service.ai.ocr.OcrResult;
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
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DocumentTextExtractorTest {

    @TempDir
    Path tempDir;

    @Test
    void txtExtractorReadsUtf8Text() throws Exception {
        Path source = tempDir.resolve("manual.txt");
        Files.writeString(source, "TXT manual torque value 20N.m", StandardCharsets.UTF_8);

        TxtDocumentTextExtractor extractor = new TxtDocumentTextExtractor();
        String text = extractor.extractText(document("TXT", "manual.txt"), source);
        ExtractedDocumentText extracted = extractor.extractDocumentText(document("TXT", "manual.txt"), source);

        assertThat(text).contains("torque value");
        assertThat(extracted.segments()).hasSize(1);
        assertThat(extracted.segments().get(0).textStartOffset()).isEqualTo(0L);
        assertThat(extracted.segments().get(0).textEndOffset()).isEqualTo((long) text.length());
        assertThat(extracted.segments().get(0).anchor()).isEqualTo("text-0-" + text.length());
    }

    @Test
    void pdfExtractorReadsNativeText() throws Exception {
        Path source = tempDir.resolve("manual.pdf");
        writePdf(source, "PDF native maintenance text tighten bolt to 25 N m.");

        PdfDocumentTextExtractor extractor = new PdfDocumentTextExtractor((imageUrl, prompt) -> {
            throw new AssertionError("OCR should not be called for native text PDF");
        }, null);
        String text = extractor.extractText(document("PDF", "manual.pdf"), source);
        ExtractedDocumentText extracted = extractor.extractDocumentText(document("PDF", "manual.pdf"), source);

        assertThat(text).contains("native maintenance text");
        assertThat(extracted.segments()).hasSize(1);
        ParsedDocumentSegment segment = extracted.segments().get(0);
        assertThat(segment.pageNumber()).isEqualTo(1);
        assertThat(segment.pageTextStartOffset()).isEqualTo(0L);
        assertThat(segment.pageTextEndOffset()).isGreaterThan(0L);
        assertThat(segment.anchor()).startsWith("page-1:text-0-");
    }

    @Test
    void pdfExtractorUsesOcrWhenNativeTextIsEmpty() throws Exception {
        Path source = tempDir.resolve("scan.pdf");
        try (PDDocument pdf = new PDDocument()) {
            pdf.addPage(new PDPage());
            pdf.save(source.toFile());
        }
        OcrService ocrService = new OcrService() {
            @Override
            public String extractText(String imageUrl, String prompt) {
                return extractResult(imageUrl, prompt).content();
            }

            @Override
            public OcrResult extractResult(String imageUrl, String prompt) {
                assertThat(imageUrl).startsWith("data:image/png;base64,");
                return new OcrResult(
                        "OCR extracted maintenance warning text",
                        "mock-ocr",
                        "mock-model",
                        new BigDecimal("0.9876"),
                        "{\"x\":1,\"y\":2,\"w\":3,\"h\":4}",
                        Map.of("lineCount", 1)
                );
            }
        };

        PdfDocumentTextExtractor extractor = new PdfDocumentTextExtractor(ocrService, null);
        String text = extractor.extractText(document("PDF", "scan.pdf"), source);
        ParsedDocumentSegment segment = extractor.extractDocumentText(document("PDF", "scan.pdf"), source).segments().get(0);

        assertThat(text).contains("[OCR Page 1]");
        assertThat(text).contains("maintenance warning");
        assertThat(segment.ocrProvider()).isEqualTo("mock-ocr");
        assertThat(segment.ocrConfidence()).isEqualByComparingTo("0.9876");
        assertThat(segment.bboxJson()).contains("\"x\":1");
        assertThat(segment.metadata()).containsEntry("ocrModel", "mock-model");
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
            XWPFParagraph title = document.createParagraph();
            title.createRun().setText("1. Maintenance Procedure");
            XWPFParagraph paragraph = document.createParagraph();
            paragraph.createRun().setText("DOCX maintenance procedure align timing mark.");
            document.write(outputStream);
        }

        WordDocumentTextExtractor extractor = new WordDocumentTextExtractor();
        String text = extractor.extractText(document("WORD", "manual.docx"), source);
        ExtractedDocumentText extracted = extractor.extractDocumentText(document("WORD", "manual.docx"), source);

        assertThat(text).contains("align timing mark");
        assertThat(extracted.segments()).hasSize(2);
        assertThat(extracted.segments().get(0).paragraphIndex()).isEqualTo(0);
        assertThat(extracted.segments().get(0).anchor()).isEqualTo("paragraph-0");
        assertThat(extracted.segments().get(1).paragraphIndex()).isEqualTo(1);
        assertThat(extracted.segments().get(1).textStartOffset()).isGreaterThan(extracted.segments().get(0).textEndOffset());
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
