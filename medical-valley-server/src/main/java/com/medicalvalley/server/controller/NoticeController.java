package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.modules.notice.NoticeItem;
import com.medicalvalley.server.modules.notice.NoticeUpsertRequest;
import com.medicalvalley.server.security.RequirePermission;
import com.medicalvalley.server.service.NoticeService;
import jakarta.validation.Valid;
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
 * 公告控制器
 * 处理系统公告信息管理相关业务，包括公告的增删改查操作
 *
 * @author Medical Valley
 */
@RestController
@RequestMapping("/api/notices")
public class NoticeController {

    private final NoticeService noticeService;

    public NoticeController(NoticeService noticeService) {
        this.noticeService = noticeService;
    }

    /**
     * 获取公告列表
     * 分页查询公告信息，支持按发布范围筛选
     *
     * @param range 公告发布范围筛选条件，可选（如：全局、部门、特定企业）
     * @param status 公告状态筛选，可选（缺省仅已发布；all 返回全部状态，含草稿与已下线）
     * @param page 页码，默认第1页
     * @param pageSize 每页记录数，默认500条（对齐前端全量展示现状）
     * @return ApiResponse 包含公告分页列表数据
     */
    @GetMapping
    @RequirePermission("notice:view")
    public ApiResponse<PageResponse<NoticeItem>> list(
        @RequestParam(required = false) String range,
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) String status,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "500") int pageSize
    ) {
        return ApiResponse.success(noticeService.listNotices(range, keyword, status, page, pageSize));
    }

    /**
     * 获取公告详情
     * 根据公告ID查询公告的详细信息
     *
     * @param id 公告唯一标识
     * @return ApiResponse 包含公告详细信息
     */
    @GetMapping("/{id}")
    @RequirePermission("notice:view")
    public ApiResponse<NoticeItem> detail(@PathVariable long id) {
        return ApiResponse.success(noticeService.getNotice(id));
    }

    /**
     * 创建公告
     * 发布新的系统公告
     *
     * @param request 公告创建请求参数，包含公告标题、内容、发布范围、发布时间等必填信息
     * @return ApiResponse 包含创建成功的公告信息
     */
    @PostMapping
    @RequirePermission("notice:create")
    public ApiResponse<NoticeItem> create(@Valid @RequestBody NoticeUpsertRequest request) {
        return ApiResponse.success("公告创建成功", noticeService.createNotice(request));
    }

    /**
     * 更新公告信息
     * 修改指定公告的内容或状态
     *
     * @param id 公告唯一标识
     * @param request 公告更新请求参数，包含需要修改的字段
     * @return ApiResponse 包含更新后的公告信息
     */
    @PutMapping("/{id}")
    @RequirePermission("notice:update")
    public ApiResponse<NoticeItem> update(@PathVariable long id, @Valid @RequestBody NoticeUpsertRequest request) {
        return ApiResponse.success("公告更新成功", noticeService.updateNotice(id, request));
    }

    /**
     * 删除公告
     * 从系统中移除指定的公告记录
     *
     * @param id 公告唯一标识
     * @return ApiResponse 包含操作结果
     */
    @DeleteMapping("/{id}")
    @RequirePermission("notice:delete")
    public ApiResponse<Void> delete(@PathVariable long id) {
        noticeService.deleteNotice(id);
        return ApiResponse.success("公告删除成功", null);
    }
}
