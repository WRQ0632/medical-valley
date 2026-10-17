package com.medicalvalley.server.service;

import com.medicalvalley.server.mapper.NoticeReadMapper;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.modules.notice.NoticeInboxItem;
import com.medicalvalley.server.security.UserContext;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 当前园区登录用户的公告收件箱。 */
@Service
public class NotificationService {

    private static final int INBOX_LIMIT = 5;
    private final NoticeReadMapper mapper;

    public NotificationService(NoticeReadMapper mapper) {
        this.mapper = mapper;
    }

    /** 查询当前管理员的近期公告；不足固定数量时补充较早的已发布公告。 */
    public List<NoticeInboxItem> listInbox() {
        AuthUser user = currentUser();
        List<NoticeInboxItem> recent = mapper.listInbox(user.userId(), true, INBOX_LIMIT);
        return recent.isEmpty() ? mapper.listInbox(user.userId(), false, INBOX_LIMIT) : recent;
    }

    /** 将当前管理员的全部已发布公告标记为已读。
     * @param userId 当前管理员用户 ID，必须与认证身份一致
     */
    @Transactional
    public void markAllRead(long userId) {
        AuthUser user = currentUser();
        if (user.userId() != userId) {
            throw new SecurityException("不能修改其他用户的通知状态");
        }
        mapper.markAllPublishedRead(userId);
    }

    private AuthUser currentUser() {
        Object value = UserContext.getCurrentUser();
        if (!(value instanceof AuthUser user) || user.userId() == null
            || !user.permissions().contains("notice:view")) {
            throw new SecurityException("没有公告查看权限");
        }
        return user;
    }
}
