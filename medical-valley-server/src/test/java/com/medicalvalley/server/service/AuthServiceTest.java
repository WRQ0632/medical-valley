package com.medicalvalley.server.service;

import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.admin.AdminItem;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.security.PasswordHasher;
import com.medicalvalley.server.service.session.SessionService;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthServiceTest {
    @Test void existingTokenUsesCurrentRoleAndDisabledAccountsAreRejected() {
        var mapper = mock(ParkQueryMapper.class);
        var sessions = mock(SessionService.class);
        when(sessions.getAdminUser("token")).thenReturn(new AuthUser("管理员", "super", 1L));
        when(mapper.getAdmin(1)).thenReturn(new AdminItem(1, "a", "管理员", "property", "物业", "", "", "enabled"));
        var service = new AuthService(mapper, new PasswordHasher(), sessions);
        assertEquals("property", service.requireCurrentUser("token").role());
        when(mapper.getAdmin(1)).thenReturn(new AdminItem(1, "a", "管理员", "super", "物业", "", "", "disabled"));
        assertThrows(IllegalArgumentException.class, () -> service.requireCurrentUser("token"));
        verify(sessions).removeAdminSession("token");
    }
    @Test void legacySessionsWithoutIdentityMustLoginAgain() {
        var sessions = mock(SessionService.class);
        when(sessions.getAdminUser("old")).thenReturn(new AuthUser("管理员", "super"));
        assertThrows(IllegalArgumentException.class, () -> new AuthService(mock(ParkQueryMapper.class), new PasswordHasher(), sessions).requireCurrentUser("old"));
    }
}
