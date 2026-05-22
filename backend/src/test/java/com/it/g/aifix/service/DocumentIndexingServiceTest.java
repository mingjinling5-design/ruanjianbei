package com.it.g.aifix.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.config.StorageProperties;
import com.it.g.aifix.domain.ReviewStatus;
import com.it.g.aifix.entity.KnowledgeDocument;
import com.it.g.aifix.entity.KnowledgeDocumentChunk;
import com.it.g.aifix.mapper.KnowledgeDocumentChunkMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentImageMapper;
import com.it.g.aifix.mapper.KnowledgeDocumentMapper;
import com.it.g.aifix.service.ai.ocr.NoopOcrService;
import com.it.g.aifix.service.document.DocumentTextExtractor;
import com.it.g.aifix.service.document.ImageDocumentTextExtractor;
import com.it.g.aifix.service.document.PdfDocumentTextExtractor;
import com.it.g.aifix.service.document.TxtDocumentTextExtractor;
import com.it.g.aifix.service.document.WordDocumentTextExtractor;
import com.it.g.aifix.service.vector.VectorStoreService;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DocumentIndexingServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void parseDocumentGeneratesChunkForTxtPdfAndWord() throws Exception {
        assertChunkGenerated("TXT", "manual.txt", "TXT chunk content for maintenance.", this::writeTxt);
        assertChunkGenerated("PDF", "manual.pdf", "PDF chunk content for maintenance.", this::writePdf);
        assertChunkGenerated("WORD", "manual.docx", "WORD chunk content for maintenance.", this::writeDocx);
    }

    private void assertChunkGenerated(String fileType, String fileName, String expectedText, FileWriter writer) throws Exception {
        Path uploadDir = tempDir.resolve(fileType.toLowerCase());
        Files.createDirectories(uploadDir);
        Path source = uploadDir.resolve(fileName);
        writer.write(source, expectedText);

        KnowledgeDocument document = approvedDocument(fileType, fileName);
        KnowledgeDocumentMapper documentMapper = mock(KnowledgeDocumentMapper.class);
        KnowledgeDocumentChunkMapper chunkMapper = mock(KnowledgeDocumentChunkMapper.class);
        KnowledgeDocumentImageMapper imageMapper = mock(KnowledgeDocumentImageMapper.class);
        when(documentMapper.selectById(10L)).thenReturn(document);

        DocumentIndexingService service = new DocumentIndexingService(
                documentMapper,
                chunkMapper,
                imageMapper,
                mock(VectorStoreService.class),
                null,
                null,
                new StorageProperties(uploadDir.toString(), "/files"),
                textExtractors(),
                List.of(),
                new ObjectMapper()
        );

        service.parseDocument(10L);

        ArgumentCaptor<KnowledgeDocumentChunk> chunkCaptor = ArgumentCaptor.forClass(KnowledgeDocumentChunk.class);
        verify(chunkMapper).insert(chunkCaptor.capture());
        assertThat(chunkCaptor.getValue().getChunkText()).contains(expectedText.substring(0, 8));
        assertThat(chunkCaptor.getValue().getVectorStatus()).isEqualTo("NOT_INDEXED");
        verify(documentMapper, atLeastOnce()).updateById(any(KnowledgeDocument.class));
    }

    private List<DocumentTextExtractor> textExtractors() {
        NoopOcrService noopOcrService = new NoopOcrService();
        return List.of(
                new TxtDocumentTextExtractor(),
                new PdfDocumentTextExtractor(noopOcrService, null),
                new WordDocumentTextExtractor(),
                new ImageDocumentTextExtractor(noopOcrService)
        );
    }

    private KnowledgeDocument approvedDocument(String fileType, String fileName) {
        KnowledgeDocument document = new KnowledgeDocument();
        document.setId(10L);
        document.setTitle(fileName);
        document.setFileType(fileType);
        document.setFileName(fileName);
        document.setFileUrl("/files/" + fileName);
        document.setReviewStatus(ReviewStatus.APPROVED);
        document.setDeleted(0);
        return document;
    }

    private void writeTxt(Path source, String text) throws Exception {
        Files.writeString(source, text, StandardCharsets.UTF_8);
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

    private void writeDocx(Path source, String text) throws Exception {
        try (XWPFDocument document = new XWPFDocument();
             OutputStream outputStream = Files.newOutputStream(source)) {
            XWPFParagraph paragraph = document.createParagraph();
            paragraph.createRun().setText(text);
            document.write(outputStream);
        }
    }

    private interface FileWriter {
        void write(Path source, String text) throws Exception;
    }
}
