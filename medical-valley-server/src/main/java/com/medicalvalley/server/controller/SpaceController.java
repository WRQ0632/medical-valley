package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.modules.space.SpaceItem;
import com.medicalvalley.server.modules.space.SpaceUpsertRequest;
import com.medicalvalley.server.security.RequirePermission;
import com.medicalvalley.server.service.SpaceService;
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
 * 空间控制器
 * 处理医疗空间信息管理相关业务，包括空间的增删改查操作
 *
 * @author Medical Valley
 */
@RestController
@RequestMapping("/api/spaces")
public class SpaceController {

    private final SpaceService spaceService;

    public SpaceController(SpaceService spaceService) {
        this.spaceService = spaceService;
    }

    /** 查询空间筛选器可用的楼宇选项。 */
    @GetMapping("/buildings")
    @RequirePermission("space:view")
    public ApiResponse<List<String>> buildings() {
        return ApiResponse.success(spaceService.listBuildingOptions());
    }

    /**
     * 获取空间列表
     * 分页查询空间信息，支持按楼宇、关键字筛选
     *
     * @param building 楼宇名称筛选条件，可选
     * @param keyword 搜索关键字，用于匹配空间名称或其他字段，可选
     * @param page 页码，默认第1页
     * @param pageSize 每页记录数，默认500条（对齐前端全量展示现状）
     * @return ApiResponse 包含空间分页列表数据
     */
    @GetMapping
    @RequirePermission("space:view")
    public ApiResponse<PageResponse<SpaceItem>> list(
        @RequestParam(required = false) String building,
        @RequestParam(required = false) String keyword,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "500") int pageSize
    ) {
        return ApiResponse.success(spaceService.listSpaces(building, keyword, page, pageSize));
    }

    /**
     * 获取空间详情
     * 根据空间ID查询空间的详细信息
     *
     * @param id 空间唯一标识
     * @return ApiResponse 包含空间详细信息
     */
    @GetMapping("/{id}")
    @RequirePermission("space:view")
    public ApiResponse<SpaceItem> detail(@PathVariable long id) {
        return ApiResponse.success(spaceService.getSpace(id));
    }

    /**
     * 创建空间
     * 添加新的空间信息到系统
     *
     * @param request 空间创建请求参数，包含空间名称、位置、面积、状态等必填信息
     * @return ApiResponse 包含创建成功的空间信息
     */
    @PostMapping
    @RequirePermission("space:create")
    public ApiResponse<SpaceItem> create(@Valid @RequestBody SpaceUpsertRequest request) {
        return ApiResponse.success("创建成功", spaceService.createSpace(request));
    }

    /**
     * 更新空间信息
     * 修改指定空间的信息
     *
     * @param id 空间唯一标识
     * @param request 空间更新请求参数，包含需要修改的字段
     * @return ApiResponse 包含更新后的空间信息
     */
    @PutMapping("/{id}")
    @RequirePermission("space:update")
    public ApiResponse<SpaceItem> update(@PathVariable long id, @Valid @RequestBody SpaceUpsertRequest request) {
        return ApiResponse.success("更新成功", spaceService.updateSpace(id, request));
    }

    /**
     * 删除空间
     * 从系统中移除指定的空间记录
     *
     * @param id 空间唯一标识
     * @return ApiResponse 包含操作结果
     */
    @DeleteMapping("/{id}")
    @RequirePermission("space:delete")
    public ApiResponse<Void> delete(@PathVariable long id) {
        spaceService.deleteSpace(id);
        return ApiResponse.success("删除成功", null);
    }
}
