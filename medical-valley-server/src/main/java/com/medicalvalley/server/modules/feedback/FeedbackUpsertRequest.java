package com.medicalvalley.server.modules.feedback;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record FeedbackUpsertRequest(
    @NotBlank(message = "反馈人不能为空") String userName,
    @NotBlank(message = "反馈类型不能为空") String type,
    @NotBlank(message = "反馈内容不能为空") String content,
    @NotBlank(message = "提交时间不能为空") String submitTime,
    @NotBlank(message = "处理状态不能为空") String status,
    @Min(value = 0, message = "处理时长不能小于 0") Integer processTime
) {
}
