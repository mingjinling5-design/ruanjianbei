package com.it.g.aifix.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.domain.AiFeedbackSeverity;
import com.it.g.aifix.domain.AiFeedbackStatus;
import com.it.g.aifix.domain.AiFeedbackType;
import com.it.g.aifix.dto.AiFeedbackSubmitRequest;
import com.it.g.aifix.dto.AuditFeedbackRequest;
import com.it.g.aifix.dto.response.AiFeedbackResponse;
import com.it.g.aifix.entity.AiFeedback;
import com.it.g.aifix.mapper.AiFeedbackMapper;
import com.it.g.aifix.security.AuthPrincipal;
import com.it.g.aifix.security.UserContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AiFeedbackServiceTest {

    @AfterEach
    void clearContext() {
        UserContextHolder.clear();
    }

    @Test
    void submitKeepsOldRequestCompatibleWithDefaultClassification() {
        Fixture fixture = new Fixture();
        UserContextHolder.set(new AuthPrincipal(12L, "u12", List.of("USER")));

        AiFeedback feedback = fixture.service.submit(new AiFeedbackSubmitRequest(
                "conv-1",
                "msg-1",
                1L,
                "  变频器过流报警如何处理？  ",
                "原AI回答",
                "  应先检查负载。  ",
                null,
                null,
                null,
                null
        ));

        ArgumentCaptor<AiFeedback> captor = ArgumentCaptor.forClass(AiFeedback.class);
        verify(fixture.feedbackMapper).insert(captor.capture());
        AiFeedback saved = captor.getValue();
        assertThat(saved.getFeedbackType()).isEqualTo(AiFeedbackType.OTHER);
        assertThat(saved.getSeverity()).isEqualTo(AiFeedbackSeverity.MEDIUM);
        assertThat(saved.getTagsJson()).isEqualTo("[]");
        assertThat(saved.getExpectedSourcesJson()).isEqualTo("[]");
        assertThat(saved.getQuestionText()).isEqualTo("变频器过流报警如何处理？");
        assertThat(saved.getCorrectedAnswer()).isEqualTo("应先检查负载。");

        AiFeedbackResponse response = AiFeedbackResponse.from(feedback);
        assertThat(response.feedbackType()).isEqualTo(AiFeedbackType.OTHER);
        assertThat(response.severity()).isEqualTo(AiFeedbackSeverity.MEDIUM);
        assertThat(response.tags()).isEmpty();
        assertThat(response.expectedSources()).isEmpty();
    }

    @Test
    void submitNormalizesClassificationAndJsonLists() {
        Fixture fixture = new Fixture();
        UserContextHolder.set(new AuthPrincipal(12L, "u12", List.of("USER")));

        AiFeedback feedback = fixture.service.submit(new AiFeedbackSubmitRequest(
                "conv-1",
                "msg-1",
                1L,
                "问题",
                null,
                "修正答案",
                " source_error ",
                " high ",
                List.of("  变频器  ", "", "引用缺失", "变频器"),
                List.of("DX-2025维修手册 第3章", "  ")
        ));

        assertThat(feedback.getFeedbackType()).isEqualTo(AiFeedbackType.SOURCE_ERROR);
        assertThat(feedback.getSeverity()).isEqualTo(AiFeedbackSeverity.HIGH);
        assertThat(feedback.getTagsJson()).contains("变频器").contains("引用缺失");
        assertThat(feedback.getExpectedSourcesJson()).contains("DX-2025维修手册 第3章");

        AiFeedbackResponse response = AiFeedbackResponse.from(feedback);
        assertThat(response.tags()).containsExactly("变频器", "引用缺失");
        assertThat(response.expectedSources()).containsExactly("DX-2025维修手册 第3章");
    }

    @Test
    void submitRejectsUnsupportedClassification() {
        Fixture fixture = new Fixture();
        UserContextHolder.set(new AuthPrincipal(12L, "u12", List.of("USER")));

        assertThatThrownBy(() -> fixture.service.submit(new AiFeedbackSubmitRequest(
                null,
                null,
                null,
                "问题",
                null,
                "修正答案",
                "BAD_TYPE",
                "MEDIUM",
                null,
                null
        )))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("feedbackType 不支持");
    }

    @Test
    void auditApproveRejectsGenericFeedbackPhraseAsCorrection() {
        Fixture fixture = new Fixture();
        UserContextHolder.set(new AuthPrincipal(12L, "u12", List.of("USER")));
        AiFeedback feedback = new AiFeedback();
        feedback.setId(99L);
        feedback.setFeedbackStatus(AiFeedbackStatus.PENDING);
        feedback.setOriginalAnswer("建议先停机断电检查，再联系厂家。");
        feedback.setCorrectedAnswer("建议先停机断电检查，再联系厂家。当前知识库无直接证据，可沉淀为知识库经验，请审核该回答。");
        when(fixture.feedbackMapper.selectById(99L)).thenReturn(feedback);

        assertThatThrownBy(() -> fixture.service.audit(
                99L,
                new AuditFeedbackRequest(true, null, "ok")
        ))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("不能直接入库");
        verify(fixture.feedbackMapper, never()).updateById(any(AiFeedback.class));
    }

    private static class Fixture {
        private final AiFeedbackMapper feedbackMapper = mock(AiFeedbackMapper.class);
        private final AiFeedbackService service = new AiFeedbackService(
                feedbackMapper,
                null,
                new ObjectMapper()
        );

        private Fixture() {
            when(feedbackMapper.insert(any(AiFeedback.class))).thenAnswer(invocation -> {
                AiFeedback feedback = invocation.getArgument(0, AiFeedback.class);
                feedback.setId(101L);
                return 1;
            });
        }
    }
}
