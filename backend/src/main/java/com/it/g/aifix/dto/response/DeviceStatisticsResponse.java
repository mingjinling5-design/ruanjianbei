package com.it.g.aifix.dto.response;

import java.util.List;
import java.util.Map;

public record DeviceStatisticsResponse(
        Map<String, Long> cards,
        List<Map<String, Object>> statusOverview,
        List<Map<String, Object>> typeDistribution,
        List<Map<String, Object>> maintenanceDueDistribution
) {
}
