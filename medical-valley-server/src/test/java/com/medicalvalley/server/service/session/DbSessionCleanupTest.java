package com.medicalvalley.server.service.session;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medicalvalley.server.mapper.SessionMapper;
import com.medicalvalley.server.modules.auth.AuthUser;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DbSessionCleanupTest {
    @Test void accountTransactionNeverTakesGlobalExpiryRangeLockButNormalReadsStillClean() throws Exception {
        var mapper=mock(SessionMapper.class);
        var json=new ObjectMapper();
        var service=new DbSessionService(mapper,json);
        when(mapper.findValidPayload("token","park")).thenReturn(json.writeValueAsString(new AuthUser("测试","park",1L)));
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            assertNotNull(service.getAdminUser("token"));
            service.saveAdminSession("new",new AuthUser("测试","park",1L));
            verify(mapper,never()).deleteExpiredSessions();
        } finally { TransactionSynchronizationManager.setActualTransactionActive(false); }
        assertNotNull(service.getAdminUser("token"));
        verify(mapper).deleteExpiredSessions();
    }

    @Test void expiredTokenRemainsInvalidEvenWhenGlobalCleanupIsDeferred() {
        var mapper=mock(SessionMapper.class);
        var service=new DbSessionService(mapper,new ObjectMapper());
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            assertNull(service.getSettlementUser("expired"));
            verify(mapper).deleteSession("expired","settlement");
            verify(mapper,never()).deleteExpiredSessions();
        } finally { TransactionSynchronizationManager.setActualTransactionActive(false); }
    }
}
