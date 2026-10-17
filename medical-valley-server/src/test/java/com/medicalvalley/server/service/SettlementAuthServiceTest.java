package com.medicalvalley.server.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.settlement.EnterpriseUserItem;
import com.medicalvalley.server.modules.settlement.SettlementAuthUser;
import com.medicalvalley.server.security.PasswordHasher;
import com.medicalvalley.server.service.session.SessionService;
import org.junit.jupiter.api.Test;

class SettlementAuthServiceTest {

    private final ParkQueryMapper park = mock(ParkQueryMapper.class);
    private final SessionService sessions = mock(SessionService.class);
    private final SettlementAuthService service = new SettlementAuthService(park, new PasswordHasher(), sessions);

    @Test
    void disabledAccountRevokesSessionAndThrowsDedicatedException() {
        when(sessions.getSettlementUser("session"))
            .thenReturn(new SettlementAuthUser("test", "测试企业", 23L));
        when(park.getEnterpriseUserById(23L)).thenReturn(new EnterpriseUserItem(
            23L, "test", "unused", "测试企业", null, "测试", "13800000000", "disabled", null, null, false
        ));

        assertThrows(SettlementAccountDisabledException.class, () -> service.getCurrentUser("session"));
        verify(sessions).removeSettlementSession("session");
    }
}
