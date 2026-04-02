package com.medicalvalley.server.common;

import java.util.List;

/**
 * 分页响应封装类。
 * 用于列表接口的分页返回，包含总数、页码、页大小、总页数和数据列表。
 * @param <T> 数据类型
 */
public record PageResponse<T>(
    long total,
    int page,
    int pageSize,
    int totalPages,
    List<T> records
) {

    /**
     * 创建单页响应（不分页场景）。
     * @param records 数据列表
     * @param <T> 数据类型
     * @return 分页响应对象
     */
    public static <T> PageResponse<T> of(List<T> records) {
        return new PageResponse<>(records.size(), 1, records.size(), 1, records);
    }

    /**
     * 创建分页响应。
     * @param records 当前页数据列表
     * @param total 总记录数
     * @param page 当前页码
     * @param pageSize 每页大小
     * @param <T> 数据类型
     * @return 分页响应对象
     */
    public static <T> PageResponse<T> of(List<T> records, long total, int page, int pageSize) {
        int totalPages = pageSize > 0 ? (int) Math.ceil((double) total / pageSize) : 1;
        return new PageResponse<>(total, page, pageSize, totalPages, records);
    }
}
