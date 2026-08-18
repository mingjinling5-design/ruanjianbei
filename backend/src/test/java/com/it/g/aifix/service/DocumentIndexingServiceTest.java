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
import com.it.g.aifix.service.document.ExtractedDocumentText;
import com.it.g.aifix.service.document.ImageDocumentTextExtractor;
import com.it.g.aifix.service.document.ParsedDocumentSegment;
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
import java.util.Map;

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
        KnowledgeDocumentChunk chunk = chunkCaptor.getValue();
        assertThat(chunk.getChunkText()).contains(expectedText.substring(0, 8));
        assertThat(chunk.getChunkIndex()).isEqualTo(0);
        assertThat(chunk.getVectorStatus()).isEqualTo("NOT_INDEXED");
        assertThat(chunk.getSourceUrl()).isEqualTo("/files/" + fileName);
        assertThat(chunk.getSourceLocation()).startsWith("/files/" + fileName + "#");
        if ("PDF".equals(fileType)) {
            assertThat(chunk.getSourceType()).isEqualTo("PDF_NATIVE_TEXT");
        } else if ("WORD".equals(fileType)) {
            assertThat(chunk.getSourceType()).isEqualTo("DOCX_TEXT");
        } else {
            assertThat(chunk.getSourceType()).isEqualTo(fileType + "_TEXT");
        }
        assertThat(chunk.getTextStartOffset()).isEqualTo(0L);
        assertThat(chunk.getTextEndOffset()).isGreaterThan(0L);
        assertThat(chunk.getParserName()).isNotBlank();
        assertThat(chunk.getMetadataJson()).contains("\"chunkStrategy\":\"fixed-window\"");
        assertThat(chunk.getMetadataJson()).contains("\"sourceLocation\"");
        if ("PDF".equals(fileType)) {
            assertThat(chunk.getPageNumber()).isEqualTo(1);
            assertThat(chunk.getPageTextStartOffset()).isEqualTo(0L);
            assertThat(chunk.getAnchor()).startsWith("page-1:text-0-");
            assertThat(chunk.getSourceLocation()).startsWith("/files/" + fileName + "#page-1:text-0-");
        } else if ("WORD".equals(fileType)) {
            assertThat(chunk.getAnchor()).startsWith("paragraph-0:text-0-");
            assertThat(chunk.getSourceLocation()).startsWith("/files/" + fileName + "#paragraph-0:text-0-");
            assertThat(chunk.getMetadataJson()).contains("\"paragraphIndex\":0");
        } else {
            assertThat(chunk.getAnchor()).startsWith("text-0-");
        }
        verify(documentMapper, atLeastOnce()).updateById(any(KnowledgeDocument.class));
    }

    @Test
    void parseDocumentKeepsSlidingWindowOffsetsForLongTxt() throws Exception {
        Path uploadDir = tempDir.resolve("long-txt");
        Files.createDirectories(uploadDir);
        Path source = uploadDir.resolve("long.txt");
        String longText = "A".repeat(900);
        writeTxt(source, longText);

        KnowledgeDocument document = approvedDocument("TXT", "long.txt");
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
                List.of(new TxtDocumentTextExtractor()),
                List.of(),
                new ObjectMapper()
        );

        service.parseDocument(10L);

        ArgumentCaptor<KnowledgeDocumentChunk> chunkCaptor = ArgumentCaptor.forClass(KnowledgeDocumentChunk.class);
        verify(chunkMapper, org.mockito.Mockito.times(2)).insert(chunkCaptor.capture());
        List<KnowledgeDocumentChunk> chunks = chunkCaptor.getAllValues();
        assertThat(chunks.get(0).getTextStartOffset()).isEqualTo(0L);
        assertThat(chunks.get(0).getTextEndOffset()).isEqualTo(620L);
        assertThat(chunks.get(1).getChunkIndex()).isEqualTo(1);
        assertThat(chunks.get(1).getTextStartOffset()).isEqualTo(520L);
        assertThat(chunks.get(1).getTextEndOffset()).isEqualTo(900L);
        assertThat(chunks.get(1).getAnchor()).isEqualTo("text-520-900");
        assertThat(chunks.get(1).getSourceLocation()).isEqualTo("/files/long.txt#text-520-900");
    }

    @Test
    void parseDocumentSplitsPdfInsideEachPage() throws Exception {
        Path uploadDir = tempDir.resolve("structured-pdf");
        Files.createDirectories(uploadDir);
        Path source = uploadDir.resolve("structured.pdf");
        Files.writeString(source, "placeholder", StandardCharsets.UTF_8);

        KnowledgeDocument document = approvedDocument("PDF", "structured.pdf");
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
                List.of(structuredPdfExtractor()),
                List.of(),
                new ObjectMapper()
        );

        service.parseDocument(10L);

        ArgumentCaptor<KnowledgeDocumentChunk> chunkCaptor = ArgumentCaptor.forClass(KnowledgeDocumentChunk.class);
        verify(chunkMapper, org.mockito.Mockito.times(3)).insert(chunkCaptor.capture());
        List<KnowledgeDocumentChunk> chunks = chunkCaptor.getAllValues();
        assertThat(chunks).extracting(KnowledgeDocumentChunk::getPageNumber).containsExactly(1, 1, 2);
        assertThat(chunks.get(0).getPageTextStartOffset()).isEqualTo(0L);
        assertThat(chunks.get(0).getPageTextEndOffset()).isEqualTo(620L);
        assertThat(chunks.get(0).getSourceLocation()).isEqualTo("/files/structured.pdf#page-1:text-0-620");
        assertThat(chunks.get(1).getPageTextStartOffset()).isEqualTo(520L);
        assertThat(chunks.get(1).getPageTextEndOffset()).isEqualTo(900L);
        assertThat(chunks.get(1).getSourceLocation()).isEqualTo("/files/structured.pdf#page-1:text-520-900");
        assertThat(chunks.get(2).getTextStartOffset()).isEqualTo(902L);
        assertThat(chunks.get(2).getPageTextStartOffset()).isEqualTo(0L);
        assertThat(chunks.get(2).getPageTextEndOffset()).isEqualTo(200L);
        assertThat(chunks.get(2).getSourceLocation()).isEqualTo("/files/structured.pdf#page-2:text-0-200");
        assertThat(chunks.get(2).getMetadataJson()).contains("\"chunkUnit\":\"page\"");
    }

    @Test
    void parseDocumentSplitsPdfSectionsWithinOnePageForPreciseCitations() throws Exception {
        Path uploadDir = tempDir.resolve("sectioned-pdf");
        Files.createDirectories(uploadDir);
        Path source = uploadDir.resolve("sectioned.pdf");
        Files.writeString(source, "placeholder", StandardCharsets.UTF_8);

        KnowledgeDocument document = approvedDocument("PDF", "sectioned.pdf");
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
                List.of(sectionedPdfExtractor()),
                List.of(),
                new ObjectMapper()
        );

        service.parseDocument(10L);

        ArgumentCaptor<KnowledgeDocumentChunk> chunkCaptor = ArgumentCaptor.forClass(KnowledgeDocumentChunk.class);
        verify(chunkMapper, org.mockito.Mockito.times(3)).insert(chunkCaptor.capture());
        List<KnowledgeDocumentChunk> chunks = chunkCaptor.getAllValues();
        assertThat(chunks).extracting(KnowledgeDocumentChunk::getPageNumber).containsExactly(1, 1, 1);
        assertThat(chunks).extracting(KnowledgeDocumentChunk::getSectionTitle)
                .containsExactly("1.2 检查火花塞", "1.3 安装火花塞", "1.4 测量压缩压力");
        assertThat(chunks.get(0).getChunkText()).contains("1.2 检查火花塞");
        assertThat(chunks.get(1).getChunkText()).contains("1.3 安装火花塞");
        assertThat(chunks.get(2).getChunkText()).contains("1.4 测量压缩压力");
        assertThat(chunks.get(0).getMetadataJson()).contains("\"sectionTitle\":\"1.2 检查火花塞\"");
        assertThat(chunks.get(0).getPageTextEndOffset()).isLessThanOrEqualTo(chunks.get(1).getPageTextStartOffset());
    }

    @Test
    void parseDocumentAggregatesWordParagraphsAndKeepsParagraphAnchors() throws Exception {
        Path uploadDir = tempDir.resolve("structured-word");
        Files.createDirectories(uploadDir);
        Path source = uploadDir.resolve("structured.docx");
        Files.writeString(source, "placeholder", StandardCharsets.UTF_8);

        KnowledgeDocument document = approvedDocument("WORD", "structured.docx");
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
                List.of(structuredWordExtractor()),
                List.of(),
                new ObjectMapper()
        );

        service.parseDocument(10L);

        ArgumentCaptor<KnowledgeDocumentChunk> chunkCaptor = ArgumentCaptor.forClass(KnowledgeDocumentChunk.class);
        verify(chunkMapper).insert(chunkCaptor.capture());
        KnowledgeDocumentChunk chunk = chunkCaptor.getValue();
        assertThat(chunk.getChunkText()).contains("first paragraph").contains("second paragraph");
        assertThat(chunk.getAnchor()).startsWith("paragraph-0:text-0-");
        assertThat(chunk.getSourceLocation()).startsWith("/files/structured.docx#paragraph-0:text-0-");
        assertThat(chunk.getMetadataJson()).contains("\"chunkUnit\":\"paragraph\"");
        assertThat(chunk.getMetadataJson()).contains("\"paragraphIndex\":0");
        assertThat(chunk.getMetadataJson()).contains("\"paragraphIndex\":1");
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

    @Test
    void parseDocumentStripsRepeatedPageChromeAndKeepsImageOnlyPages() throws Exception {
        Path uploadDir = tempDir.resolve("chrome-pdf");
        Files.createDirectories(uploadDir);
        Path source = uploadDir.resolve("chrome.pdf");
        Files.writeString(source, "placeholder", StandardCharsets.UTF_8);

        KnowledgeDocument document = approvedDocument("PDF", "chrome.pdf");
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
                List.of(chromePdfExtractor()),
                List.of(),
                new ObjectMapper()
        );

        service.parseDocument(10L);

        ArgumentCaptor<KnowledgeDocumentChunk> chunkCaptor = ArgumentCaptor.forClass(KnowledgeDocumentChunk.class);
        verify(chunkMapper, org.mockito.Mockito.times(3)).insert(chunkCaptor.capture());
        List<KnowledgeDocumentChunk> chunks = chunkCaptor.getAllValues();
        assertThat(chunks).extracting(KnowledgeDocumentChunk::getPageNumber).containsExactly(1, 2, 3);
        // 页眉/页脚水印（每页重复）已剔除。
        assertThat(chunks.get(0).getChunkText()).contains("火花塞间隙标准值").doesNotContain("jdwx.info");
        assertThat(chunks.get(1).getChunkText()).contains("检查火花塞电极").doesNotContain("家电维修论坛");
        // 纯图片页（只剩水印）保留页码 chunk，文本为空但不丢失页面锚点。
        assertThat(chunks.get(2).getPageNumber()).isEqualTo(3);
        assertThat(chunks.get(2).getChunkText()).isBlank();
        assertThat(chunks.get(2).getTextStartOffset()).isEqualTo(chunks.get(2).getTextEndOffset());
    }

    private DocumentTextExtractor chromePdfExtractor() {
        return new DocumentTextExtractor() {
            @Override
            public boolean supports(KnowledgeDocument document, Path sourcePath) {
                return "PDF".equalsIgnoreCase(document.getFileType());
            }

            @Override
            public String extractText(KnowledgeDocument document, Path sourcePath) {
                return "chrome";
            }

            @Override
            public ExtractedDocumentText extractDocumentText(KnowledgeDocument document, Path sourcePath) {
                return new ExtractedDocumentText(List.of(
                        segment("家电维修论坛 www.jdwx.info\n火花塞间隙标准值 0.7～0.9 mm\nwww.jdwx.info 家电维修论坛", 1, "Page One"),
                        segment("家电维修论坛 www.jdwx.info\n检查火花塞电极与高压帽\nwww.jdwx.info 家电维修论坛", 2, "Page Two"),
                        segment("家电维修论坛 www.jdwx.info\nwww.jdwx.info 家电维修论坛", 3, "Page Three")
                ));
            }

            private ParsedDocumentSegment segment(String text, int page, String sectionTitle) {
                long end = text.length();
                return new ParsedDocumentSegment(
                        text, page, null, sectionTitle, "PDF_NATIVE_TEXT", "test-chrome-parser",
                        0L, end, 0L, end, "[0,0,100,100]", "page-" + page + ":text-0-" + end,
                        null, null, Map.of("pageIndex", page - 1)
                );
            }
        };
    }

    private DocumentTextExtractor structuredPdfExtractor() {
        return new DocumentTextExtractor() {
            @Override
            public boolean supports(KnowledgeDocument document, Path sourcePath) {
                return "PDF".equalsIgnoreCase(document.getFileType());
            }

            @Override
            public String extractText(KnowledgeDocument document, Path sourcePath) {
                return "A".repeat(900) + "\n\n" + "B".repeat(200);
            }

            @Override
            public ExtractedDocumentText extractDocumentText(KnowledgeDocument document, Path sourcePath) {
                return new ExtractedDocumentText(List.of(
                        new ParsedDocumentSegment(
                                "A".repeat(900),
                                1,
                                null,
                                "Page One",
                                "PDF_NATIVE_TEXT",
                                "test-pdf-parser",
                                0L,
                                900L,
                                0L,
                                900L,
                                "[0,0,100,100]",
                                "page-1:text-0-900",
                                null,
                                null,
                                Map.of("pageIndex", 0)
                        ),
                        new ParsedDocumentSegment(
                                "B".repeat(200),
                                2,
                                null,
                                "Page Two",
                                "PDF_NATIVE_TEXT",
                                "test-pdf-parser",
                                902L,
                                1102L,
                                0L,
                                200L,
                                "[0,0,100,100]",
                                "page-2:text-0-200",
                                null,
                                null,
                                Map.of("pageIndex", 1)
                        )
                ));
            }
        };
    }

    private DocumentTextExtractor sectionedPdfExtractor() {
        return new DocumentTextExtractor() {
            @Override
            public boolean supports(KnowledgeDocument document, Path sourcePath) {
                return "PDF".equalsIgnoreCase(document.getFileType());
            }

            @Override
            public String extractText(KnowledgeDocument document, Path sourcePath) {
                return "manual";
            }

            @Override
            public ExtractedDocumentText extractDocumentText(KnowledgeDocument document, Path sourcePath) {
                String text = "摩托车发动机维修手册\n"
                        + "1.2 检查火花塞\n检查电极和间隙。\n"
                        + "1.3 安装火花塞\n按规定扭矩安装。\n"
                        + "1.4 测量压缩压力\n拆下火花塞后测量。";
                return new ExtractedDocumentText(List.of(new ParsedDocumentSegment(
                        text,
                        1,
                        null,
                        "Page One",
                        "PDF_NATIVE_TEXT",
                        "test-section-parser",
                        0L,
                        (long) text.length(),
                        0L,
                        (long) text.length(),
                        "[0,0,100,100]",
                        "page-1:text-0-" + text.length(),
                        null,
                        null,
                        Map.of("pageIndex", 0)
                )));
            }
        };
    }

    private DocumentTextExtractor structuredWordExtractor() {
        return new DocumentTextExtractor() {
            @Override
            public boolean supports(KnowledgeDocument document, Path sourcePath) {
                return "WORD".equalsIgnoreCase(document.getFileType());
            }

            @Override
            public String extractText(KnowledgeDocument document, Path sourcePath) {
                return "first paragraph\n\nsecond paragraph";
            }

            @Override
            public ExtractedDocumentText extractDocumentText(KnowledgeDocument document, Path sourcePath) {
                return new ExtractedDocumentText(List.of(
                        new ParsedDocumentSegment(
                                "first paragraph",
                                null,
                                0,
                                null,
                                "DOCX_TEXT",
                                "test-word-parser",
                                0L,
                                15L,
                                null,
                                null,
                                null,
                                "paragraph-0",
                                null,
                                null,
                                Map.of("paragraphIndex", 0)
                        ),
                        new ParsedDocumentSegment(
                                "second paragraph",
                                null,
                                1,
                                null,
                                "DOCX_TEXT",
                                "test-word-parser",
                                17L,
                                33L,
                                null,
                                null,
                                null,
                                "paragraph-1",
                                null,
                                null,
                                Map.of("paragraphIndex", 1)
                        )
                ));
            }
        };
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
