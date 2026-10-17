package com.medicalvalley.server.common;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * API统一响应封装类。
 * 用于所有HTTP接口的响应格式统一，包含成功/失败状态、消息和数据。
 * @param <T> 数据类型
 */
public record ApiResponse<T>(boolean success, String message, T data,
                             @JsonInclude(JsonInclude.Include.NON_NULL) String code) {

    /** 保持普通成功与失败响应的三参数构造兼容。 */
    public ApiResponse(boolean success, String message, T data) {
        this(success, message, data, null);
    }

    /**
     * 创建成功响应。
     * @param data 响应数据
     * @param <T> 数据类型
     * @return 成功响应对象
     */
    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(true, "ok", data);
    }

    /**
     * 创建带自定义消息的成功响应。
     * @param message 自定义消息
     * @param data 响应数据
     * @param <T> 数据类型
     * @return 成功响应对象
     */
    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(true, message, data);
    }

    /**
     * 创建失败响应。
     * @param message 错误消息
     * @param <T> 数据类型
     * @return 失败响应对象
     */
    public static <T> ApiResponse<T> failure(String message) {
        return new ApiResponse<>(false, message, null);
    }

    /** 创建带稳定错误码的失败响应。 */
    public static <T> ApiResponse<T> failure(String code, String message) {
        return new ApiResponse<>(false, message, null, code);
    }
}
