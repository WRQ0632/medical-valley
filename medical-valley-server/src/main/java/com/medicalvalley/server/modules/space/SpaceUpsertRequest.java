package com.medicalvalley.server.modules.space;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record SpaceUpsertRequest(
    @NotBlank(message = "场地编号不能为空") String code,
    @NotBlank(message = "场地名称不能为空") String name,
    @NotBlank(message = "位置不能为空") String location,
    @NotBlank(message = "楼栋不能为空") String building,
    @NotNull(message = "楼层不能为空")
    @Min(value = 1, message = "楼层不能小于1") Integer floor,
    @NotNull(message = "面积不能为空")
    @Min(value = 1, message = "面积必须大于0") Integer area,
    @NotNull(message = "容纳人数不能为空")
    @Min(value = 1, message = "容纳人数必须大于0") Integer capacity,
    @NotBlank(message = "状态不能为空") String status,
    Long enterpriseId
) {
}
