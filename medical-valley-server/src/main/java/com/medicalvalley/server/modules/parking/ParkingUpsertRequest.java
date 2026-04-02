package com.medicalvalley.server.modules.parking;

import jakarta.validation.constraints.NotBlank;

/**
 * 车位创建/更新请求参数。
 * @param spaceNo 车位编号
 * @param location 位置
 * @param areaCode 区域代码
 * @param plate 车牌号
 * @param enterpriseId 所属企业ID
 * @param ownerName 车主姓名
 * @param status 状态
 */
public record ParkingUpsertRequest(
    @NotBlank(message = "车位编号不能为空") String spaceNo,
    @NotBlank(message = "位置不能为空") String location,
    @NotBlank(message = "区域不能为空") String areaCode,
    String plate,
    Long enterpriseId,
    String ownerName,
    @NotBlank(message = "状态不能为空") String status
) {}