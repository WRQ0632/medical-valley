package com.medicalvalley.server.modules.parking;

import jakarta.validation.constraints.NotBlank;

public record ParkingUpsertRequest(
    @NotBlank(message = "车位编号不能为空") String spaceNo,
    @NotBlank(message = "位置不能为空") String location,
    @NotBlank(message = "区域不能为空") String areaCode,
    String plate,
    Long enterpriseId,
    String ownerName,
    @NotBlank(message = "状态不能为空") String status
) {}