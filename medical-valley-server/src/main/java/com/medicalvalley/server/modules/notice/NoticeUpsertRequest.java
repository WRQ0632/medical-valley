package com.medicalvalley.server.modules.notice;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record NoticeUpsertRequest(
    @NotBlank(message = "公告标题不能为空") String title,
    @NotBlank(message = "公告类型不能为空") String type,
    @NotBlank(message = "公告内容不能为空") String content,
    @NotBlank(message = "公告状态不能为空") String status,
    @NotBlank(message = "发布日期不能为空") String publishDate,
    @NotBlank(message = "发布人不能为空") String publisher,
    @Min(value = 0, message = "浏览量不能小于 0") Integer views
) {
}
