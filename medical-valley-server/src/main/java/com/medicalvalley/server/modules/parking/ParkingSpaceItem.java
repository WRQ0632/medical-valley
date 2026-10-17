package com.medicalvalley.server.modules.parking;

/**
 * 车位信息数据。
 * @param id 车位ID
 * @param spaceNo 车位编号
 * @param location 位置
 * @param areaCode 停车区域
 * @param plate 车牌号
 * @param enterpriseId 所属企业ID（无关联时为 null）
 * @param enterprise 所属企业
 * @param ownerName 车主姓名
 * @param status 状态
 * @param entryTime 进入时间
 */
public record ParkingSpaceItem(
    long id,
    String spaceNo,
    String location,
    String areaCode,
    String plate,
    Long enterpriseId,
    String enterprise,
    String ownerName,
    String status,
    String entryTime
) {
}
