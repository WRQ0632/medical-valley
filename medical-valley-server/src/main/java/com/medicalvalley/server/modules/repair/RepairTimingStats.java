package com.medicalvalley.server.modules.repair;

/** 全量工单的有效时间样本汇总；零样本平均数为null，JSON可省略该字段。
 * @param responseSampleCount 接收及首次处理时间有效的样本数
 * @param avgResponseMinutes 接收至首次处理的平均分钟数，不是维修劳动时长
 * @param completionSampleCount 已完成且接收/完成时间有效的样本数
 * @param avgCompletionMinutes 接收至完成的平均分钟数，不计负耗时
 */
public record RepairTimingStats(
    long responseSampleCount,
    Double avgResponseMinutes,
    long completionSampleCount,
    Double avgCompletionMinutes
) {}
