package com.medicalvalley.server.security;

import com.medicalvalley.server.common.GlobalExceptionHandler;
import com.medicalvalley.server.controller.AuthController;
import com.medicalvalley.server.mapper.*;
import com.medicalvalley.server.modules.admin.AdminUpsertRequest;
import com.medicalvalley.server.modules.auth.*;
import com.medicalvalley.server.modules.settlement.*;
import com.medicalvalley.server.service.*;
import com.medicalvalley.server.service.session.SessionService;
import javax.sql.DataSource;
import java.sql.Connection;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.*;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.request.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** 真实事务advisor，数据源/锁/哈希为事件探针，不装配业务应用、不连接数据库。 */
class AuthenticationAttemptAspectTest {
    @Configuration
    @Import(AuthenticationComputationTest.Config.class)
    static class Config {
        @Bean AuthenticationAttemptLimiter limiter() { return spy(new AuthenticationAttemptLimiter()); }
        @Bean AuthenticationSource source() { return new AuthenticationSource(); }
        @Bean AuthenticationAttemptAspect attempts(AuthenticationAttemptLimiter l,AuthenticationSource s,ObjectProvider<SettlementAuthService> a, ObjectProvider<AuthService> admin) {
            return new AuthenticationAttemptAspect(l,s,a,admin);
        }
    }
    AnnotationConfigApplicationContext context;
    AuthService auth; SettlementAuthService settlement;
    ParkQueryMapper mapper; PasswordHasher hasher; SessionService sessions; DataSource ds; Connection connection;
    final String fresh="Synthetic fresh passphrase";
    @BeforeEach void setup() throws Exception {
        context=new AnnotationConfigApplicationContext(Config.class);
        auth=context.getBean(AuthService.class); settlement=context.getBean(SettlementAuthService.class);
        mapper=context.getBean(ParkQueryMapper.class); hasher=context.getBean(PasswordHasher.class);
        sessions=context.getBean(SessionService.class); ds=context.getBean(DataSource.class);
        connection=ds.getConnection(); clearInvocations(ds,connection);
        peer("192.0.2.1");
        when(mapper.lockAdminAuthByAccount("alice")).thenReturn(new AdminAuthRecord(1L,"alice","old","名字","super","运营","enabled"));
    }
    void peer(String ip) { var r=new MockHttpServletRequest();r.setRemoteAddr(ip);RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(r)); }
    @AfterEach void close() { UserContext.clear();RequestContextHolder.resetRequestAttributes();context.close(); }
    @Test void credentialWindowRejectsBeforeConnectionLockHashAndHasStableHttpContract() throws Exception {
        for(int i=0;i<5;i++) assertThrows(CredentialRejectedException.class,()->auth.login(new LoginRequest("alice","wrong")));
        clearInvocations(ds,mapper,hasher,sessions);
        assertThrows(AuthenticationWindowException.class,()->auth.login(new LoginRequest("ALICE","wrong")));
        verifyNoInteractions(ds,mapper,hasher,sessions);
        var mvc=MockMvcBuilders.standaloneSetup(new AuthController(auth)).setControllerAdvice(new GlobalExceptionHandler()).build();
        // standalone MVC默认对端为127.0.0.1，在此显式使用已满的相同来源。
        mvc.perform(post("/api/auth/login").with(r->{r.setRemoteAddr("192.0.2.1");return r;})
            .contentType("application/json").content("{\"username\":\"alice\",\"password\":\"wrong\"}"))
            .andExpect(status().isTooManyRequests()).andExpect(header().string("Retry-After","300"))
            .andExpect(jsonPath("$.code").value(AuthenticationWindowException.CODE));
        verifyNoInteractions(ds,mapper,hasher,sessions);
        peer("192.0.2.2"); when(hasher.matches("123456","old")).thenReturn(true);
        when(hasher.needsUpgrade("old")).thenReturn(true);
        when(hasher.hash("123456")).thenReturn("upgraded");
        assertNotNull(auth.login(new LoginRequest("alice","123456")));
        var order=inOrder(context.getBean(AuthenticationAttemptLimiter.class),ds,connection,mapper,hasher,sessions);
        order.verify(context.getBean(AuthenticationAttemptLimiter.class)).credentials(eq("park"),eq("192.0.2.2"),anyString());
        order.verify(ds).getConnection(); order.verify(connection).setAutoCommit(false);
        order.verify(mapper).lockAdminAuthByAccount("alice"); order.verify(hasher).matches("123456","old");
        order.verify(hasher).hash("123456"); order.verify(sessions).saveAdminSession(anyString(),any());order.verify(connection).commit();
    }
    @Test void systemErrorsCommitFailuresAndBusyDoNotBecomePasswordFailures() throws Exception {
        when(hasher.matches(anyString(),anyString())).thenThrow(new AssertionError("probe"));
        for(int i=0;i<8;i++) assertThrows(AssertionError.class,()->auth.login(new LoginRequest("alice","old")));
        doReturn(true).when(hasher).matches(anyString(),anyString());
        doThrow(new java.sql.SQLException("probe")).when(connection).commit();
        for(int i=0;i<8;i++) assertThrows(org.springframework.transaction.TransactionSystemException.class,()->auth.login(new LoginRequest("alice","old")));
        doNothing().when(connection).commit(); assertNotNull(auth.login(new LoginRequest("alice","old")));
    }
    @Test void allNewPasswordEntriesRejectInvalidFormatBeforePasswordTransaction() {
        UserContext.setCurrentUser(new AuthUser("合成管理员","super",1L));
        when(sessions.getSettlementUser("token")).thenReturn(new SettlementAuthUser("enterprise","企业",7L));
        when(mapper.getEnterpriseUserById(7)).thenReturn(new EnterpriseUserItem(7L,"enterprise","hash","企业",null,"测试","13800000000","active",null,null,false));
        var admin=context.getBean(AdminService.class);
        assertThrows(IllegalArgumentException.class,()->settlement.register(new SettlementRegisterRequest("newuser","short","企业","人","13800000000")));
        assertThrows(IllegalArgumentException.class,()->settlement.changePassword("token",new SettlementPasswordUpdateRequest("old","short")));
        clearInvocations(mapper,sessions); // 上述认证查询允许发生；不属于密码写入事务。
        assertThrows(IllegalArgumentException.class,()->admin.createAdmin(admin("short")));
        assertThrows(IllegalArgumentException.class,()->admin.updateAdmin(1,admin("short")));
        assertThrows(IllegalArgumentException.class,()->context.getBean(EnterpriseAccountPasswordService.class).updateEnterpriseAccountPassword(1,"short"));
        verifyNoInteractions(ds,hasher,mapper,sessions);
    }
    @Test void passwordWriteQuotaIsSharedAcrossOperationsButNotMetadataOrUnauthorizedRequests() throws Exception {
        var admin=context.getBean(AdminService.class);
        for(int i=0;i<40;i++) assertThrows(SecurityException.class,()->admin.createAdmin(admin(fresh)));
        UserContext.setCurrentUser(new AuthUser("合成管理员","super",9L));
        // 每次已获准提交最终因账号不存在失败，仍消耗受保护写入提交配额。
        for(int i=0;i<30;i++) assertThrows(IllegalArgumentException.class,()->admin.updateAdmin(99,admin(fresh)));
        clearInvocations(ds,mapper,hasher,sessions);
        assertThrows(AuthenticationWindowException.class,()->admin.createAdmin(admin(fresh)));
        assertThrows(AuthenticationWindowException.class,()->context.getBean(EnterpriseAccountPasswordService.class).updateEnterpriseAccountPassword(9,fresh));
        verifyNoInteractions(ds,mapper,hasher,sessions);
        assertThrows(IllegalArgumentException.class,()->admin.updateAdmin(99,admin(" ")));
        verify(ds).getConnection(); verify(hasher,never()).hash(anyString());
    }
    @Test void registrationQuotaConsumesSuccessAndDuplicateResultsBeforeTransactions() {
        when(mapper.countEnterpriseUserByAccount(anyString())).thenReturn(1);
        for(int i=0;i<10;i++) assertThrows(IllegalArgumentException.class,()->settlement.register(new SettlementRegisterRequest("newuser",fresh,"企业","人","13800000000")));
        clearInvocations(ds,mapper,hasher,sessions);
        assertThrows(AuthenticationWindowException.class,()->settlement.register(new SettlementRegisterRequest("newuser",fresh,"企业","人","13800000000")));
        verifyNoInteractions(ds,mapper,hasher,sessions);
    }
    @Test void oldPasswordFailuresUseVerifiedIdentityAndRejectedWindowNeverStartsPasswordTransaction() {
        when(sessions.getSettlementUser("token")).thenReturn(new SettlementAuthUser("enterprise","企业",7L));
        var enterprise=new EnterpriseUserItem(7L,"enterprise","hash","企业",null,"测试","13800000000","active",null,null,false);
        when(mapper.getEnterpriseUserById(7)).thenReturn(enterprise);when(mapper.lockEnterpriseUser(7)).thenReturn(enterprise);
        when(sessions.lockValidSession("token", "settlement", 7L)).thenReturn(true);
        for(int i=0;i<5;i++) assertThrows(CredentialRejectedException.class,()->settlement.changePassword("token",new SettlementPasswordUpdateRequest("wrong",fresh)));
        clearInvocations(ds,mapper,hasher);
        assertThrows(AuthenticationWindowException.class,()->settlement.changePassword("token",new SettlementPasswordUpdateRequest("wrong",fresh)));
        verifyNoInteractions(ds,hasher);verify(mapper,never()).lockEnterpriseUser(anyLong());
        verify(mapper).getEnterpriseUserById(7); // 身份查询允许发生，不能宣称HTTP全程零DB。
        verify(sessions,never()).removeOtherSettlementSessions(anyLong(),any());
    }
    @Test void parkSelfChangeFailureWindowUsesVerifiedOwnIdWithoutAdminUpdatePermission() {
        when(sessions.getAdminUser("own-token")).thenReturn(new AuthUser("合成物业","property",7L));
        when(mapper.getAdmin(7)).thenReturn(new com.medicalvalley.server.modules.admin.AdminItem(7,"property7","合成物业","property","运营","",null,"enabled"));
        when(mapper.lockAdminAuthById(7)).thenReturn(new AdminAuthRecord(7,"property7","hash","合成物业","property","运营","enabled"));
        when(sessions.lockValidSession("own-token","park",7)).thenReturn(true);
        for(int i=0;i<5;i++) assertThrows(CredentialRejectedException.class,()->auth.changePassword("own-token",new SettlementPasswordUpdateRequest("wrong",fresh)));
        clearInvocations(ds,mapper,hasher,sessions);
        assertThrows(AuthenticationWindowException.class,()->auth.changePassword("own-token",new SettlementPasswordUpdateRequest("wrong",fresh)));
        verifyNoInteractions(ds,hasher);verify(mapper,never()).lockAdminMutations();
        verify(mapper).getAdmin(7);verify(sessions,never()).removeOtherAdminSessions(anyLong(),any());
    }
    @Test void computationBusyRefundsWindowReservationsUntilOtherRequestCompletes() throws Exception {
        var entered=new java.util.concurrent.CountDownLatch(1);var release=new java.util.concurrent.CountDownLatch(1);
        when(hasher.matches("hold","old")).thenAnswer(call->{entered.countDown();assertTrue(release.await(5,java.util.concurrent.TimeUnit.SECONDS));return true;});
        var pool=java.util.concurrent.Executors.newSingleThreadExecutor();
        try {
            var active=pool.submit(()->auth.login(new LoginRequest("alice","hold")));
            assertTrue(entered.await(5,java.util.concurrent.TimeUnit.SECONDS));
            for(int i=0;i<12;i++) assertThrows(AuthenticationBusyException.class,()->auth.login(new LoginRequest("alice","wrong")));
            release.countDown();assertNotNull(active.get(5,java.util.concurrent.TimeUnit.SECONDS));
            when(hasher.matches("ok","old")).thenReturn(true);
            assertNotNull(auth.login(new LoginRequest("alice","ok")));
        } finally {release.countDown();pool.shutdownNow();}
    }
    AdminUpsertRequest admin(String password) { return new AdminUpsertRequest("alice",password,"合成管理员","park","运营","13800000000","enabled"); }
}
