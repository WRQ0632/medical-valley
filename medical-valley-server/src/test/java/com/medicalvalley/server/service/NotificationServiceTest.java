package com.medicalvalley.server.service;

import com.medicalvalley.server.mapper.NoticeReadMapper;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.modules.notice.NoticeInboxItem;
import com.medicalvalley.server.security.UserContext;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class NotificationServiceTest {

    @AfterEach
    void clearUser() {
        UserContext.clear();
    }

    @Test
    void inboxUsesCurrentUserAndFallsBackWhenThereAreNoRecentNotices() {
        var mapper = mock(NoticeReadMapper.class);
        var oldNotice = new NoticeInboxItem(12L, "系统维护", "system", "内容", "2026-09-01 09:00:00", true);
        when(mapper.listInbox(31L, true, 5)).thenReturn(List.of());
        when(mapper.listInbox(31L, false, 5)).thenReturn(List.of(oldNotice));
        UserContext.setCurrentUser(new AuthUser("园区管理员", "park", 31L));

        var result = new NotificationService(mapper).listInbox();

        assertEquals(List.of(oldNotice), result);
        verify(mapper).listInbox(31L, true, 5);
        verify(mapper).listInbox(31L, false, 5);
    }

    @Test
    void markingAllReadUsesOnlyTheAuthenticatedUser() {
        var mapper = mock(NoticeReadMapper.class);
        UserContext.setCurrentUser(new AuthUser("园区管理员", "park", 31L));

        new NotificationService(mapper).markAllRead(31L);

        verify(mapper).markAllPublishedRead(31L);
    }

    @Test
    void inboxRejectsMissingUserIdentity() {
        var mapper = mock(NoticeReadMapper.class);
        UserContext.setCurrentUser(new AuthUser("旧测试用户", "park", null));

        assertThrows(SecurityException.class, () -> new NotificationService(mapper).listInbox());
        verifyNoInteractions(mapper);
    }

    @Test
    void markAllReadRejectsAnotherUsersId() {
        var mapper = mock(NoticeReadMapper.class);
        UserContext.setCurrentUser(new AuthUser("园区管理员", "park", 31L));

        assertThrows(SecurityException.class, () -> new NotificationService(mapper).markAllRead(32L));
        verifyNoInteractions(mapper);
    }
}
