package com.medicalvalley.server.modules.notice;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/**
 * 公告创建/更新请求参数。
 * @param title 标题
 * @param type 公告类型
 * @param content 内容
 * @param status 状态
 * @param publishDate 发布日期
 * @param publisher 发布人
 * @param views 浏览量
 */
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
