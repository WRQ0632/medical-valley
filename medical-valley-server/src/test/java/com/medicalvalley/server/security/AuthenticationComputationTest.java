package com.medicalvalley.server.security;

import com.medicalvalley.server.common.GlobalExceptionHandler;
import com.medicalvalley.server.controller.AuthController;
import com.medicalvalley.server.mapper.*;
import com.medicalvalley.server.modules.auth.*;
import com.medicalvalley.server.modules.admin.AdminUpsertRequest;
import com.medicalvalley.server.modules.settlement.*;
import com.medicalvalley.server.service.*;
import com.medicalvalley.server.service.session.SessionService;
import java.sql.Connection;
import java.util.concurrent.*;
import javax.sql.DataSource;
import org.junit.jupiter.api.*;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** 最小 Spring AOP + 真实事务 advisor；连接、行锁与哈希均为探针，不连接数据库。 */
class AuthenticationComputationTest {
    AnnotationConfigApplicationContext context;
    AuthService auth;
    ParkQueryMapper mapper;
    PasswordHasher hasher;
    DataSource source;
    Connection connection;

    @Configuration
    @EnableAspectJAutoProxy(proxyTargetClass = true)
    @EnableTransactionManagement
    static class Config {
        @Bean AuthenticationComputationAspect protection() { return new AuthenticationComputationAspect(1); }
        @Bean DataSource dataSource() throws Exception {
            var ds = mock(DataSource.class);
            var connection = mock(Connection.class);
            when(connection.getAutoCommit()).thenReturn(true);
            when(ds.getConnection()).thenReturn(connection);
            return ds;
        }
        @Bean DataSourceTransactionManager transactionManager(DataSource ds) { return new DataSourceTransactionManager(ds); }
        @Bean ParkQueryMapper mapper() { return mock(ParkQueryMapper.class); }
        @Bean EnterpriseVerificationMapper accounts() { return mock(EnterpriseVerificationMapper.class); }
        @Bean PasswordHasher hasher() { return mock(PasswordHasher.class); }
        @Bean SessionService sessions() { return mock(SessionService.class); }
        @Bean AuthService auth(ParkQueryMapper m, PasswordHasher h, SessionService s) { return new AuthService(m,h,s); }
        @Bean SettlementAuthService settlement(ParkQueryMapper m, PasswordHasher h, SessionService s) { return new SettlementAuthService(m,h,s); }
        @Bean AdminService admins(ParkQueryMapper m, PasswordHasher h, SessionService s) { return new AdminService(m,h,s); }
        @Bean EnterpriseAccountPasswordService reset(EnterpriseVerificationMapper a, ParkQueryMapper m, PasswordHasher h, SessionService s) {
            return new EnterpriseAccountPasswordService(a,m,h,s);
        }
    }
    @BeforeEach void setup() throws Exception {
        context = new AnnotationConfigApplicationContext(Config.class);
        auth = context.getBean(AuthService.class);
        mapper = context.getBean(ParkQueryMapper.class);
        hasher = context.getBean(PasswordHasher.class);
        source = context.getBean(DataSource.class);
        connection = source.getConnection();
        clearInvocations(source, connection);
        when(mapper.lockAdminAuthByAccount("test")).thenReturn(new AdminAuthRecord(1L,"test","hash","测试","super","运营","enabled"));
        when(hasher.matches("password", "hash")).thenReturn(true);
    }
    @AfterEach void close() { context.close(); }
    LoginRequest request() { return new LoginRequest("test", "password"); }
    static void await(CountDownLatch latch) throws InterruptedException { assertTrue(latch.await(10, TimeUnit.SECONDS)); }

    @Test void saturationRejectsEveryPasswordEntryBeforeConnectionLockOrHashAndReturns429() throws Exception {
        var entered = new CountDownLatch(1); var release = new CountDownLatch(1);
        when(hasher.matches("password","hash")).thenAnswer(call -> { entered.countDown(); await(release); return true; });
        var pool = Executors.newSingleThreadExecutor();
        try {
            var active = pool.submit(() -> auth.login(request()));
            await(entered);
            clearInvocations(source, mapper, hasher, context.getBean(SessionService.class));
            var settlement = context.getBean(SettlementAuthService.class);
            var admins = context.getBean(AdminService.class);
            var adminRequest = new AdminUpsertRequest("test","password","测试","park","运营","13800000000","enabled");
            assertThrows(AuthenticationBusyException.class, () -> auth.changePassword("token", new SettlementPasswordUpdateRequest("old", "Synthetic next password")));
            assertThrows(AuthenticationBusyException.class, () -> auth.login(request()));
            assertThrows(AuthenticationBusyException.class, () -> settlement.login(new SettlementLoginRequest("x","password")));
            assertThrows(AuthenticationBusyException.class, () -> settlement.register(new SettlementRegisterRequest("x","password","企业","联系人","13800000000")));
            assertThrows(AuthenticationBusyException.class, () -> settlement.changePassword("token",new SettlementPasswordUpdateRequest("old","newpass")));
            assertThrows(AuthenticationBusyException.class, () -> admins.createAdmin(adminRequest));
            assertThrows(AuthenticationBusyException.class, () -> admins.updateAdmin(1,adminRequest));
            assertThrows(AuthenticationBusyException.class, () -> context.getBean(EnterpriseAccountPasswordService.class).updateEnterpriseAccountPassword(1,"newpass"));
            var mvc = MockMvcBuilders.standaloneSetup(new AuthController(auth)).setControllerAdvice(new GlobalExceptionHandler()).build();
            mvc.perform(post("/api/auth/login").contentType("application/json").content("{\"username\":\"test\",\"password\":\"password\"}"))
                .andExpect(status().isTooManyRequests()).andExpect(header().string("Retry-After","1"))
                .andExpect(jsonPath("$.message").value("认证服务繁忙，请稍后重试"));
            verifyNoInteractions(source, mapper, hasher, context.getBean(SessionService.class));
            // 无密码的管理员资料更新不应争抢计算名额（仍走自己的原事务）。
            assertThrows(IllegalArgumentException.class, () -> admins.updateAdmin(99,
                new AdminUpsertRequest("test",null,"测试","park","运营","13800000000","enabled")));
            release.countDown(); active.get(10,TimeUnit.SECONDS);
            assertNotNull(auth.login(request()));
        } finally { release.countDown(); pool.shutdownNow(); }
    }

    @Test void permitIsHeldUntilCommitAndLoginUpgradeStaysInSameTransaction() throws Exception {
        var committing = new CountDownLatch(1); var release = new CountDownLatch(1);
        when(hasher.needsUpgrade("hash")).thenReturn(true);
        when(hasher.hash("password")).thenReturn("upgraded");
        doAnswer(call -> { committing.countDown(); await(release); return null; }).when(connection).commit();
        var pool = Executors.newSingleThreadExecutor();
        try {
            var active = pool.submit(() -> auth.login(request())); await(committing);
            clearInvocations(source);
            assertThrows(AuthenticationBusyException.class, () -> auth.login(request()));
            verifyNoInteractions(source);
            var order = inOrder(connection,mapper,hasher,context.getBean(SessionService.class));
            order.verify(connection).setAutoCommit(false);
            order.verify(mapper).lockAdminAuthByAccount("test");
            order.verify(hasher).matches("password","hash");
            order.verify(hasher).needsUpgrade("hash"); order.verify(hasher).hash("password");
            order.verify(mapper).updateAdminPassword(1L,"upgraded");
            order.verify(context.getBean(SessionService.class)).saveAdminSession(anyString(),any());
            order.verify(connection).commit();
            release.countDown(); active.get(10,TimeUnit.SECONDS);
            assertNotNull(auth.login(request()));
        } finally { release.countDown(); pool.shutdownNow(); }
    }

    @Test void rollbackAndErrorReleasePermit() {
        when(hasher.matches("password","hash")).thenThrow(new AssertionError("probe"));
        assertThrows(AssertionError.class, () -> auth.login(request()));
        doReturn(false).when(hasher).matches("password","hash");
        assertThrows(IllegalArgumentException.class, () -> auth.login(request()));
        doReturn(true).when(hasher).matches("password","hash");
        assertNotNull(auth.login(request()));
    }

    @Test void existingTransactionFailsClosedBeforeAuthenticationWork() {
        new TransactionTemplate(context.getBean(DataSourceTransactionManager.class)).executeWithoutResult(status -> {
            clearInvocations(mapper,hasher);
            assertThrows(IllegalStateException.class, () -> auth.login(request()));
            verifyNoInteractions(mapper,hasher);
        });
        assertNotNull(auth.login(request()));
    }

    @Test void commitFailureAlsoReleasesPermit() throws Exception {
        doThrow(new java.sql.SQLException("commit probe")).doNothing().when(connection).commit();
        assertThrows(org.springframework.transaction.TransactionSystemException.class, () -> auth.login(request()));
        assertNotNull(auth.login(request()));
    }

    @Test void invalidConfigurationFailsAtConstruction() {
        assertThrows(IllegalArgumentException.class, () -> new AuthenticationComputationAspect(0));
        assertThrows(IllegalArgumentException.class, () -> new AuthenticationComputationAspect(65));
    }
}
