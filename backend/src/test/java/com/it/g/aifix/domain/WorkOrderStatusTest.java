package com.it.g.aifix.domain;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class WorkOrderStatusTest {

    @Test
    void acceptedTimestampPromotesLegacyStatusesToProcessing() {
        LocalDateTime acceptedAt = LocalDateTime.of(2026, 8, 5, 10, 0);

        assertThat(WorkOrderStatus.normalize("待接单", acceptedAt)).isEqualTo(WorkOrderStatus.PROCESSING);
        assertThat(WorkOrderStatus.normalize("待分派", acceptedAt)).isEqualTo(WorkOrderStatus.PROCESSING);
        assertThat(WorkOrderStatus.normalize("PENDING", acceptedAt)).isEqualTo(WorkOrderStatus.PROCESSING);
        assertThat(WorkOrderStatus.progress("待接单", null, acceptedAt)).isEqualTo(55);
    }

    @Test
    void canonicalStatusAndProgressAreStableForBothClients() {
        assertThat(WorkOrderStatus.normalize("COMPLETED", null)).isEqualTo(WorkOrderStatus.COMPLETED);
        assertThat(WorkOrderStatus.normalize("CLOSED", null)).isEqualTo(WorkOrderStatus.CLOSED);
        assertThat(WorkOrderStatus.progress("待确认", 85, null)).isEqualTo(90);
        assertThat(WorkOrderStatus.progress("已关闭", 20, null)).isEqualTo(100);
        assertThat(WorkOrderStatus.isClosed("已完成")).isTrue();
    }
}
