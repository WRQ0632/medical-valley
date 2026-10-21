package com.medicalvalley.server.modules.settlement;

/**
 * 入驻申请材料元数据（不含二进制内容）。
 * @param id 材料ID
 * @param applyId 所属申请ID
 * @param fileName 文件名
 * @param mimeType MIME 类型
 * @param sizeBytes 文件大小（字节）
 * @param createdAt 上传时间
 */
public record ApplyMaterialItem(
    long id,
    long applyId,
    String fileName,
    String mimeType,
    long sizeBytes,
    String createdAt
) {
}
