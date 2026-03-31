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

@RestController
@RequestMapping("/api/notices")
public class NoticeController {

    private final NoticeService noticeService;

    public NoticeController(NoticeService noticeService) {
        this.noticeService = noticeService;
    }

    @GetMapping
    @RequirePermission("notice:view")
    public ApiResponse<PageResponse<NoticeItem>> list(@RequestParam(required = false) String range) {
        return ApiResponse.success(noticeService.listNotices(range));
    }

    @GetMapping("/{id}")
    @RequirePermission("notice:view")
    public ApiResponse<NoticeItem> detail(@PathVariable long id) {
        return ApiResponse.success(noticeService.getNotice(id));
    }

    @PostMapping
    @RequirePermission("notice:create")
    public ApiResponse<NoticeItem> create(@Valid @RequestBody NoticeUpsertRequest request) {
        return ApiResponse.success("公告创建成功", noticeService.createNotice(request));
    }

    @PutMapping("/{id}")
    @RequirePermission("notice:update")
    public ApiResponse<NoticeItem> update(@PathVariable long id, @Valid @RequestBody NoticeUpsertRequest request) {
        return ApiResponse.success("公告更新成功", noticeService.updateNotice(id, request));
    }

    @DeleteMapping("/{id}")
    @RequirePermission("notice:delete")
    public ApiResponse<Void> delete(@PathVariable long id) {
        noticeService.deleteNotice(id);
        return ApiResponse.success("公告删除成功", null);
    }
}
