package com.medicalvalley.server.common;

import com.medicalvalley.server.service.SettlementAccountDisabledException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理器。
 * 统一处理Controller层的各类异常，返回标准化的API响应。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 将上传文件超限错误转换为统一的 413 响应。 */
    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    @ResponseStatus(HttpStatus.PAYLOAD_TOO_LARGE)
    public ApiResponse<Void> handleUploadSize(Exception e) {
        return ApiResponse.failure("文件不能超过 5 MB");
    }

    /** 返回 AI 限流错误及客户端可遵循的重试等待秒数。 */
    @ExceptionHandler(com.medicalvalley.server.ai.service.AiTrafficRejectedException.class)
    public org.springframework.http.ResponseEntity<ApiResponse<Void>> handleAiTraffic(
            com.medicalvalley.server.ai.service.AiTrafficRejectedException e) {
        return org.springframework.http.ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
            .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
            .header("Retry-After", String.valueOf(e.retryAfterSeconds()))
            .body(ApiResponse.failure(e.getMessage()));
    }

    /** 满载时立即拒绝，客户端可稍后重试；不进入密码计算或认证事务。 */
    @ExceptionHandler(com.medicalvalley.server.security.AuthenticationBusyException.class)
    public org.springframework.http.ResponseEntity<ApiResponse<Void>> handleAuthenticationBusy(
            com.medicalvalley.server.security.AuthenticationBusyException e) {
        return org.springframework.http.ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
            .header("Retry-After", "1")
            .body(ApiResponse.failure(e.getMessage()));
    }

    /** 失败窗口与提交配额使用同一泛化响应，不披露来源或账号计数。 */
    @ExceptionHandler(com.medicalvalley.server.security.AuthenticationWindowException.class)
    public org.springframework.http.ResponseEntity<ApiResponse<Void>> handleAuthenticationWindow(
            com.medicalvalley.server.security.AuthenticationWindowException e) {
        return org.springframework.http.ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
            .header("Retry-After", String.valueOf(e.retryAfterSeconds()))
            .body(ApiResponse.failure(com.medicalvalley.server.security.AuthenticationWindowException.CODE, e.getMessage()));
    }

    /** 将资源版本冲突转换为统一的 409 响应。 */
    @ExceptionHandler(ResourceConflictException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiResponse<Void> handleConflict(ResourceConflictException e) {
        return ApiResponse.failure(e.getMessage());
    }

    /**
     * 处理非法参数异常。
     * @param e 非法参数异常
     * @return 失败响应
     */
    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> handleIllegalArgument(IllegalArgumentException e) {
        return ApiResponse.failure(e.getMessage());
    }

    /**
     * 处理唯一键冲突异常（并发写入兜底，正常由业务预检拦截）。
     * @param e 唯一键冲突异常
     * @return 失败响应
     */
    @ExceptionHandler(DuplicateKeyException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiResponse<Void> handleDuplicateKey(DuplicateKeyException e) {
        return ApiResponse.failure("数据已存在，请勿重复提交");
    }

    /** 提供稳定错误码，使企业端能区分账号禁用与普通权限不足。 */
    @ExceptionHandler(SettlementAccountDisabledException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ApiResponse<Void> handleSettlementAccountDisabled(SettlementAccountDisabledException e) {
        return ApiResponse.failure(SettlementAccountDisabledException.CODE, e.getMessage());
    }

    @ExceptionHandler(com.medicalvalley.server.security.PasswordChangeRequiredException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ApiResponse<Void> handlePasswordRequired(com.medicalvalley.server.security.PasswordChangeRequiredException e) {
        return ApiResponse.failure(com.medicalvalley.server.security.PasswordChangeRequiredException.CODE, e.getMessage());
    }

    /**
     * 处理安全异常（如权限不足）。
     * @param e 安全异常
     * @return 失败响应
     */
    @ExceptionHandler(SecurityException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ApiResponse<Void> handleSecurity(SecurityException e) {
        return ApiResponse.failure(e.getMessage());
    }

    /**
     * 处理参数校验异常。
     * @param e 参数校验异常
     * @return 失败响应，包含字段级别的错误信息
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> handleValidation(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
            .map(error -> error.getField() + ": " + error.getDefaultMessage())
            .findFirst()
            .orElse("参数校验失败");
        return ApiResponse.failure(message);
    }

    /**
     * 处理通用异常。
     * @param e 通用异常
     * @return 失败响应，记录日志
     */
    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ApiResponse<Void> handleGeneral(Exception e) {
        log.error("服务器内部错误", e);
        return ApiResponse.failure("服务器内部错误，请稍后重试");
    }
}
