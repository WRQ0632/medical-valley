package com.medicalvalley.server.modules.feedback;

public record FeedbackItem(
    String id,
    String userName,
    String type,
    String content,
    String submitTime,
    String status,
    Integer processTime
) {
}
