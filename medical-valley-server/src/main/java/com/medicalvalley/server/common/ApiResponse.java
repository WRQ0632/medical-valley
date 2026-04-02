package com.medicalvalley.server.common;

/**
 * API统一响应封装类。
 * 用于所有HTTP接口的响应格式统一，包含成功/失败状态、消息和数据。
 * @param <T> 数据类型
 */
public record ApiResponse<T>(boolean success, String message, T data) {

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
}
