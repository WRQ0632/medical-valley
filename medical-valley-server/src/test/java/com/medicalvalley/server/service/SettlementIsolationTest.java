package com.medicalvalley.server.service;

import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.apply.ApplyUpsertRequest;
import com.medicalvalley.server.modules.settlement.*;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.support.TransactionTemplate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import com.medicalvalley.server.security.UserContext;
import com.medicalvalley.server.modules.auth.AuthUser;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;

/** 仅显式启用隔离数据库时运行；实际验证 MyBatis SQL 而非模拟查询结果。 */
@SpringBootTest(properties = "app.ai.enabled=false")
@EnabledIfEnvironmentVariable(named = "ISOLATION_DB_TEST", matches = "true")
@Transactional
class SettlementIsolationTest {
    @Autowired SettlementService service;
    @Autowired com.medicalvalley.server.security.PasswordHasher passwordHasher;
    @Autowired com.medicalvalley.server.service.session.SessionService sessions;

    // 隔离测试已由测试框架开启回滚事务，认证种子直接构造服务；真实代理并发另见 AuthenticationComputationIntegrationTest。
    private SettlementAuthService fixtureAuth() { return new SettlementAuthService(mapper, passwordHasher, sessions); }
    @Autowired ApplyService applies;
    @Autowired ParkQueryMapper mapper;
    @Autowired com.medicalvalley.server.mapper.EnterpriseVerificationMapper verificationAudit;
    @Autowired JdbcTemplate jdbc;
    @Autowired org.mybatis.spring.SqlSessionTemplate sqlSession;
    @Autowired PlatformTransactionManager transactions;

    @BeforeEach void operator() { UserContext.setCurrentUser(new AuthUser("测试管理员", "super", 6L)); }
    @AfterEach void clearOperator() { UserContext.clear(); }

    private String name() { return "隔离" + UUID.randomUUID().toString().substring(0, 8); }
    private long enterprise(String name) {
        long id = mapper.nextEnterpriseId();
        jdbc.update("INSERT INTO mv_enterprise (id,name,industry,scale_label,scale_value,contact_name,contact_phone,status,entry_date) VALUES (?,?,'其他','50人以下',1,'测试','13800000000','active',CURRENT_DATE)", id, name);
        return id;
    }
    private SettlementLoginResponse register(String name) {
        return fixtureAuth().register(new SettlementRegisterRequest(UUID.randomUUID().toString(), "Test123456-Strong", name, "测试", "13800000000"));
    }
    private void contract(long id, String name) {
        long key = mapper.nextContractId();
        jdbc.update("INSERT INTO mv_contract (id,contract_no,enterprise_id,enterprise_name,contract_type,signing_date,expire_date,status,amount) VALUES (?,?,?,?,'lease',CURRENT_DATE,'2099-01-01','active',100)", key, "ISO" + key, id, name);
    }
    @Test void existingEnterpriseNameDoesNotGrantAccessAndApprovalBindsOnlySubmittingAccount() {
        String name = name(); long id = enterprise(name); contract(id, name);
        var first = register(name); var second = register(name);
        assertNull(mapper.getEnterpriseUserById(first.user().enterpriseUserId()).enterpriseId());
        assertFalse(service.getProfile(first.token()).enterpriseVerified());
        assertEquals(0, service.listContracts(first.token(), 1, 20).total());
        var submission = service.submitApply(first.token(), new SettlementApplyRequest(name, "测试", "13800000000", null, null, null, null));
        assertNull(mapper.getApplyEnterpriseId(submission.applyId()));
        assertEquals(1, service.listApplies(first.token(), 1, 20).total());
        assertEquals(0, service.listApplies(second.token(), 1, 20).total());
        assertThrows(IllegalArgumentException.class, () -> service.submitApply(first.token(), new SettlementApplyRequest(name, "测试", "13800000000", null, null, null, null)));
        assertNotNull(fixtureAuth().login(new SettlementLoginRequest(first.user().account(), "Test123456-Strong")));
        var a = mapper.getApply(submission.applyId());
        applies.updateApply(a.id(), new ApplyUpsertRequest(a.name(), a.contact(), a.phone(), a.applyDate(), "approved", "已核实证照与联系人授权", null, null, null, null));
        assertTrue(mapper.getEnterpriseUserById(first.user().enterpriseUserId()).enterpriseVerified());
        assertTrue(service.getProfile(first.token()).enterpriseVerified());
        assertFalse(mapper.getEnterpriseUserById(second.user().enterpriseUserId()).enterpriseVerified());
        assertEquals(1, service.listContracts(first.token(), 1, 20).total());
        assertEquals(0, service.listContracts(second.token(), 1, 20).total());
        jdbc.update("UPDATE mv_enterprise SET name=? WHERE id=?", name(), id);
        assertEquals(1, service.listContracts(first.token(), 1, 20).total());
        applies.updateApply(a.id(), new ApplyUpsertRequest(a.name(), a.contact(), a.phone(), a.applyDate(), "rejected", "撤回核验", null, null, null, null));
        assertFalse(mapper.getEnterpriseUserById(first.user().enterpriseUserId()).enterpriseVerified());
        assertEquals(0, service.listContracts(first.token(), 1, 20).total());
        // 拒绝原因贯通到企业端申请列表（管理端提示“将展示给申请企业”）
        var appliesAfterReject = service.listApplies(first.token(), 1, 20).records();
        assertEquals("rejected", appliesAfterReject.getFirst().status());
        assertEquals("撤回核验", appliesAfterReject.getFirst().reason());
    }
    @Test void revokedApplicationCannotRestoreAnotherEnterprisesPermissionByRenaming() {
        String firstName = name(), secondName = name();
        long firstId = enterprise(firstName), secondId = enterprise(secondName);
        contract(firstId, firstName); contract(secondId, secondName);
        var user = register(firstName);
        long id = service.submitApply(user.token(), new SettlementApplyRequest(firstName, "测试", "13800000000", null, null, null, null)).applyId();
        var a = mapper.getApply(id);
        applies.updateApply(id, new ApplyUpsertRequest(firstName, a.contact(), a.phone(), a.applyDate(), "approved", "已核实证照与联系人授权", null, null, null, null));
        assertThrows(IllegalArgumentException.class, () -> applies.updateApply(id,
            new ApplyUpsertRequest(secondName, a.contact(), a.phone(), a.applyDate(), "approved", "已核实证照与联系人授权", null, null, null, null)));
        applies.updateApply(id, new ApplyUpsertRequest(firstName, a.contact(), a.phone(), a.applyDate(), "rejected", "撤回", null, null, null, null));
        assertThrows(IllegalArgumentException.class, () -> applies.updateApply(id,
            new ApplyUpsertRequest(secondName, a.contact(), a.phone(), a.applyDate(), "approved", "已核实证照与联系人授权", null, null, null, null)));
        assertEquals(firstName, mapper.getApply(id).name());
        assertEquals(firstId, mapper.getApplyEnterpriseId(id));
        assertFalse(mapper.getEnterpriseUserById(user.user().enterpriseUserId()).enterpriseVerified());
        assertEquals(0, service.listContracts(user.token(), 1, 20).total());
        // 未关联的新申请允许更正名称，再核验新的企业。
        long replacement = service.submitApply(user.token(), new SettlementApplyRequest(firstName, "测试", "13800000000", null, null, null, null)).applyId();
        var b = mapper.getApply(replacement);
        applies.updateApply(replacement, new ApplyUpsertRequest(secondName, b.contact(), b.phone(), b.applyDate(), "approved", "已核实证照与联系人授权", null, null, null, null));
        assertEquals(secondId, mapper.getEnterpriseUserById(user.user().enterpriseUserId()).enterpriseId());
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void staleTransactionAndCachedAccountCannotSubmitAfterAnotherTransactionCommitted() {
        var user = register(name());
        long owner = user.user().enterpriseUserId();
        var request = new SettlementApplyRequest(user.user().enterpriseName(), "测试", "13800000000", null, null, null, null);
        var executor = Executors.newSingleThreadExecutor();
        try {
            new TransactionTemplate(transactions).executeWithoutResult(status -> {
                // 固定事务交错：本事务建立旧快照后，另一个独立事务完成提交。
                assertNull(mapper.getEnterpriseUserById(owner).applyId());
                try {
                    executor.submit(() -> service.submitApply(user.token(), request)).get(10, TimeUnit.SECONDS);
                } catch (Exception e) { throw new AssertionError("并发事务未完成", e); }
                assertThrows(IllegalArgumentException.class, () -> service.submitApply(user.token(), request));
                status.setRollbackOnly();
            });
            assertEquals(1L, jdbc.queryForObject("SELECT COUNT(*) FROM mv_apply_record WHERE owner_user_id=? AND status='pending'", Long.class, owner));
            Long latest = mapper.getEnterpriseUserById(owner).applyId();
            assertNotNull(latest);
            assertEquals(latest, jdbc.queryForObject("SELECT id FROM mv_apply_record WHERE owner_user_id=?", Long.class, owner));
        } finally {
            executor.shutdownNow();
            service.logout(user.token());
            jdbc.update("DELETE FROM mv_apply_record WHERE owner_user_id=?", owner);
            jdbc.update("DELETE FROM mv_enterprise_user WHERE id=?", owner);
        }
    }

    @Test void unverifiedLegacyBindingAndSameNameRowsCannotBypassOwnership() {
        String name = name(); long own = enterprise(name); long other = enterprise(name());
        var first = register(name); var second = register(name);
        contract(other, name); contract(own, name);
        jdbc.update("UPDATE mv_enterprise_user SET enterprise_id=? WHERE id=?", own, first.user().enterpriseUserId());
        assertEquals(0, service.listContracts(first.token(), 1, 20).total());
        var repair = service.submitRepair(first.token(), new SettlementRepairRequest("ac", "测试报修", "测试", "13800000000"));
        var feedback = service.submitFeedback(first.token(), new SettlementFeedbackRequest("suggestion", "测试反馈"));
        assertEquals(1, service.listRepairs(first.token(), 1, 20).total());
        assertEquals(0, service.listRepairs(second.token(), 1, 20).total());
        assertEquals(1, service.listFeedbacks(first.token(), 1, 20).total());
        assertEquals(0, service.listFeedbacks(second.token(), 1, 20).total());
        // 名称相同、明确属于其他企业的行，即使带相同提交账号也不得越过企业归属。
        jdbc.update("UPDATE mv_repair_order SET enterprise_id=? WHERE id=?", other, repair.id());
        jdbc.update("UPDATE mv_feedback SET enterprise_id=? WHERE id=?", other, feedback.id());
        jdbc.update("UPDATE mv_enterprise_user SET enterprise_verified=TRUE WHERE id=?", first.user().enterpriseUserId());
        sqlSession.clearCache(); // JDBC改种子不会清MyBatis一级缓存，不依赖会话过期删除的偶然刷新。
        assertEquals(0, service.listRepairs(first.token(), 1, 20).total());
        assertEquals(0, service.listFeedbacks(first.token(), 1, 20).total());
        assertEquals(1, service.listContracts(first.token(), 1, 20).total());
        assertEquals(1, service.listContracts(first.token(), 1, 20).records().size());
    }
    @Test void approvalCreatesNewEnterpriseButNeverReactivatesDisabledApplicant() {
        String name = name();
        var user = register(name);
        var submission = service.submitApply(user.token(), new SettlementApplyRequest(name, "测试", "13800000000", null, null, null, null));
        jdbc.update("UPDATE mv_enterprise_user SET status='disabled' WHERE id=?", user.user().enterpriseUserId());
        var a = mapper.getApply(submission.applyId());
        assertThrows(IllegalArgumentException.class, () -> applies.updateApply(a.id(), new ApplyUpsertRequest(a.name(), a.contact(), a.phone(), a.applyDate(), "approved", "已核实证照与联系人授权", null, null, null, null)));
        var current = mapper.getEnterpriseUserById(user.user().enterpriseUserId());
        assertEquals("disabled", current.status());
        assertFalse(current.enterpriseVerified());
        assertThrows(SecurityException.class, () -> service.getCurrentUser(user.token()));
    }
    @Test void deletingApprovedApplicationRevokesVerificationAndDataAccess() {
        String name = name(); long id = enterprise(name); contract(id, name);
        var user = register(name);
        long owner = user.user().enterpriseUserId();
        var submission = service.submitApply(user.token(), new SettlementApplyRequest(name, "测试", "13800000000", null, null, null, null));
        var a = mapper.getApply(submission.applyId());
        applies.updateApply(a.id(), new ApplyUpsertRequest(a.name(), a.contact(), a.phone(), a.applyDate(), "approved", "已核实证照与联系人授权", null, null, null, null));
        assertTrue(mapper.getEnterpriseUserById(owner).enterpriseVerified());
        assertEquals(1, service.listContracts(user.token(), 1, 20).total());
        long auditsBefore = verificationAudit.auditCount(owner);
        applies.deleteApply(a.id());
        assertNull(mapper.getApply(a.id()));
        // 删除当前核验来源的申请后：授权被同事务撤销并留下审计，账号不能再读企业数据。
        assertFalse(mapper.getEnterpriseUserById(owner).enterpriseVerified());
        assertEquals(0, service.listContracts(user.token(), 1, 20).total());
        assertEquals(auditsBefore + 1, verificationAudit.auditCount(owner));
        var event = verificationAudit.audits(owner, 0, 1).getFirst();
        assertEquals("revoke", event.action());
        assertEquals(a.id(), event.applyId());
    }
    @Test void disabledOrDeletedEnterpriseAccountsCannotKeepUsingOldTokens() {
        var user = register(name());
        jdbc.update("UPDATE mv_enterprise_user SET status='disabled' WHERE id=?", user.user().enterpriseUserId());
        assertThrows(SecurityException.class, () -> service.getCurrentUser(user.token()));
        var deleted = register(name());
        jdbc.update("DELETE FROM mv_enterprise_user WHERE id=?", deleted.user().enterpriseUserId());
        assertThrows(IllegalArgumentException.class, () -> service.getCurrentUser(deleted.token()));
    }
}
