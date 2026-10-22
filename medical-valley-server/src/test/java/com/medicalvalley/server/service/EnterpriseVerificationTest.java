package com.medicalvalley.server.service;

import com.medicalvalley.server.mapper.*;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.modules.settlement.*;
import com.medicalvalley.server.modules.apply.ApplyUpsertRequest;
import com.medicalvalley.server.security.UserContext;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties="app.ai.enabled=false")
@EnabledIfEnvironmentVariable(named="ISOLATION_DB_TEST", matches="true")
@Transactional
class EnterpriseVerificationTest {
    @Autowired com.medicalvalley.server.security.PasswordHasher fixtureHasher;
    @Autowired com.medicalvalley.server.service.session.SessionService fixtureSessions;
    // 测试框架已有回滚事务：仅种子构造绕过准入代理，真实认证入口由独立事务并发测试覆盖。
    SettlementAuthService fixtureAuth() { return new SettlementAuthService(park, fixtureHasher, fixtureSessions); }

    @Autowired EnterpriseVerificationService verification;
    @Autowired EnterpriseVerificationMapper audit;
    @Autowired SettlementService settlement;
    @Autowired ApplyService applies;
    @Autowired EnterpriseService enterprises;
    @Autowired ParkQueryMapper park;
    @Autowired JdbcTemplate jdbc;
    @BeforeEach void actor() { UserContext.setCurrentUser(new AuthUser("核验管理员","super",6L)); }
    @AfterEach void clear() { UserContext.clear(); }
    String unique() { return "核验"+UUID.randomUUID().toString().substring(0,8); }
    long enterprise(String name) {
        long id=park.nextEnterpriseId();
        jdbc.update("INSERT INTO mv_enterprise(id,name,industry,scale_label,scale_value,contact_name,contact_phone,status,entry_date) VALUES(?,?,'其他','50人以下',1,'测试','13800000000','active',CURRENT_DATE)",id,name);
        return id;
    }
    SettlementLoginResponse user(String name) { return fixtureAuth().register(new SettlementRegisterRequest(UUID.randomUUID().toString(),"Test123456-Strong",name,"测试","13800000000")); }
    @Test void manualGrantAndRevokeAreAuditedAndRejectStaleUpdates() {
        String name=unique(); long target=enterprise(name); var user=user(name); long id=user.user().enterpriseUserId();
        assertEquals(1,verification.list(user.user().account(),false,1,20).total());
        verification.verify(id,target,0,"证照已核实，联系人提供授权");
        assertTrue(settlement.getProfile(user.token()).enterpriseVerified());
        var events=verification.audits(id,1,20);
        assertEquals(1,events.total()); var event=events.records().getFirst();
        assertEquals(6,event.actorId()); assertEquals("核验管理员",event.actorName());
        assertEquals("manual",event.source()); assertFalse(event.beforeVerified()); assertTrue(event.afterVerified());
        assertNull(event.beforeEnterpriseId()); assertEquals(target,event.afterEnterpriseId());
        assertThrows(IllegalArgumentException.class,()->verification.revoke(id,0,"过期页面"));
        assertEquals(1,audit.auditCount(id));
        long otherTarget=enterprise(unique());
        assertThrows(IllegalArgumentException.class,()->verification.verify(id,otherTarget,1,"更换企业前未撤销"));
        verification.revoke(id,1,"联系人授权已撤销");
        assertFalse(settlement.getProfile(user.token()).enterpriseVerified());
        assertEquals(2,audit.auditCount(id)); assertEquals(2,audit.lock(id).revision());
        assertEquals("revoke",verification.audits(id,1,20).records().getFirst().action());
        assertThrows(IllegalArgumentException.class,()->verification.verify(id,target,0,"过期页面"));
        assertFalse(audit.lock(id).enterpriseVerified());
        verification.verify(id,otherTarget,2,"已核实新的企业授权");
        var rebind=verification.audits(id,1,20).records().getFirst();
        assertEquals(target,rebind.beforeEnterpriseId()); assertEquals(otherTarget,rebind.afterEnterpriseId());
        assertFalse(rebind.beforeVerified()); assertTrue(rebind.afterVerified());
        assertEquals(3,audit.auditCount(id));
    }
    @Test void propertyCannotGrantAndInvalidEvidenceOrEnterpriseCannotAuthorize() {
        var user=user(unique());long id=user.user().enterpriseUserId();long target=enterprise(unique());
        UserContext.setCurrentUser(new AuthUser("物业","property",1L));
        assertThrows(SecurityException.class,()->verification.verify(id,target,0,"证照核验"));
        assertNotNull(verification.list(user.user().account(),null,1,20));
        actor();
        assertThrows(IllegalArgumentException.class,()->verification.verify(id,target,0," "));
        assertThrows(IllegalArgumentException.class,()->verification.verify(id,Long.MAX_VALUE,0,"证照核验"));
        jdbc.update("UPDATE mv_enterprise SET status='inactive' WHERE id=?",target);
        assertThrows(IllegalArgumentException.class,()->verification.verify(id,target,0,"证照核验"));
        assertEquals(0,audit.auditCount(id));assertFalse(audit.lock(id).enterpriseVerified());
        jdbc.update("UPDATE mv_enterprise_user SET status='disabled' WHERE id=?",id);
        assertThrows(IllegalArgumentException.class,()->verification.verify(id,target,0,"证照核验"));
    }
    @Test void applicationApprovalUsesSameAuditAndPendingApplicationCannotBeBypassed() {
        String name=unique();long target=enterprise(name);var user=user(name);long id=user.user().enterpriseUserId();
        long application=settlement.submitApply(user.token(),new SettlementApplyRequest(name,"测试","13800000000",null,null,null,null)).applyId();
        assertThrows(IllegalArgumentException.class,()->verification.verify(id,target,0,"手工绕过审核"));
        var item=park.getApply(application);
        applies.updateApply(application,new ApplyUpsertRequest(name,item.contact(),item.phone(),item.applyDate(),"approved","核实证照及法人授权",null,null,null,null));
        assertEquals(1,audit.auditCount(id));
        var event=verification.audits(id,1,20).records().getFirst();
        assertEquals("approval",event.source());assertEquals(application,event.applyId());assertEquals(target,event.afterEnterpriseId());
        applies.updateApply(application,new ApplyUpsertRequest(name,item.contact(),item.phone(),item.applyDate(),"approved",null,null,null,null,null));
        assertEquals(1,audit.auditCount(id));
        applies.updateApply(application,new ApplyUpsertRequest(name,item.contact(),item.phone(),item.applyDate(),"rejected","授权材料无效",null,null,null,null));
        assertEquals(2,audit.auditCount(id));assertFalse(audit.lock(id).enterpriseVerified());
        assertEquals("授权材料无效",verification.audits(id,1,20).records().getFirst().evidence());
    }
    @Test void newEnterpriseApprovalCreatesArchiveAndAuditTogether() {
        String name=unique(); var user=user(name); long id=user.user().enterpriseUserId();
        long application=settlement.submitApply(user.token(),new SettlementApplyRequest(name,"测试","13800000000",null,null,null,null)).applyId();
        var item=park.getApply(application);
        applies.updateApply(application,new ApplyUpsertRequest(name,item.contact(),item.phone(),item.applyDate(),"approved","已核实新企业证照和联系人授权",null,null,null,null));
        var current=audit.lock(id);
        assertNotNull(current.enterpriseId()); assertTrue(current.enterpriseVerified());
        assertEquals(name,park.getEnterprise(current.enterpriseId()).name());
        assertEquals(1,audit.auditCount(id));
        assertEquals(current.enterpriseId(),verification.audits(id,1,20).records().getFirst().afterEnterpriseId());
    }
    @Test void deletingEnterpriseRevokesVerifiedAccountsAndKeepsAuditSnapshot() {
        String name=unique(); long target=enterprise(name); var user=user(name); long id=user.user().enterpriseUserId();
        verification.verify(id,target,0,"证照已核实，联系人提供授权");
        assertTrue(audit.lock(id).enterpriseVerified());
        assertEquals(1,verification.list(user.user().account(),true,1,20).total());
        enterprises.deleteEnterprise(target);
        // 企业删除后：账号核验被撤销，已核验列表为空，审计保留企业 ID 快照。
        assertFalse(audit.lock(id).enterpriseVerified());
        assertEquals(0,verification.list(user.user().account(),true,1,20).total());
        assertEquals(2,audit.auditCount(id));
        var event=verification.audits(id,1,20).records().getFirst();
        assertEquals("revoke",event.action()); assertEquals("enterprise",event.source());
        assertEquals(target,event.beforeEnterpriseId()); assertEquals(target,event.afterEnterpriseId());
        assertTrue(event.beforeVerified()); assertFalse(event.afterVerified());
        assertNull(park.getEnterprise(target));
    }
    @Test void disablingEnterpriseRevokesVerifiedAccounts() {
        String name=unique(); long target=enterprise(name); var user=user(name); long id=user.user().enterpriseUserId();
        verification.verify(id,target,0,"证照已核实，联系人提供授权");
        assertTrue(audit.lock(id).enterpriseVerified());
        var item=park.getEnterprise(target);
        enterprises.updateEnterprise(target,new com.medicalvalley.server.modules.enterprise.EnterpriseUpsertRequest(
            item.name(),item.industry(),item.scale(),item.scaleValue(),item.contact(),item.phone(),"inactive",item.entryDate()));
        assertFalse(audit.lock(id).enterpriseVerified());
        assertEquals(2,audit.auditCount(id));
        assertEquals("revoke",verification.audits(id,1,20).records().getFirst().action());
        // 重新启用不影响：核验状态保持已撤销，需管理员重新核验。
        assertEquals(0,verification.list(user.user().account(),true,1,20).total());
    }

}
