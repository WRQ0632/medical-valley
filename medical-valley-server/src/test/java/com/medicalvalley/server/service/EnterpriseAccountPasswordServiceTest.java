package com.medicalvalley.server.service;

import com.medicalvalley.server.mapper.EnterpriseVerificationMapper;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.security.PasswordHasher;
import com.medicalvalley.server.security.UserContext;
import com.medicalvalley.server.service.session.SessionService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class EnterpriseAccountPasswordServiceTest {

    @AfterEach
    void clearUser() {
        UserContext.clear();
    }

    @Test
    void administratorResetStoresPbkdf2AndRevokesAllEnterpriseSessions() {
        var accounts = mock(EnterpriseVerificationMapper.class);
        var mapper = mock(ParkQueryMapper.class);
        var sessions = mock(SessionService.class);
        var hasher = new PasswordHasher();
        when(accounts.lock(9L)).thenReturn(new EnterpriseVerificationMapper.State(9L, "company-user", 4L, true, "active", null, 2L));
        UserContext.setCurrentUser(new AuthUser("园区管理员", "park", 3L));

        new EnterpriseAccountPasswordService(accounts, mapper, hasher, sessions)
            .updateEnterpriseAccountPassword(9L, "Temp123456-Strong");

        var hash = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(mapper).updateEnterpriseUserPassword(eq(9L), hash.capture());
        assertTrue(hash.getValue().startsWith("pbkdf2$"));
        assertTrue(hasher.matches("Temp123456-Strong", hash.getValue()));
        verify(sessions).removeOtherSettlementSessions(9L, null);
    }

    @Test
    void disabledAccountsAndEdgeWhitespaceAreRejectedWithoutRevokingSessions() {
        var accounts = mock(EnterpriseVerificationMapper.class);
        var mapper = mock(ParkQueryMapper.class);
        var sessions = mock(SessionService.class);
        when(accounts.lock(9L)).thenReturn(new EnterpriseVerificationMapper.State(9L, "company-user", null, false, "disabled", null, 0L));
        UserContext.setCurrentUser(new AuthUser("园区管理员", "park", 3L));
        var service = new EnterpriseAccountPasswordService(accounts, mapper, new PasswordHasher(), sessions);

        assertThrows(IllegalArgumentException.class, () -> service.updateEnterpriseAccountPassword(9L, "Temp123456-Strong"));
        assertThrows(IllegalArgumentException.class, () -> service.updateEnterpriseAccountPassword(9L, " Temp123456-Strong"));

        verify(mapper, never()).updateEnterpriseUserPassword(anyLong(), anyString());
        verifyNoInteractions(sessions);
    }

    @Test
    void propertyRoleCannotResetEnterprisePasswords() {
        var accounts = mock(EnterpriseVerificationMapper.class);
        var mapper = mock(ParkQueryMapper.class);
        var sessions = mock(SessionService.class);
        UserContext.setCurrentUser(new AuthUser("物业人员", "property", 3L));

        assertThrows(SecurityException.class,
            () -> new EnterpriseAccountPasswordService(accounts, mapper, new PasswordHasher(), sessions)
                .updateEnterpriseAccountPassword(9L, "Temp123456-Strong"));

        verifyNoInteractions(accounts, mapper, sessions);
    }
}
