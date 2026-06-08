package com.it.g.aifix.controller;

import com.it.g.aifix.service.WorkOrderService;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Map;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class WorkOrderControllerTest {

    @Test
    void updateWorkOrderDelegatesToService() throws Exception {
        WorkOrderService service = mock(WorkOrderService.class);
        when(service.update(eq("1"), eq(Map.of("status", "IN_PROGRESS"))))
                .thenReturn(Map.of("id", "1", "status", "IN_PROGRESS"));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new WorkOrderController(service)).build();

        mockMvc.perform(put("/api/work-orders/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "IN_PROGRESS"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value("1"))
                .andExpect(jsonPath("$.data.status").value("IN_PROGRESS"));

        verify(service).update(eq("1"), eq(Map.of("status", "IN_PROGRESS")));
    }

    @Test
    void closeWorkOrderDelegatesToService() throws Exception {
        WorkOrderService service = mock(WorkOrderService.class);
        when(service.close(eq("1"), eq(Map.of("record", "done"))))
                .thenReturn(Map.of("id", "1", "status", "CLOSED"));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new WorkOrderController(service)).build();

        mockMvc.perform(post("/api/work-orders/1/close")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "record": "done"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value("1"))
                .andExpect(jsonPath("$.data.status").value("CLOSED"));

        verify(service).close(eq("1"), eq(Map.of("record", "done")));
    }
}
