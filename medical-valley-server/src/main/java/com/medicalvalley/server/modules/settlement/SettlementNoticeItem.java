package com.medicalvalley.server.modules.settlement;

public record SettlementNoticeItem(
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
