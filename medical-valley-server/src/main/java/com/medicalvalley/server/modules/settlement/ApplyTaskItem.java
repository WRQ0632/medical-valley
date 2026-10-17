package com.medicalvalley.server.modules.settlement;

import java.util.List;

/** 企业账号自己的办理草稿；正式申请归属仍由 SettlementService 决定。 */
public record ApplyTaskItem(String id, String status, int revision, SettlementApplyRequest payload,
        Long applyId, String applyNo, List<Material> materials) {
    /** 办理任务中暂存材料的元数据及识别建议。 */
    public record Material(long id, String fileName, String mimeType, long sizeBytes,
            String category, String recognitionStatus, String suggestedEnterpriseName) {}

    /** 保存任务资料时使用的版本号和申请表单。 */
    public record SaveRequest(int expectedRevision, SettlementApplyRequest payload) {}

    /** 确认提交任务时使用的版本号和用户确认状态。 */
    public record SubmitRequest(int expectedRevision, boolean confirmed) {}
}
