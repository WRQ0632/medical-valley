package com.medicalvalley.server.modules.feedback;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 反馈创建/更新请求参数。
 * @param userName 用户名
 * @param enterpriseId 所属企业ID（企业入驻端提交时自动带入，管理端可为空）
 * @param type 反馈类型
 * @param content 反馈内容
 * @param submitTime 提交时间
 * @param status 处理状态
 * @param processTime 处理时长
 * @param replyContent 园区回复内容
 */
public record FeedbackUpsertRequest(
    @NotBlank(message = "反馈人不能为空") String userName,
    Long enterpriseId,
    @NotBlank(message = "反馈类型不能为空") String type,
    @NotBlank(message = "反馈内容不能为空") String content,
    @NotBlank(message = "提交时间不能为空") String submitTime,
    @NotBlank(message = "处理状态不能为空") String status,
    @Min(value = 0, message = "处理时长不能小于 0") Integer processTime,
    @Size(max = 1000, message = "回复内容不能超过 1000 个字符") String replyContent
) {
}
