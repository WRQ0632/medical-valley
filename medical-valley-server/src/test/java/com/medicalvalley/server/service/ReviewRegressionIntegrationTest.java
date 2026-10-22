package com.medicalvalley.server.service;

import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.ai.mapper.AiModelConfigMapper;
import com.medicalvalley.server.ai.service.ModelConfigService;
import com.medicalvalley.server.ai.modules.ModelConfigUpsertRequest;
import com.medicalvalley.server.modules.admin.AdminUpsertRequest;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.service.session.SessionService;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** 仅在独立测试库执行。旧事务快照不得破坏管理员和模型启用状态的不变量。 */
@SpringBootTest(properties = "app.ai.enabled=false")
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "ISOLATION_DB_TEST", matches = "true")
class ReviewRegressionIntegrationTest {
    @Autowired AdminService admins;
    @Autowired AuthService auth;
    @Autowired ParkQueryMapper park;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactions;
    @Autowired ModelConfigService configs;
    @Autowired AiModelConfigMapper models;
    @Autowired SessionService sessions;
    @Autowired MockMvc mvc;
    private List<Map<String, Object>> originalAdmins;
    private List<Long> enabledModels;
    private long first, second;

    @BeforeEach void setup() {
        AuthenticationTestContext.open();
        originalAdmins = jdbc.queryForList("SELECT id,role_code FROM mv_admin_user");
        enabledModels = jdbc.queryForList("SELECT id FROM mv_model_config WHERE enabled=1", Long.class);
        jdbc.update("UPDATE mv_admin_user SET role_code='park'");
        first = admins.createAdmin(role("review_" + java.util.UUID.randomUUID().toString().replace("-", ""), "super", "Test123456-Strong")).id();
        second = admins.createAdmin(role("review_" + java.util.UUID.randomUUID().toString().replace("-", ""), "park", "Test123456-Strong")).id();
    }
    @AfterEach void cleanup() {
        jdbc.update("DELETE FROM mv_session WHERE user_id IN (?,?) AND user_type='park'", first, second);
        jdbc.update("DELETE FROM mv_admin_user WHERE id IN (?,?)", first, second);
        for (var row : originalAdmins) jdbc.update("UPDATE mv_admin_user SET role_code=? WHERE id=?", row.get("role_code"), row.get("id"));
        jdbc.update("UPDATE mv_model_config SET enabled=0");
        for (long id : enabledModels) jdbc.update("UPDATE mv_model_config SET enabled=1 WHERE id=?", id);
    }
    AdminUpsertRequest role(String account, String role, String password) {
        return new AdminUpsertRequest(account, password, "测试", role, "运营", "13800000000", "enabled");
    }
    AdminUpsertRequest role(long id, String role) { return role(park.getAdmin(id).account(), role, null); }

    void staleAdmin(boolean delete) throws Exception {
        var snapshot = new CountDownLatch(1);
        var proceed = new CountDownLatch(1);
        var pool = Executors.newSingleThreadExecutor();
        try {
            var request = role(second, "park");
            var future = pool.submit(() -> new TransactionTemplate(transactions).execute(status -> {
                assertEquals("park", park.getAdmin(second).role());
                snapshot.countDown();
                try { assertTrue(proceed.await(10, TimeUnit.SECONDS)); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException(e); }
                assertThrows(IllegalArgumentException.class, () -> {
                    if (delete) admins.deleteAdmin(second);
                    else admins.updateAdmin(second, request);
                });
                // 被拒绝的 REQUIRED 事务已标记回滚，外层快照事务也明确回滚。
                status.setRollbackOnly();
                return null;
            }));
            assertTrue(snapshot.await(10, TimeUnit.SECONDS));
            admins.updateAdmin(second, role(second, "super"));
            admins.updateAdmin(first, role(first, "park"));
            proceed.countDown();
            future.get(15, TimeUnit.SECONDS);
            assertEquals("super", park.getAdmin(second).role());
            assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM mv_admin_user WHERE role_code='super' AND status='enabled'", Integer.class));
        } finally { proceed.countDown(); pool.shutdownNow(); }
    }
    @AfterEach void clearAuthContext() { AuthenticationTestContext.close(); }
    @Test void oldSnapshotCannotDemoteTheLastSuper() throws Exception { staleAdmin(false); }
    @Test void oldSnapshotCannotDeleteTheLastSuper() throws Exception { staleAdmin(true); }

    @Test void concurrentDemotionsKeepOneSuperWithoutDeadlock() throws Exception {
        admins.updateAdmin(second, role(second, "super"));
        var a = role(first, "park");
        var b = role(second, "park");
        var start = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var one = pool.submit(() -> demoteAfter(start, first, a));
            var two = pool.submit(() -> demoteAfter(start, second, b));
            start.countDown();
            int successes = (one.get(15, TimeUnit.SECONDS) ? 1 : 0) + (two.get(15, TimeUnit.SECONDS) ? 1 : 0);
            assertEquals(1, successes);
            assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM mv_admin_user WHERE role_code='super' AND status='enabled'", Integer.class));
        } finally { start.countDown(); pool.shutdownNow(); }
    }
    boolean demoteAfter(CountDownLatch start, long id, AdminUpsertRequest request) throws InterruptedException {
        assertTrue(start.await(10, TimeUnit.SECONDS));
        try { admins.updateAdmin(id, request); return true; }
        catch (IllegalArgumentException rejected) { return false; }
    }

    @Test void modelMetadataEditDoesNotUndoConcurrentSwitch() throws Exception {
        var a = configs.create(new ModelConfigUpsertRequest("review-A", "http://127.0.0.1:1", "mock", "mock", null));
        var b = configs.create(new ModelConfigUpsertRequest("review-B", "http://127.0.0.1:1", "mock", "mock", null));
        configs.setEnabled(a.id(), true);
        var snapshot = new CountDownLatch(1);
        var proceed = new CountDownLatch(1);
        var pool = Executors.newSingleThreadExecutor();
        try {
            var future = pool.submit(() -> new TransactionTemplate(transactions).execute(status -> {
                assertTrue(models.findById(a.id()).enabled());
                snapshot.countDown();
                try { assertTrue(proceed.await(10, TimeUnit.SECONDS)); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException(e); }
                configs.update(a.id(), new ModelConfigUpsertRequest("edited-A", "http://127.0.0.1:1", "mock", "mock", null));
                return null;
            }));
            assertTrue(snapshot.await(10, TimeUnit.SECONDS));
            configs.setEnabled(b.id(), true);
            proceed.countDown();
            future.get(15, TimeUnit.SECONDS);
            assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM mv_model_config WHERE enabled=1", Integer.class));
            assertEquals(b.id(), models.findEnabled().id());
            assertEquals("edited-A", models.findById(a.id()).name());
        } finally {
            proceed.countDown(); pool.shutdownNow();
            configs.delete(a.id()); configs.delete(b.id());
        }
    }
    @Test void authenticatedContractRequestRejectsReversedDates() throws Exception {
        String token = "park-" + java.util.UUID.randomUUID();
        sessions.saveAdminSession(token, new AuthUser("测试", "super", first));
        auth.changePassword(token,new com.medicalvalley.server.modules.settlement.SettlementPasswordUpdateRequest("Test123456-Strong","Contract synthetic changed passphrase"));
        token=auth.login(new com.medicalvalley.server.modules.auth.LoginRequest(park.getAdmin(first).account(),"Contract synthetic changed passphrase")).token();
        String contractNo = "REVIEW-" + java.util.UUID.randomUUID().toString().substring(0, 8);
        var response = mvc.perform(post("/api/contracts").header("Authorization", "Bearer " + token)
            .contentType("application/json").content("{\"contractNo\":\"" + contractNo + "\",\"enterpriseId\":1,\"contractType\":\"lease\",\"signingDate\":\"2026-10-13\",\"expireDate\":\"2026-01-01\",\"status\":\"active\",\"amount\":100}"))
            .andReturn().getResponse();
        assertEquals(400, response.getStatus());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM mv_contract WHERE contract_no=?", Integer.class, contractNo));
    }
}
