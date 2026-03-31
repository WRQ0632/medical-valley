package com.medicalvalley.server.common;

import java.util.List;

public record PageResponse<T>(
    long total,
    int page,
    int pageSize,
    int totalPages,
    List<T> records
) {

    public static <T> PageResponse<T> of(List<T> records) {
        return new PageResponse<>(records.size(), 1, records.size(), 1, records);
    }

    public static <T> PageResponse<T> of(List<T> records, long total, int page, int pageSize) {
        int totalPages = pageSize > 0 ? (int) Math.ceil((double) total / pageSize) : 1;
        return new PageResponse<>(total, page, pageSize, totalPages, records);
    }
}
