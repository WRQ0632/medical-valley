package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.modules.notice.NoticeInboxItem;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.security.RequirePermission;
import com.medicalvalley.server.security.UserContext;
import com.medicalvalley.server.service.NotificationService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 顶栏公告通知收件箱。 */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    /** 查询当前管理员的近期公告收件箱，并附带已读状态。 */
    @GetMapping("/inbox")
    @RequirePermission("notice:view")
    public ApiResponse<List<NoticeInboxItem>> inbox() {
        return ApiResponse.success(service.listInbox());
    }

    /** 将当前管理员的全部已发布公告标记为已读。 */
    @PostMapping("/read-all")
    @RequirePermission("notice:view")
    public ApiResponse<Void> markAllRead() {
        Object user = UserContext.getCurrentUser();
        if (!(user instanceof AuthUser authUser) || authUser.userId() == null) {
            throw new SecurityException("缺少有效的管理端用户身份");
        }
        service.markAllRead(authUser.userId());
        return ApiResponse.success("已全部标记为已读", null);
    }
}
