package com.medicalvalley.server.ai.service;

public class AiTrafficRejectedException extends RuntimeException {
    private final int retryAfterSeconds;
    public AiTrafficRejectedException(String message, int retryAfterSeconds) {
        super(message);
        this.retryAfterSeconds = retryAfterSeconds;
    }
    public int retryAfterSeconds() { return retryAfterSeconds; }
}
