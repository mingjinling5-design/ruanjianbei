package com.it.g.aifix.dto;

import java.util.List;
import java.util.Map;

public record DeviceBatchRequest(
        String action,
        List<Long> ids,
        Map<String, Object> payload
) {
}
