package com.medicalvalley.server.service;

import com.medicalvalley.server.mapper.*;
import com.medicalvalley.server.modules.admin.*;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.modules.settlement.*;
import com.medicalvalley.server.security.*;
import com.medicalvalley.server.service.session.SessionService;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 直接调用Service也强制新密码规则；不依赖Controller的Bean Validation或代理校验。 */
class NewPasswordServiceTest {
    final ParkQueryMapper mapper=mock(ParkQueryMapper.class);
    final EnterpriseVerificationMapper accounts=mock(EnterpriseVerificationMapper.class);
    final SessionService sessions=mock(SessionService.class);
    final PasswordHasher hasher=mock(PasswordHasher.class);
    final AdminService admins=new AdminService(mapper,hasher,sessions);
    final SettlementAuthService settlement=new SettlementAuthService(mapper,hasher,sessions);
    final EnterpriseAccountPasswordService reset=new EnterpriseAccountPasswordService(accounts,mapper,hasher,sessions);
    @BeforeEach void fixture() {
        when(sessions.lockValidSession("current", "settlement", 7L)).thenReturn(true);
        UserContext.setCurrentUser(new AuthUser("合成","super",1L));
        when(sessions.getSettlementUser("current")).thenReturn(new SettlementAuthUser("account-is-long-enough","企业",7L));
        var enterprise=new EnterpriseUserItem(7L,"account-is-long-enough","old","企业",null,"测试","13800000000","active",null,null,false);
        when(mapper.getEnterpriseUserById(7)).thenReturn(enterprise);
        when(mapper.lockEnterpriseUser(7)).thenReturn(enterprise);
        when(hasher.matches("123456","old")).thenReturn(true);
        when(hasher.hash(anyString())).thenReturn("encoded");
        when(accounts.lock(7)).thenReturn(new EnterpriseVerificationMapper.State(7,"account-is-long-enough",null,false,"active",null,0));
        when(mapper.lockAdminById(7)).thenReturn(new AdminItem(7,"account-is-long-enough","测试","park","运营","13800000000",null,"enabled"));
    }
    @AfterEach void clean() { UserContext.clear(); }
    AdminUpsertRequest admin(String password) { return new AdminUpsertRequest("account-is-long-enough",password,"测试","park","运营","13800000000","enabled"); }
    @Test void everyNewPasswordWriteRejectsInvalidInputsWithoutHashOrSessionMutation() {
        for(String password:new String[]{"x".repeat(14),"🙂".repeat(129),"passwordpassword","account-is-long-enough"," A long pass phrase","A long pass phrase "}) {
            assertThrows(IllegalArgumentException.class,()->admins.createAdmin(admin(password)));
            assertThrows(IllegalArgumentException.class,()->admins.updateAdmin(7,admin(password)));
            assertThrows(IllegalArgumentException.class,()->settlement.register(new SettlementRegisterRequest("account-is-long-enough",password,"企业","人","13800000000")));
            assertThrows(IllegalArgumentException.class,()->settlement.changePassword("current",new SettlementPasswordUpdateRequest("123456",password)));
            assertThrows(IllegalArgumentException.class,()->reset.updateEnterpriseAccountPassword(7,password));
        }
        verify(hasher,never()).hash(anyString());
        verify(mapper,never()).updateAdminPassword(anyLong(),anyString());
        verify(mapper,never()).updateEnterpriseUserPassword(anyLong(),anyString());
        verify(sessions,never()).removeOtherAdminSessions(anyLong(),any());
        verify(sessions,never()).removeOtherSettlementSessions(anyLong(),any());
    }
    @Test void everyEntryAcceptsFifteenAnd128CodepointsAndPreservesCurrentSessionRules() {
        for(String password:new String[]{"🙂".repeat(15),"🙂".repeat(128)}) {
            admins.createAdmin(admin(password));admins.updateAdmin(7,admin(password));
            settlement.register(new SettlementRegisterRequest("another-account",password,"企业","人","13800000000"));
            settlement.changePassword("current",new SettlementPasswordUpdateRequest("123456",password));
            reset.updateEnterpriseAccountPassword(7,password);
            verify(hasher,times(5)).hash(password);
        }
        verify(sessions,times(2)).removeOtherAdminSessions(7,null);
        verify(sessions,times(2)).removeOtherSettlementSessions(7,"current");
        verify(sessions,times(2)).removeOtherSettlementSessions(7,null);
    }
}
