package com.medicalvalley.server.modules.notice;

/** 已登录园区用户的公告收件箱条目。 */
public record NoticeInboxItem(
    long id,
    String title,
    String type,
    String content,
    String publishTime,
    boolean hasRead
) {}
