package com.medicalvalley.server.modules.repair;

/**
 * 维修工单数据。
 * @param id 工单ID
 * @param repairNo 工单编号
 * @param type 维修类型
 * @param content 维修内容
 * @param reporter 报修人
 * @param phone 联系电话
 * @param submitTime 提交时间
 * @param status 状态
 * @param handler 处理人
 * @param progress 处理进度
 */
public record RepairItem(
    long id,
    String repairNo,
    String type,
    String content,
    String reporter,
    String phone,
    String submitTime,
    String status,
    String handler,
    int progress,
    long revision
) {
    public RepairItem(long id, String repairNo, String type, String content, String reporter,
            String phone, String submitTime, String status, String handler, int progress) {
        this(id,repairNo,type,content,reporter,phone,submitTime,status,handler,progress,0);
    }
}
