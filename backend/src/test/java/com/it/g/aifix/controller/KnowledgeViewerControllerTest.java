package com.it.g.aifix.controller;

import com.it.g.aifix.service.KnowledgeViewerService;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class KnowledgeViewerControllerTest {

    @Test
    void fileStreamsPdfInlineWithNosniff() throws Exception {
        KnowledgeViewerService service = mock(KnowledgeViewerService.class);
        when(service.documentFile(10L)).thenReturn(new KnowledgeViewerService.DocumentFilePayload(
                "manual.pdf",
                "application/pdf",
                new ByteArrayResource("pdf".getBytes())
        ));

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new KnowledgeViewerController(service)).build();

        mockMvc.perform(get("/api/knowledge/documents/10/file"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("inline")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("manual.pdf")));
    }

    @Test
    void fileForUnknownTypeUsesAttachmentDisposition() throws Exception {
        KnowledgeViewerService service = mock(KnowledgeViewerService.class);
        when(service.documentFile(10L)).thenReturn(new KnowledgeViewerService.DocumentFilePayload(
                "manual.html",
                "application/octet-stream",
                new ByteArrayResource("<html></html>".getBytes())
        ));

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new KnowledgeViewerController(service)).build();

        mockMvc.perform(get("/api/knowledge/documents/10/file"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("attachment")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("manual.html")));
    }
}
