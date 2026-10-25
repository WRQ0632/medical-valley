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
        when(sessions.lockValidSession(anyString(), eq("settlement"), anyLong())).thenReturn(true);
        var hasher = new PasswordHasher();
        when(sessions.getSettlementUser("token-1")).thenReturn(new SettlementAuthUser("acc01", "测试企业", 9L));
        when(mapper.getEnterpriseUserById(9L)).thenReturn(new EnterpriseUserItem(
            9L, "acc01", hasher.hash("Old123456"), "测试企业", null, "联系人", "13800000000", "active", null, null, false));
        when(mapper.lockEnterpriseUser(9L)).thenReturn(new EnterpriseUserItem(
            9L, "acc01", hasher.hash("Old123456"), "测试企业", null, "联系人", "13800000000", "active", null, null, false));
        var service = new SettlementService(
            mapper, hasher, mock(ApplyService.class), mock(RepairService.class), mock(FeedbackService.class), sessions);
        service.changePassword("token-1", new SettlementPasswordUpdateRequest("Old123456", "New123456-Strong"));
        verify(mapper).updateEnterpriseUserPassword(eq(9L), argThat(hash -> hasher.matches("New123456-Strong", hash)));
        verify(sessions).removeOtherSettlementSessions(9L, "token-1");
    }

    @Test void settlementPasswordChangeWithWrongOldPasswordKeepsSessions() {
        var mapper = mock(ParkQueryMapper.class);
        var sessions = mock(SessionService.class);
        when(sessions.lockValidSession(anyString(), eq("settlement"), anyLong())).thenReturn(true);
        var hasher = new PasswordHasher();
        when(sessions.getSettlementUser("token-1")).thenReturn(new SettlementAuthUser("acc01", "测试企业", 9L));
        when(mapper.getEnterpriseUserById(9L)).thenReturn(new EnterpriseUserItem(
            9L, "acc01", hasher.hash("Old123456"), "测试企业", null, "联系人", "13800000000", "active", null, null, false));
        when(mapper.lockEnterpriseUser(9L)).thenReturn(new EnterpriseUserItem(
            9L, "acc01", hasher.hash("Old123456"), "测试企业", null, "联系人", "13800000000", "active", null, null, false));
        var service = new SettlementService(
            mapper, hasher, mock(ApplyService.class), mock(RepairService.class), mock(FeedbackService.class), sessions);
        assertThrows(IllegalArgumentException.class,
            () -> service.changePassword("token-1", new SettlementPasswordUpdateRequest("Wrong000", "New123456-Strong")));
        verify(sessions, never()).removeOtherSettlementSessions(anyLong(), any());
    }

    @Test void settlementPasswordChangeRejectsEdgeWhitespaceNewPassword() {
        var mapper = mock(ParkQueryMapper.class);
        var sessions = mock(SessionService.class);
        when(sessions.lockValidSession(anyString(), eq("settlement"), anyLong())).thenReturn(true);
        var hasher = new PasswordHasher();
        when(sessions.getSettlementUser("token-1")).thenReturn(new SettlementAuthUser("acc01", "测试企业", 9L));
        when(mapper.getEnterpriseUserById(9L)).thenReturn(new EnterpriseUserItem(
            9L, "acc01", hasher.hash("Old123456"), "测试企业", null, "联系人", "13800000000", "active", null, null, false));
        when(mapper.lockEnterpriseUser(9L)).thenReturn(new EnterpriseUserItem(
            9L, "acc01", hasher.hash("Old123456"), "测试企业", null, "联系人", "13800000000", "active", null, null, false));
        var service = new SettlementService(
            mapper, hasher, mock(ApplyService.class), mock(RepairService.class), mock(FeedbackService.class), sessions);
        assertThrows(IllegalArgumentException.class,
            () -> service.changePassword("token-1", new SettlementPasswordUpdateRequest("Old123456", " New12345-Strong ")));
        verify(mapper, never()).updateEnterpriseUserPassword(anyLong(), anyString());
        verify(sessions, never()).removeOtherSettlementSessions(anyLong(), any());
    }

    @Test void settlementPasswordChangeMatchesOldPasswordVerbatim() {
        // 旧密码不 trim：存储为 "Old12345"（无空格）时，带首尾空格的原密码必须失败
        var mapper = mock(ParkQueryMapper.class);
        var sessions = mock(SessionService.class);
        when(sessions.lockValidSession(anyString(), eq("settlement"), anyLong())).thenReturn(true);
        var hasher = new PasswordHasher();
        when(sessions.getSettlementUser("token-1")).thenReturn(new SettlementAuthUser("acc01", "测试企业", 9L));
        when(mapper.getEnterpriseUserById(9L)).thenReturn(new EnterpriseUserItem(
            9L, "acc01", hasher.hash("Old123456"), "测试企业", null, "联系人", "13800000000", "active", null, null, false));
        when(mapper.lockEnterpriseUser(9L)).thenReturn(new EnterpriseUserItem(
            9L, "acc01", hasher.hash("Old123456"), "测试企业", null, "联系人", "13800000000", "active", null, null, false));
        var service = new SettlementService(
            mapper, hasher, mock(ApplyService.class), mock(RepairService.class), mock(FeedbackService.class), sessions);
        assertThrows(IllegalArgumentException.class,
            () -> service.changePassword("token-1", new SettlementPasswordUpdateRequest(" Old123456 ", "New123456-Strong")));
        verify(mapper, never()).updateEnterpriseUserPassword(anyLong(), anyString());
    }

    @Test void settlementRegisterRejectsEdgeWhitespacePassword() {
        var mapper = mock(ParkQueryMapper.class);
        var service = new SettlementService(
            mapper, new PasswordHasher(), mock(ApplyService.class), mock(RepairService.class), mock(FeedbackService.class), mock(SessionService.class));
        assertThrows(IllegalArgumentException.class, () -> service.register(
            new com.medicalvalley.server.modules.settlement.SettlementRegisterRequest(
                "acc01", " New12345-Strong ", "测试企业", "联系人", "13800000000")));
        verify(mapper, never()).insertEnterpriseUser(anyLong(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test void adminLoginDoesNotTrimPassword() {
        // 存储哈希对应 "Abc12345" 时，带首尾空格的密码必须登录失败（不再静默 trim）
        var mapper = mock(ParkQueryMapper.class);
        var sessions = mock(SessionService.class);
        when(sessions.lockValidSession(anyString(), eq("settlement"), anyLong())).thenReturn(true);
        var hasher = new PasswordHasher();
        when(mapper.lockAdminAuthByAccount("admin1")).thenReturn(new com.medicalvalley.server.modules.auth.AdminAuthRecord(
            1L, "admin1", hasher.hash("Abc12345"), "管理员", "super", "部门", "enabled"));
        var service = new AuthService(mapper, hasher, sessions);
        assertThrows(IllegalArgumentException.class,
            () -> service.login(new com.medicalvalley.server.modules.auth.LoginRequest("admin1", " Abc12345 ")));
        assertDoesNotThrow(() -> service.login(new com.medicalvalley.server.modules.auth.LoginRequest("admin1", "Abc12345")));
    }

    @Test void adminPasswordUpdateRevokesAllSessionsOfThatAdmin() {
        var mapper = mock(ParkQueryMapper.class);
        var sessions = mock(SessionService.class);
        when(sessions.lockValidSession(anyString(), eq("settlement"), anyLong())).thenReturn(true);
        when(mapper.lockAdminById(7L)).thenReturn(new AdminItem(7L, "admin7", "管理员", "park", "部门", "13800000000", null, "enabled"));
        when(mapper.getAdmin(7L)).thenReturn(new AdminItem(7L, "admin7", "管理员", "park", "部门", "13800000000", null, "enabled"));
        var service = new AdminService(mapper, new PasswordHasher(), sessions);
        service.updateAdmin(7L, new AdminUpsertRequest("admin7", "New123456-Strong", "管理员", "park", "部门", "13800000000", "enabled"));
        verify(mapper).updateAdminPassword(eq(7L), anyString());
        verify(sessions).removeOtherAdminSessions(7L, null);
    }

    @Test void adminUpdateWithoutPasswordKeepsSessions() {
        var mapper = mock(ParkQueryMapper.class);
        var sessions = mock(SessionService.class);
        when(sessions.lockValidSession(anyString(), eq("settlement"), anyLong())).thenReturn(true);
        when(mapper.lockAdminById(7L)).thenReturn(new AdminItem(7L, "admin7", "管理员", "park", "部门", "13800000000", null, "enabled"));
        when(mapper.getAdmin(7L)).thenReturn(new AdminItem(7L, "admin7", "管理员", "park", "部门", "13800000000", null, "enabled"));
        var service = new AdminService(mapper, new PasswordHasher(), sessions);
        service.updateAdmin(7L, new AdminUpsertRequest("admin7", " ", "管理员", "park", "部门", "13800000000", "enabled"));
        verify(mapper, never()).updateAdminPassword(anyLong(), anyString());
        verify(sessions, never()).removeOtherAdminSessions(anyLong(), any());
    }

    @Test void adminPasswordRejectsEdgeWhitespace() {
        var mapper = mock(ParkQueryMapper.class);
        var sessions = mock(SessionService.class);
        when(sessions.lockValidSession(anyString(), eq("settlement"), anyLong())).thenReturn(true);
        when(mapper.lockAdminById(7L)).thenReturn(new AdminItem(7L, "admin7", "管理员", "park", "部门", "13800000000", null, "enabled"));
        var service = new AdminService(mapper, new PasswordHasher(), sessions);
        assertThrows(IllegalArgumentException.class,
            () -> service.updateAdmin(7L, new AdminUpsertRequest("admin7", "New12345-Strong ", "管理员", "park", "部门", "13800000000", "enabled")));
        verify(mapper, never()).updateAdminPassword(anyLong(), anyString());
        verify(sessions, never()).removeOtherAdminSessions(anyLong(), any());
    }
}
