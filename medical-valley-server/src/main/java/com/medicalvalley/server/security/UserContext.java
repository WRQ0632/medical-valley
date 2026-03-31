package com.medicalvalley.server.security;

public class UserContext {

    private static final ThreadLocal<Object> CURRENT_USER = new ThreadLocal<>();

    public static void setCurrentUser(Object user) {
        CURRENT_USER.set(user);
    }

    @SuppressWarnings("unchecked")
    public static <T> T getCurrentUser() {
        return (T) CURRENT_USER.get();
    }

    public static void clear() {
        CURRENT_USER.remove();
    }
}
