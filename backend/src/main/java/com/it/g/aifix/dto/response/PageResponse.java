package com.it.g.aifix.dto.response;

import java.util.List;

public record PageResponse<T>(
        List<T> records,
        long total,
        int page,
        int pageSize,
        long pages
) {
    public static <T> PageResponse<T> of(List<T> records, long total, int page, int pageSize) {
        long pages = pageSize <= 0 ? 0 : (long) Math.ceil(total / (double) pageSize);
        return new PageResponse<>(records, total, page, pageSize, pages);
    }
}
