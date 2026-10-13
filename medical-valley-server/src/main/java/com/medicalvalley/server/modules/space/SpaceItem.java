package com.medicalvalley.server.modules.space;

/**
 * 场地信息数据。
 * @param id 场地ID
 * @param code 场地编号
 * @param name 场地名称
 * @param location 位置
 * @param building 楼栋
 * @param floor 楼层
 * @param area 面积
 * @param capacity 容纳人数
 * @param status 状态
 * @param enterpriseId 所属企业ID（无关联时为 null）
 * @param enterprise 所属企业
 */
public record SpaceItem(
    long id,
    String code,
    String name,
    String location,
    String building,
    int floor,
    int area,
    int capacity,
    String status,
    Long enterpriseId,
    String enterprise
) {
}
