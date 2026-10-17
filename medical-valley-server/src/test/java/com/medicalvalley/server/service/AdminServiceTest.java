package com.medicalvalley.server.service;

import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.admin.AdminItem;
import com.medicalvalley.server.modules.admin.AdminUpsertRequest;
import com.medicalvalley.server.security.PasswordHasher;
import com.medicalvalley.server.service.session.SessionService;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 最后一个可用超级管理员的删除/禁用/降级保护。 */
class AdminServiceTest {

    private static AdminItem superAdmin(long id) {
        return new AdminItem(id, "root", "超管", "super", "运营", "13800000000", null, "enabled");
    }

    @Test void deletingLastEnabledSuperAdminIsRejected() {
        var mapper = mock(ParkQueryMapper.class);
        when(mapper.getAdmin(1L)).thenReturn(superAdmin(1L));
        when(mapper.lockAdminById(1L)).thenReturn(superAdmin(1L));
        when(mapper.countEnabledSuperAdmins()).thenReturn(1);
        var service = new AdminService(mapper, new PasswordHasher(), mock(SessionService.class));
        var error = assertThrows(IllegalArgumentException.class, () -> service.deleteAdmin(1L));
        assertTrue(error.getMessage().contains("超级管理员"));
        verify(mapper, never()).deleteAdmin(anyLong());
    }

    @Test void deletingSuperAdminIsAllowedWhenAnotherEnabledSuperExists() {
        var mapper = mock(ParkQueryMapper.class);
        when(mapper.getAdmin(1L)).thenReturn(superAdmin(1L));
        when(mapper.lockAdminById(1L)).thenReturn(superAdmin(1L));
        when(mapper.countEnabledSuperAdmins()).thenReturn(2);
        var service = new AdminService(mapper, new PasswordHasher(), mock(SessionService.class));
        service.deleteAdmin(1L);
        verify(mapper).deleteAdmin(1L);
    }

    @Test void deletingNonSuperAdminIsAlwaysAllowed() {
        var mapper = mock(ParkQueryMapper.class);
        when(mapper.lockAdminById(2L)).thenReturn(new AdminItem(2L, "park1", "运营", "park", "运营", "13800000000", null, "enabled"));
        var service = new AdminService(mapper, new PasswordHasher(), mock(SessionService.class));
        service.deleteAdmin(2L);
        verify(mapper).deleteAdmin(2L);
        verify(mapper, never()).countEnabledSuperAdmins();
    }

    @Test void demotingLastEnabledSuperAdminIsRejected() {
        var mapper = mock(ParkQueryMapper.class);
        when(mapper.getAdmin(1L)).thenReturn(superAdmin(1L));
        when(mapper.countEnabledSuperAdmins()).thenReturn(1);
        when(mapper.lockAdminById(1L)).thenReturn(superAdmin(1L));
        var service = new AdminService(mapper, new PasswordHasher(), mock(SessionService.class));
        var request = new AdminUpsertRequest("root", " ", "超管", "park", "运营", "13800000000", "enabled");
        var error = assertThrows(IllegalArgumentException.class, () -> service.updateAdmin(1L, request));
        assertTrue(error.getMessage().contains("超级管理员"));
        verify(mapper, never()).updateAdmin(anyLong(), any(), any(), any(), any(), any(), any());
    }

    @Test void disablingLastEnabledSuperAdminIsRejected() {
        var mapper = mock(ParkQueryMapper.class);
        when(mapper.getAdmin(1L)).thenReturn(superAdmin(1L));
        when(mapper.countEnabledSuperAdmins()).thenReturn(1);
        when(mapper.lockAdminById(1L)).thenReturn(superAdmin(1L));
        var service = new AdminService(mapper, new PasswordHasher(), mock(SessionService.class));
        var request = new AdminUpsertRequest("root", " ", "超管", "super", "运营", "13800000000", "disabled");
        var error = assertThrows(IllegalArgumentException.class, () -> service.updateAdmin(1L, request));
        assertTrue(error.getMessage().contains("超级管理员"));
        verify(mapper, never()).updateAdmin(anyLong(), any(), any(), any(), any(), any(), any());
    }

    @Test void demotingSuperAdminIsAllowedWhenAnotherEnabledSuperExists() {
        var mapper = mock(ParkQueryMapper.class);
        when(mapper.getAdmin(1L))
            .thenReturn(superAdmin(1L))
            .thenReturn(new AdminItem(1L, "root", "超管", "park", "运营", "13800000000", null, "enabled"));
        when(mapper.countEnabledSuperAdmins()).thenReturn(2);
        when(mapper.lockAdminById(1L)).thenReturn(superAdmin(1L));
        var service = new AdminService(mapper, new PasswordHasher(), mock(SessionService.class));
        var request = new AdminUpsertRequest("root", " ", "超管", "park", "运营", "13800000000", "enabled");
        service.updateAdmin(1L, request);
        verify(mapper).updateAdmin(eq(1L), eq("root"), eq("超管"), eq("park"), eq("运营"), eq("13800000000"), eq("enabled"));
    }

    @Test void updatingSuperAdminWithoutRoleOrStatusChangeSkipsGuard() {
        var mapper = mock(ParkQueryMapper.class);
        when(mapper.getAdmin(1L)).thenReturn(superAdmin(1L));
        when(mapper.lockAdminById(1L)).thenReturn(superAdmin(1L));
        var service = new AdminService(mapper, new PasswordHasher(), mock(SessionService.class));
        var request = new AdminUpsertRequest("root", " ", "超管新名", "super", "运营", "13800000000", "enabled");
        service.updateAdmin(1L, request);
        verify(mapper, never()).countEnabledSuperAdmins();
        verify(mapper).updateAdmin(eq(1L), eq("root"), eq("超管新名"), eq("super"), eq("运营"), eq("13800000000"), eq("enabled"));
    }
}
