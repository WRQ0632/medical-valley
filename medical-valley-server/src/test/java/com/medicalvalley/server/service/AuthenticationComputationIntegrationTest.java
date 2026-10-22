package com.medicalvalley.server.service;

import com.medicalvalley.server.modules.admin.AdminUpsertRequest;
import com.medicalvalley.server.modules.auth.LoginRequest;
import com.medicalvalley.server.modules.settlement.*;
import com.medicalvalley.server.security.PasswordHasher;
import com.medicalvalley.server.service.session.SessionService;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 合成账号 + 真正独立事务与MySQL行锁；不包裹测试事务，不访问模型。 */
@SpringBootTest(properties = {"app.ai.enabled=false", "app.auth.computation.max-concurrency=2"})
@EnabledIfEnvironmentVariable(named="ISOLATION_DB_TEST", matches="true")
@EnabledIfEnvironmentVariable(named="DB_URL", matches="jdbc:mysql://127\\.0\\.0\\.1:[0-9]+/medical_valley_review_.*")
class AuthenticationComputationIntegrationTest {
    @Autowired AuthService auth;
    @Autowired AdminService admins;
    @Autowired SettlementAuthService settlement;
    @Autowired SessionService sessions;
    @Autowired JdbcTemplate jdbc;
    @MockitoSpyBean PasswordHasher hasher;
    @Autowired SqlProbe sqlProbe;
    @org.springframework.boot.test.context.TestConfiguration
    static class ProbeConfig {
        @org.springframework.context.annotation.Bean SqlProbe sqlProbe() { return new SqlProbe(); }
    }
    @org.apache.ibatis.plugin.Intercepts(@org.apache.ibatis.plugin.Signature(
        type=org.apache.ibatis.executor.Executor.class, method="query",
        args={org.apache.ibatis.mapping.MappedStatement.class,Object.class,org.apache.ibatis.session.RowBounds.class,org.apache.ibatis.session.ResultHandler.class}))
    static class SqlProbe implements org.apache.ibatis.plugin.Interceptor {
        volatile String suffix;
        volatile CountDownLatch reached;
        public Object intercept(org.apache.ibatis.plugin.Invocation call) throws Throwable {
            String id=((org.apache.ibatis.mapping.MappedStatement)call.getArgs()[0]).getId();
            if (suffix!=null && id.endsWith("."+suffix)) reached.countDown();
            return call.proceed();
        }
    }

    @Test void adminLoginBeforePasswordChangeCannotLeaveOldPasswordSession() throws Exception { race(false,false); }
    @Test void adminPasswordChangeBeforeLoginRejectsOldPassword() throws Exception { race(false,true); }
    @Test void enterpriseLoginBeforePasswordChangeRevokesLoginButKeepsChangingSession() throws Exception { race(true,false); }
    @Test void enterprisePasswordChangeBeforeLoginRejectsOldPassword() throws Exception { race(true,true); }

    void race(boolean enterprise, boolean changeFirst) throws Exception {
        String account="auth_"+UUID.randomUUID().toString().replace("-","");
        String old="Old123456", fresh="New123456";
        long id; String current;
        if (enterprise) {
            var registered=settlement.register(new SettlementRegisterRequest(account,old,"合成企业","测试","13800000000"));
            id=registered.user().enterpriseUserId(); current=registered.token();
        } else {
            id=admins.createAdmin(admin(account,old)).id(); current=null;
        }
        var entered=new CountDownLatch(1); var release=new CountDownLatch(1); var secondStarted=new CountDownLatch(1);
        var pool=Executors.newFixedThreadPool(2);
        try {
            if (changeFirst) {
                doAnswer(call -> { entered.countDown(); assertTrue(release.await(10,TimeUnit.SECONDS)); return call.callRealMethod(); })
                    .when(hasher).hash(fresh);
            } else {
                doAnswer(call -> { entered.countDown(); assertTrue(release.await(10,TimeUnit.SECONDS)); return call.callRealMethod(); })
                    .when(hasher).matches(eq(old),anyString());
            }
            Callable<String> login=() -> enterprise ? settlement.login(new SettlementLoginRequest(account,old)).token() : auth.login(new LoginRequest(account,old)).token();
            Callable<String> change=() -> {
                if (enterprise) settlement.changePassword(current,new SettlementPasswordUpdateRequest(old,fresh));
                else admins.updateAdmin(id,admin(account,fresh));
                return null;
            };
            var first=pool.submit(changeFirst?change:login);
            assertTrue(entered.await(10,TimeUnit.SECONDS));
            // 第二个事务确实到达账号锁调用，再释放首个事务的哈希探针。
            sqlProbe.reached=secondStarted;
            sqlProbe.suffix=enterprise ? (changeFirst?"lockEnterpriseUserByAccount":"lockEnterpriseUser")
                : (changeFirst?"lockAdminAuthByAccount":"lockAdminById");
            var second=pool.submit(changeFirst?login:change);
            assertTrue(secondStarted.await(10,TimeUnit.SECONDS));
            release.countDown();
            String issued=first.get(15,TimeUnit.SECONDS);
            if (changeFirst) {
                var error=assertThrows(ExecutionException.class, () -> second.get(15,TimeUnit.SECONDS));
                assertInstanceOf(IllegalArgumentException.class,error.getCause());
            } else {
                second.get(15,TimeUnit.SECONDS);
                if (enterprise) assertNull(sessions.getSettlementUser(issued));
                else assertNull(sessions.getAdminUser(issued));
            }
            if (enterprise) assertNotNull(sessions.getSettlementUser(current));
            assertNotNull(enterprise ? settlement.login(new SettlementLoginRequest(account,fresh)) : auth.login(new LoginRequest(account,fresh)));
        } finally {
            sqlProbe.suffix=null; release.countDown(); pool.shutdownNow(); assertTrue(pool.awaitTermination(10,TimeUnit.SECONDS));
            if (enterprise) sessions.removeOtherSettlementSessions(id,null);
            else sessions.removeOtherAdminSessions(id,null);
            jdbc.update("DELETE FROM "+(enterprise?"mv_enterprise_user":"mv_admin_user")+" WHERE id=?",id);
        }
    }
    AdminUpsertRequest admin(String account,String password) {
        return new AdminUpsertRequest(account,password,"测试","park","运营","13800000000","enabled");
    }
}
