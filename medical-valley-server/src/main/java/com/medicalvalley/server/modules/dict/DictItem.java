package com.medicalvalley.server.modules.dict;

/**
 * 字典项数据。
 * @param type 字典类型
 * @param code 字典编码
 * @param label 字典标签
 * @param sortOrder 排序序号
 */
public record DictItem(
    String type,
    String code,
    String label,
    int sortOrder
) {}
