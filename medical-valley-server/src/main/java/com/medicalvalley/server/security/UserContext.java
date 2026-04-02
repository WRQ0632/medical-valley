package com.medicalvalley.server.security;

/**
 * 用户上下文工具类。
 * 使用ThreadLocal存储当前请求的用户信息，确保线程安全。
 * 在请求处理完成后通过AuthInterceptor清除上下文。
 */
public class UserContext {

    private static final ThreadLocal<Object> CURRENT_USER = new ThreadLocal<>();

    /**
     * 设置当前线程的用户对象。
     * @param user 用户对象（AuthUser或SettlementAuthUser）
     */
    public static void setCurrentUser(Object user) {
        CURRENT_USER.set(user);
    }

    /**
     * 获取当前线程的用户对象。
     * @param <T> 用户类型
     * @return 当前用户对象，若不存在则返回null
     */
    @SuppressWarnings("unchecked")
    public static <T> T getCurrentUser() {
        return (T) CURRENT_USER.get();
    }

    /**
     * 清除当前线程的用户上下文。
     * 在请求处理完成后调用，防止内存泄漏。
     */
    public static void clear() {
        CURRENT_USER.remove();
    }
}
