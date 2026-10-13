package com.medicalvalley.server.common;

/** 过期页面或重复请求内容冲突，客户端须重新确认，不能直接覆盖。 */
public class ResourceConflictException extends RuntimeException {
    public ResourceConflictException(String message) { super(message); }
}
