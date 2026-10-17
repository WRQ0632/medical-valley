package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.modules.parking.ParkingSpaceItem;
import com.medicalvalley.server.modules.parking.ParkingBatchAssignmentRequest;
import com.medicalvalley.server.modules.parking.ParkingUpsertRequest;
import com.medicalvalley.server.security.RequirePermission;
import com.medicalvalley.server.service.ParkingService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 停车场控制器
 * 处理停车场车位信息管理相关业务，包括车位的增删改查操作
 *
 * @author Medical Valley
 */
@RestController
@RequestMapping("/api/parkings")
public class ParkingController {

    private final ParkingService parkingService;

    public ParkingController(ParkingService parkingService) {
        this.parkingService = parkingService;
    }

    /** 查询车位筛选器可用的区域选项。 */
    @GetMapping("/areas")
    @RequirePermission("parking:view")
    public ApiResponse<List<String>> areas() {
        return ApiResponse.success(parkingService.listAreaOptions());
    }

    /** 将所选车位批量关联到目标企业或解除关联。
     * @param request 车位 ID 列表和目标企业 ID
     * @return 空响应
     */
    @PostMapping("/batch-assignment")
    @RequirePermission("parking:assign")
    public ApiResponse<Void> assignEnterprise(@Valid @RequestBody ParkingBatchAssignmentRequest request) {
        Long firstId = request.ids() == null || request.ids().isEmpty() ? null : request.ids().getFirst();
        parkingService.updateParkingEnterpriseAssignments(
            firstId, request.ids(), request.enterpriseId());
        return ApiResponse.success("车位企业关联已更新", null);
    }

    /**
     * 获取车位列表
     * 分页查询车位信息，支持按区域、关键字筛选
     *
     * @param area 区域筛选条件，可选（如：A区、B区）
     * @param keyword 搜索关键字，用于匹配车位编号或其他字段，可选
     * @param page 页码，默认第1页
     * @param pageSize 每页记录数，默认500条（对齐前端全量展示现状）
     * @return ApiResponse 包含车位分页列表数据
     */
    @GetMapping
    @RequirePermission("parking:view")
    public ApiResponse<PageResponse<ParkingSpaceItem>> list(
        @RequestParam(required = false) String area,
        @RequestParam(required = false) String keyword,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "500") int pageSize
    ) {
        return ApiResponse.success(parkingService.listParking(area, keyword, page, pageSize));
    }

    /**
     * 获取车位详情
     * 根据车位ID查询车位的详细信息
     *
     * @param id 车位唯一标识
     * @return ApiResponse 包含车位详细信息
     */
    @GetMapping("/{id}")
    @RequirePermission("parking:view")
    public ApiResponse<ParkingSpaceItem> detail(@PathVariable long id) {
        return ApiResponse.success(parkingService.getParking(id));
    }

    /**
     * 创建车位
     * 添加新的车位信息到系统
     *
     * @param request 车位创建请求参数，包含车位编号、区域、状态、租金等必填信息
     * @return ApiResponse 包含创建成功的车位信息
     */
    @PostMapping
    @RequirePermission("parking:create")
    public ApiResponse<ParkingSpaceItem> create(@Valid @RequestBody ParkingUpsertRequest request) {
        return ApiResponse.success("创建成功", parkingService.createParking(request));
    }

    /**
     * 更新车位信息
     * 修改指定车位的信息
     *
     * @param id 车位唯一标识
     * @param request 车位更新请求参数，包含需要修改的字段
     * @return ApiResponse 包含更新后的车位信息
     */
    @PutMapping("/{id}")
    @RequirePermission("parking:update")
    public ApiResponse<ParkingSpaceItem> update(@PathVariable long id, @Valid @RequestBody ParkingUpsertRequest request) {
        return ApiResponse.success("更新成功", parkingService.updateParking(id, request));
    }

    /**
     * 删除车位
     * 从系统中移除指定的车位记录
     *
     * @param id 车位唯一标识
     * @return ApiResponse 包含操作结果
     */
    @DeleteMapping("/{id}")
    @RequirePermission("parking:delete")
    public ApiResponse<Void> delete(@PathVariable long id) {
        parkingService.deleteParking(id);
        return ApiResponse.success("删除成功", null);
    }
}
