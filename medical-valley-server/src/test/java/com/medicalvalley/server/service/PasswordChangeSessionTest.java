package com.medicalvalley.server.service;

import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.admin.AdminItem;
import com.medicalvalley.server.modules.admin.AdminUpsertRequest;
import com.medicalvalley.server.modules.settlement.EnterpriseUserItem;
import com.medicalvalley.server.modules.settlement.SettlementAuthUser;
import com.medicalvalley.server.modules.settlement.SettlementPasswordUpdateRequest;
import com.medicalvalley.server.security.PasswordHasher;
import com.medicalvalley.server.service.session.SessionService;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 改密后会话清理的纯单元测试（Mockito，不依赖数据库）。 */
class PasswordChangeSessionTest {

    @Test void settlementPasswordChangeKeepsCurrentTokenAndRevokesOtherSessions() {
        var mapper = mock(ParkQueryMapper.class);
        var sessions = mock(SessionService.class);
        var hasher = new PasswordHasher();
        when(sessions.getSettlementUser("token-1")).thenReturn(new SettlementAuthUser("acc01", "测试企业", 9L));
        when(mapper.getEnterpriseUserById(9L)).thenReturn(new EnterpriseUserItem(
            9L, "acc01", hasher.hash("Old123456"), "测试企业", null, "联系人", "13800000000", "active", null, null, false));
        var service = new SettlementService(
            mapper, hasher, mock(ApplyService.class), mock(RepairService.class), mock(FeedbackService.class), sessions);
        service.changePassword("token-1", new SettlementPasswordUpdateRequest("Old123456", "New123456"));
        verify(mapper).updateEnterpriseUserPassword(eq(9L), argThat(hash -> hasher.matches("New123456", hash)));
        verify(sessions).removeOtherSettlementSessions(9L, "token-1");
    }

    @Test void settlementPasswordChangeWithWrongOldPasswordKeepsSessions() {
        var mapper = mock(ParkQueryMapper.class);
        var sessions = mock(SessionService.class);
        var hasher = new PasswordHasher();
        when(sessions.getSettlementUser("token-1")).thenReturn(new SettlementAuthUser("acc01", "测试企业", 9L));
        when(mapper.getEnterpriseUserById(9L)).thenReturn(new EnterpriseUserItem(
            9L, "acc01", hasher.hash("Old123456"), "测试企业", null, "联系人", "13800000000", "active", null, null, false));
        var service = new SettlementService(
            mapper, hasher, mock(ApplyService.class), mock(RepairService.class), mock(FeedbackService.class), sessions);
        assertThrows(IllegalArgumentException.class,
            () -> service.changePassword("token-1", new SettlementPasswordUpdateRequest("Wrong000", "New123456")));
        verify(sessions, never()).removeOtherSettlementSessions(anyLong(), any());
    }

    @Test void adminPasswordUpdateRevokesAllSessionsOfThatAdmin() {
        var mapper = mock(ParkQueryMapper.class);
        var sessions = mock(SessionService.class);
        when(mapper.getAdmin(7L)).thenReturn(new AdminItem(7L, "admin7", "管理员", "park", "部门", "13800000000", null, "enabled"));
        var service = new AdminService(mapper, new PasswordHasher(), sessions);
        service.updateAdmin(7L, new AdminUpsertRequest("admin7", "New123456", "管理员", "park", "部门", "13800000000", "enabled"));
        verify(mapper).updateAdminPassword(eq(7L), anyString());
        verify(sessions).removeOtherAdminSessions(7L, null);
    }

    @Test void adminUpdateWithoutPasswordKeepsSessions() {
        var mapper = mock(ParkQueryMapper.class);
        var sessions = mock(SessionService.class);
        when(mapper.getAdmin(7L)).thenReturn(new AdminItem(7L, "admin7", "管理员", "park", "部门", "13800000000", null, "enabled"));
        var service = new AdminService(mapper, new PasswordHasher(), sessions);
        service.updateAdmin(7L, new AdminUpsertRequest("admin7", " ", "管理员", "park", "部门", "13800000000", "enabled"));
        verify(mapper, never()).updateAdminPassword(anyLong(), anyString());
        verify(sessions, never()).removeOtherAdminSessions(anyLong(), any());
    }
}
