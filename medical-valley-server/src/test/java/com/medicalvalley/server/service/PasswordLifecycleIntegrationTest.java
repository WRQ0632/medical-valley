package com.medicalvalley.server.service;

import com.medicalvalley.server.mapper.ParkQueryMapper;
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

/** 合成账号，数据库当前读、独立事务、撤销与回滚；不调用模型。 */
@org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
@SpringBootTest(properties={"app.ai.enabled=false","app.auth.computation.max-concurrency=2"})
@EnabledIfEnvironmentVariable(named="ISOLATION_DB_TEST",matches="true")
@EnabledIfEnvironmentVariable(named="DB_URL",matches="jdbc:mysql://127\\.0\\.0\\.1:[0-9]+/medical_valley_review_.*")
class PasswordLifecycleIntegrationTest {
    @Autowired org.springframework.test.web.servlet.MockMvc mvc;
    @Autowired AuthService park;
    @Autowired AdminService admins;
    @Autowired SettlementAuthService enterprise;
    @Autowired EnterpriseAccountPasswordService reset;
    @Autowired JdbcTemplate jdbc;
    @MockitoSpyBean SessionService sessions;
    @Autowired ParkQueryMapper mapper;
    @Autowired SqlProbe probe;
    @org.springframework.boot.test.context.TestConfiguration
    static class ProbeConfig { @org.springframework.context.annotation.Bean SqlProbe probe() { return new SqlProbe(); } }
    @org.apache.ibatis.plugin.Intercepts(@org.apache.ibatis.plugin.Signature(type=org.apache.ibatis.executor.Executor.class,method="query",args={org.apache.ibatis.mapping.MappedStatement.class,Object.class,org.apache.ibatis.session.RowBounds.class,org.apache.ibatis.session.ResultHandler.class}))
    static class SqlProbe implements org.apache.ibatis.plugin.Interceptor {
        volatile String suffix;volatile CountDownLatch reached;
        public Object intercept(org.apache.ibatis.plugin.Invocation call) throws Throwable {
            String id=((org.apache.ibatis.mapping.MappedStatement)call.getArgs()[0]).getId();
            if(suffix!=null && id.endsWith("."+suffix)) reached.countDown();
            return call.proceed();
        }
    }
    @MockitoSpyBean PasswordHasher hasher;
    String account,table,token;long id;boolean corporate;
    final String old="Initial synthetic passphrase",fresh="Changed synthetic passphrase",temporary="Reset synthetic passphrase";
    @BeforeEach void context(){AuthenticationTestContext.open();}
    @AfterEach void clean(){
        if(table!=null){if(corporate)sessions.removeOtherSettlementSessions(id,null);else sessions.removeOtherAdminSessions(id,null);jdbc.update("DELETE FROM "+table+" WHERE id=?",id);}
        AuthenticationTestContext.close();
    }
    void create(boolean corporate){
        this.corporate=corporate;account="lifecycle_"+UUID.randomUUID().toString().replace("-","");
        table=corporate?"mv_enterprise_user":"mv_admin_user";
        if(corporate){var result=enterprise.register(new SettlementRegisterRequest(account,old,"合成企业","人","13800000000"));id=result.user().enterpriseUserId();token=result.token();}
        else {id=admins.createAdmin(admin(old)).id();token=park.login(new LoginRequest(account,old)).token();}
    }
    AdminUpsertRequest admin(String password){return new AdminUpsertRequest(account,password,"合成","property","运营","13800000000","enabled");}
    int flag(){return jdbc.queryForObject("SELECT password_change_required FROM "+table+" WHERE id=?",Integer.class,id);}
    void change(){if(corporate)enterprise.changePassword(token,new SettlementPasswordUpdateRequest(old,fresh));else park.changePassword(token,new SettlementPasswordUpdateRequest(old,fresh));}
    void reset(){if(corporate)reset.updateEnterpriseAccountPassword(id,temporary);else admins.updateAdmin(id,admin(temporary));}
    @Test void lifecycleForBothDomains(){for(boolean domain:new boolean[]{false,true}){
        create(domain);assertEquals(domain?0:1,flag());
        if(domain)mapper.setEnterprisePasswordChangeRequired(id,true);
        change();assertEquals(0,flag());
        if(domain)assertNotNull(sessions.getSettlementUser(token));else assertNull(sessions.getAdminUser(token));
        reset();assertEquals(1,flag());
        var required=domain?enterprise.login(new SettlementLoginRequest(account,temporary)).user().passwordChangeRequired():park.login(new LoginRequest(account,temporary)).user().passwordChangeRequired();assertTrue(required);
        if(domain)sessions.removeOtherSettlementSessions(id,null);else sessions.removeOtherAdminSessions(id,null);
        jdbc.update("DELETE FROM "+table+" WHERE id=?",id);table=null;
    }}
    @Test void realHttpPropertySelfChangeRequiresNoAdminUpdateAndRevokesCurrentToken() throws Exception {
        create(false);
        var get=org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/auth/me").header("Authorization","Bearer "+token);
        mvc.perform(get).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.data.passwordChangeRequired").value(true));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/admins").header("Authorization","Bearer "+token))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isForbidden())
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/auth/password").header("Authorization","Bearer "+token)
            .contentType("application/json").content(new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(new SettlementPasswordUpdateRequest(old,fresh))))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/auth/me").header("Authorization","Bearer "+token))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isUnauthorized());
        assertFalse(park.login(new LoginRequest(account,fresh)).user().passwordChangeRequired());
    }
    @Test void twoParkSelfChangesOnlyFirstCanCommit() throws Exception {selfRace(false);}
    @Test void twoEnterpriseSelfChangesOnlyFirstCanCommit() throws Exception {selfRace(true);}
    void selfRace(boolean domain) throws Exception {
        create(domain);var entered=new CountDownLatch(1);var release=new CountDownLatch(1);var secondAtLock=new CountDownLatch(1);
        doAnswer(c->{entered.countDown();assertTrue(release.await(10,TimeUnit.SECONDS));return c.callRealMethod();}).when(hasher).hash(fresh);
        var pool=Executors.newFixedThreadPool(2);
        Callable<Void> self=()->{AuthenticationTestContext.open();try{change();return null;}finally{AuthenticationTestContext.close();}};
        try {
            var first=pool.submit(self);assertTrue(entered.await(10,TimeUnit.SECONDS));
            probe.reached=secondAtLock;probe.suffix=domain?"lockEnterpriseUser":"lockAdminMutations";
            var second=pool.submit(self);assertTrue(secondAtLock.await(10,TimeUnit.SECONDS));release.countDown();first.get(15,TimeUnit.SECONDS);
            assertInstanceOf(IllegalArgumentException.class,assertThrows(ExecutionException.class,()->second.get(15,TimeUnit.SECONDS)).getCause());
            assertEquals(0,flag());assertTrue(hasher.matches(fresh,jdbc.queryForObject("SELECT login_password FROM "+table+" WHERE id=?",String.class,id)));
            if(domain)assertNotNull(sessions.getSettlementUser(token));else assertNull(sessions.getAdminUser(token));
        } finally {probe.suffix=null;release.countDown();pool.shutdownNow();assertTrue(pool.awaitTermination(10,TimeUnit.SECONDS));}
    }
    @Test void parkFailureAfterHashAndFlagWriteRollsBackAll(){rollback(false);}
    @Test void enterpriseFailureAfterHashAndFlagWriteRollsBackAll(){rollback(true);}
    void rollback(boolean domain){
        create(domain);int before=flag();String hash=jdbc.queryForObject("SELECT login_password FROM "+table+" WHERE id=?",String.class,id);
        if(domain)doThrow(new IllegalStateException("synthetic rollback")).when(sessions).removeOtherSettlementSessions(id,token);
        else doThrow(new IllegalStateException("synthetic rollback")).when(sessions).removeOtherAdminSessions(id,null);
        assertThrows(IllegalStateException.class,this::change);assertEquals(before,flag());
        assertEquals(hash,jdbc.queryForObject("SELECT login_password FROM "+table+" WHERE id=?",String.class,id));
        assertNotNull(domain?sessions.getSettlementUser(token):sessions.getAdminUser(token));
        clearInvocations(sessions);
        if(domain)doCallRealMethod().when(sessions).removeOtherSettlementSessions(id,token);else doCallRealMethod().when(sessions).removeOtherAdminSessions(id,null);
    }
    @Test void parkResetBeforeSelfChangeCannotReviveRevokedToken() throws Exception {race(false,false);}
    @Test void enterpriseResetBeforeSelfChangeCannotReviveRevokedToken() throws Exception {race(true,false);}
    @Test void parkSelfChangeBeforeResetLeavesResetState() throws Exception {race(false,true);}
    @Test void enterpriseSelfChangeBeforeResetLeavesResetState() throws Exception {race(true,true);}
    void race(boolean domain,boolean selfFirst) throws Exception {
        create(domain);var entered=new CountDownLatch(1);var release=new CountDownLatch(1);var secondAtLock=new CountDownLatch(1);
        String firstPassword=selfFirst?fresh:temporary;
        doAnswer(call->{entered.countDown();assertTrue(release.await(10,TimeUnit.SECONDS));return call.callRealMethod();}).when(hasher).hash(firstPassword);
        var pool=Executors.newFixedThreadPool(2);
        Callable<Void> self=()->{AuthenticationTestContext.open();try{change();return null;}finally{AuthenticationTestContext.close();}};
        Callable<Void> resetCall=()->{AuthenticationTestContext.open();try{reset();return null;}finally{AuthenticationTestContext.close();}};
        try{
            var first=pool.submit(selfFirst?self:resetCall);assertTrue(entered.await(10,TimeUnit.SECONDS));
            // 在账号/互斥锁调用前置探针确认第二个事务进入等待路径。
            if(domain){
                probe.reached=secondAtLock;probe.suffix=selfFirst?"lock":"lockEnterpriseUser";
                var second=pool.submit(selfFirst?resetCall:self);assertTrue(secondAtLock.await(10,TimeUnit.SECONDS));
                release.countDown();first.get(15,TimeUnit.SECONDS);
                if(selfFirst)second.get(15,TimeUnit.SECONDS);
                else assertInstanceOf(IllegalArgumentException.class,assertThrows(ExecutionException.class,()->second.get(15,TimeUnit.SECONDS)).getCause());
            }else{
                probe.reached=secondAtLock;probe.suffix="lockAdminMutations";
                var second=pool.submit(selfFirst?resetCall:self);assertTrue(secondAtLock.await(10,TimeUnit.SECONDS));release.countDown();first.get(15,TimeUnit.SECONDS);
                if(selfFirst)second.get(15,TimeUnit.SECONDS);else assertInstanceOf(IllegalArgumentException.class,assertThrows(ExecutionException.class,()->second.get(15,TimeUnit.SECONDS)).getCause());
            }
            assertEquals(1,flag());assertTrue(hasher.matches(temporary,jdbc.queryForObject("SELECT login_password FROM "+table+" WHERE id=?",String.class,id)));
            assertNull(domain?sessions.getSettlementUser(token):sessions.getAdminUser(token));
        }finally{probe.suffix=null;release.countDown();pool.shutdownNow();assertTrue(pool.awaitTermination(10,TimeUnit.SECONDS));}
    }
}
