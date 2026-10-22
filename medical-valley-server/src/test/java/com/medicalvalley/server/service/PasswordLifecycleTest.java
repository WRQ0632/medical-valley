package com.medicalvalley.server.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.auth.*;
import com.medicalvalley.server.modules.settlement.*;
import com.medicalvalley.server.security.*;
import com.medicalvalley.server.service.session.SessionService;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 旧payload不能绕过持久标记；撤销的Token不能在等到账号锁后清标记。 */
class PasswordLifecycleTest {
    final ParkQueryMapper mapper=mock(ParkQueryMapper.class);
    final SessionService sessions=mock(SessionService.class);
    final PasswordHasher hasher=new PasswordHasher();
    final AuthService park=new AuthService(mapper,hasher,sessions);
    final SettlementAuthService enterprise=new SettlementAuthService(mapper,hasher,sessions);
    final String old=" legacy ", next="My synthetic new passphrase";
    @BeforeEach void fixture() {
        when(sessions.getAdminUser("p")).thenReturn(new AuthUser("用户","property",7L));
        when(mapper.getAdmin(7)).thenReturn(new com.medicalvalley.server.modules.admin.AdminItem(7,"property7","用户","property","部门","",null,"enabled"));
        when(mapper.lockAdminAuthById(7)).thenReturn(new AdminAuthRecord(7,"property7",hasher.hash(old),"用户","property","部门","enabled"));
        when(sessions.lockValidSession("p","park",7)).thenReturn(true);
        when(sessions.getSettlementUser("s")).thenReturn(new SettlementAuthUser("enterprise7","企业",7L));
        var item=new EnterpriseUserItem(7L,"enterprise7",hasher.hash(old),"企业",null,"人","","active",null,null,false);
        when(mapper.getEnterpriseUserById(7)).thenReturn(item);when(mapper.lockEnterpriseUser(7)).thenReturn(item);
        when(sessions.lockValidSession("s","settlement",7)).thenReturn(true);
    }
    @Test void persistedFlagOverridesOldPayloadAndRestrictsAllRoles() throws Exception {
        var legacy=new ObjectMapper().readValue("{\"name\":\"旧用户\",\"role\":\"super\",\"userId\":7}",AuthUser.class);
        when(sessions.getAdminUser("p")).thenReturn(legacy);
        when(mapper.isAdminPasswordChangeRequired(7)).thenReturn(true);
        when(mapper.isEnterprisePasswordChangeRequired(7)).thenReturn(true);
        assertTrue(park.requireCurrentUser("p").passwordChangeRequired());
        assertTrue(enterprise.getCurrentUser("s").passwordChangeRequired());
        assertTrue(new AuthUser("用户","super",7L,true).permissions().isEmpty());
        assertTrue(enterprise.getCurrentUser("s").permissions().isEmpty());
    }
    @Test void propertyCanChangeOwnPasswordAndAllParkTokensAreRevokedInLockOrder() {
        park.changePassword("p",new SettlementPasswordUpdateRequest(old,next));
        var order=inOrder(mapper,sessions);
        order.verify(mapper).lockAdminMutations();order.verify(mapper).lockAdminAuthById(7);
        order.verify(sessions).lockValidSession("p","park",7);
        order.verify(mapper).updateAdminPassword(eq(7L),argThat(hash->hasher.matches(next,hash)));
        order.verify(mapper).setAdminPasswordChangeRequired(7,false);
        order.verify(sessions).removeOtherAdminSessions(7,null);
    }
    @Test void enterpriseKeepsOnlyCurrentTokenWithoutReissuingOrExtendingIt() {
        enterprise.changePassword("s",new SettlementPasswordUpdateRequest(old,next));
        verify(mapper).setEnterprisePasswordChangeRequired(7,false);
        verify(sessions).removeOtherSettlementSessions(7,"s");
        verify(sessions,never()).saveSettlementSession(any(),any());
    }
    @Test void revokedSessionAndDisabledAccountCannotChangePasswordOrClearFlag() {
        when(sessions.lockValidSession(anyString(),anyString(),eq(7L))).thenReturn(false);
        assertThrows(IllegalArgumentException.class,()->park.changePassword("p",new SettlementPasswordUpdateRequest(old,next)));
        assertThrows(IllegalArgumentException.class,()->enterprise.changePassword("s",new SettlementPasswordUpdateRequest(old,next)));
        verify(mapper,never()).updateAdminPassword(anyLong(),any());verify(mapper,never()).updateEnterpriseUserPassword(anyLong(),any());
        verify(mapper,never()).setAdminPasswordChangeRequired(anyLong(),anyBoolean());
        verify(mapper,never()).setEnterprisePasswordChangeRequired(anyLong(),anyBoolean());
    }
    @Test void disabledLockedAccountCannotChangeEvenWithPreviouslyValidSession() {
        when(mapper.lockAdminAuthById(7)).thenReturn(new AdminAuthRecord(7,"property7",hasher.hash(old),"用户","property","部门","disabled"));
        when(mapper.lockEnterpriseUser(7)).thenReturn(new EnterpriseUserItem(7L,"enterprise7",hasher.hash(old),"企业",null,"人","","disabled",null,null,false));
        assertThrows(IllegalArgumentException.class,()->park.changePassword("p",new SettlementPasswordUpdateRequest(old,next)));
        assertThrows(IllegalArgumentException.class,()->enterprise.changePassword("s",new SettlementPasswordUpdateRequest(old,next)));
        verify(mapper,never()).updateAdminPassword(anyLong(),any());verify(mapper,never()).updateEnterpriseUserPassword(anyLong(),any());
    }
    @Test void samePasswordCannotClearRequiredFlagAndWrongOldIsCredentialFailure() {
        String strong="Historical strong passphrase";
        when(mapper.lockAdminAuthById(7)).thenReturn(new AdminAuthRecord(7,"property7",hasher.hash(strong),"用户","property","部门","enabled"));
        var same=assertThrows(IllegalArgumentException.class,()->park.changePassword("p",new SettlementPasswordUpdateRequest(strong,strong)));
        assertFalse(same instanceof CredentialRejectedException);
        assertThrows(CredentialRejectedException.class,()->park.changePassword("p",new SettlementPasswordUpdateRequest("wrong",next)));
        verify(mapper,never()).setAdminPasswordChangeRequired(anyLong(),anyBoolean());
    }
    @Test void legacyLoginUpgradePreservesRequiredFlag() {
        when(mapper.lockAdminAuthByAccount("property7")).thenReturn(new AdminAuthRecord(7,"property7","123456","用户","property","部门","enabled"));
        when(mapper.isAdminPasswordChangeRequired(7)).thenReturn(true);
        assertTrue(park.login(new LoginRequest("property7","123456")).user().passwordChangeRequired());
        verify(mapper).updateAdminPassword(eq(7L),anyString());
        verify(mapper,never()).setAdminPasswordChangeRequired(anyLong(),anyBoolean());
    }
}
