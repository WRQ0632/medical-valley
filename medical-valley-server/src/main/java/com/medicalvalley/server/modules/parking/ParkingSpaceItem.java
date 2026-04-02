package com.medicalvalley.server.modules.parking;

/**
 * 车位信息数据。
 * @param id 车位ID
 * @param spaceNo 车位编号
 * @param location 位置
 * @param plate 车牌号
 * @param enterprise 所属企业
 * @param ownerName 车主姓名
 * @param status 状态
 * @param entryTime 进入时间
 */
public record ParkingSpaceItem(
    long id,
    String spaceNo,
    String location,
    String plate,
    String enterprise,
    String ownerName,
    String status,
    String entryTime
) {
}
