package com.medicalvalley.server.modules.space;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 场地创建/更新请求参数。
 * @param code 场地编号
 * @param name 场地名称
 * @param location 位置
 * @param building 楼栋
 * @param floor 楼层
 * @param area 面积
 * @param capacity 容纳人数
 * @param status 状态
 * @param enterpriseId 所属企业ID
 */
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
