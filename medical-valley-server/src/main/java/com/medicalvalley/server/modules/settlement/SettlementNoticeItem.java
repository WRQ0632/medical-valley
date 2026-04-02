package com.medicalvalley.server.modules.settlement;

/**
 * 入驻平台公告信息数据。
 * @param id 公告ID
 * @param title 标题
 * @param type 公告类型
 * @param content 内容
 * @param status 状态
 * @param publishTime 发布时间
 * @param publishDate 发布日期
 * @param publisher 发布人
 * @param views 浏览量
 */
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
