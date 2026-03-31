package com.medicalvalley.server.modules.notice;

public record NoticeItem(
    long id,
    String title,
    String type,
    String content,
    String status,
    String publishTime,
    String publishDate,
    String publisher,
    int views
) {
}
