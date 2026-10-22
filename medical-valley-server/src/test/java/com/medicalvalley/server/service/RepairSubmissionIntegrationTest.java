package com.medicalvalley.server.service;

import com.medicalvalley.server.common.ResourceConflictException;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.modules.admin.AdminUpsertRequest;
import com.medicalvalley.server.modules.repair.RepairUpsertRequest;
import com.medicalvalley.server.modules.settlement.*;
import com.medicalvalley.server.security.UserContext;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.UUID;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

/** 仅使用独立测试库；并发用例必须提交真实事务，不能被外层回滚事务掩盖。 */
@SpringBootTest(properties="app.ai.enabled=false")
@EnabledIfEnvironmentVariable(named="REPAIR_DB_TEST",matches="true")
class RepairSubmissionIntegrationTest {
    @Autowired SettlementService settlement;
    @Autowired RepairService repairs;
    @Autowired AdminService admins;
    @Autowired ParkQueryMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactions;
    @AfterEach void clear() { UserContext.clear(); }
    SettlementLoginResponse user() {
        return settlement.register(new SettlementRegisterRequest("repair_"+UUID.randomUUID().toString().replace("-",""),"Test123456-Strong","报修测试","测试","13800000000"));
    }
    SettlementRepairRequest request(String id,String content) { return new SettlementRepairRequest("ac",content,"测试","13800000000",id); }
    @BeforeEach void authContext() { AuthenticationTestContext.open(); }
    @AfterEach void clearAuthContext() { AuthenticationTestContext.close(); }
    @Test void concurrentRetriesCreateExactlyOneOrderAndSurviveNewTransactions() throws Exception {
        var user=user();String id=UUID.randomUUID().toString();var input=request(id,"并发提交");
        var pool=Executors.newFixedThreadPool(4);var start=new CountDownLatch(1);
        try {
            var calls=new java.util.ArrayList<Future<SettlementRepairItem>>();
            for(int i=0;i<4;i++) calls.add(pool.submit(()->{start.await();return settlement.submitRepair(user.token(),input);}));
            start.countDown();long repairId=calls.getFirst().get(10,TimeUnit.SECONDS).id();
            for(var call:calls) assertEquals(repairId,call.get(10,TimeUnit.SECONDS).id());
            assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM mv_repair_order WHERE owner_user_id=?",Integer.class,user.user().enterpriseUserId()));
            assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM mv_repair_submission WHERE user_type='settlement' AND user_id=?",Integer.class,user.user().enterpriseUserId()));
            assertEquals(repairId,settlement.submitRepair(user.token(),input).id());
            assertThrows(ResourceConflictException.class,()->settlement.submitRepair(user.token(),request(id,"不同内容")));
            mapper.deleteRepair(repairId);
            assertEquals(repairId,settlement.submitRepair(user.token(),input).id());
            assertNull(mapper.getRepair(repairId)); // 删除不能使重试重新建单。
        } finally {pool.shutdownNow();}
    }
    @Test void keyIsScopedByAccountAndDisabledAccountsCannotReplay() {
        var first=user();var second=user();String id=UUID.randomUUID().toString();
        var a=settlement.submitRepair(first.token(),request(id,"同一内容"));
        var b=settlement.submitRepair(second.token(),request(id,"同一内容"));assertNotEquals(a.id(),b.id());
        jdbc.update("UPDATE mv_enterprise_user SET status='disabled' WHERE id=?",first.user().enterpriseUserId());
        assertThrows(SecurityException.class,()->settlement.submitRepair(first.token(),request(id,"同一内容")));
    }
    @Test void transactionRollbackDoesNotLeaveAnOrderOrSuccessfulReceipt() {
        var user=user();String id=UUID.randomUUID().toString();
        assertThrows(IllegalStateException.class,()->new TransactionTemplate(transactions).execute(status->{
            settlement.submitRepair(user.token(),request(id,"回滚测试"));throw new IllegalStateException("模拟提交事务失败");
        }));
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM mv_repair_order WHERE owner_user_id=?",Integer.class,user.user().enterpriseUserId()));
        assertNull(mapper.repairSubmission("settlement",user.user().enterpriseUserId(),id));
        assertNotNull(settlement.submitRepair(user.token(),request(id,"回滚测试")));
    }
    @Test void schedulerChangesRevisionAndCompletionRemainsTerminal() {
        var user=user();var order=settlement.submitRepair(user.token(),request(UUID.randomUUID().toString(),"超时测试"));
        jdbc.update("UPDATE mv_repair_order SET submit_time=DATE_SUB(NOW(),INTERVAL 72 HOUR) WHERE id=?",order.id());
        var before=mapper.getRepair(order.id());repairs.timeoutRepairOrders(48);var timeout=mapper.getRepair(order.id());
        assertEquals("timeout",timeout.status());assertEquals(before.revision()+1,timeout.revision());
        var stale=new RepairUpsertRequest(null,null,"ac",timeout.content(),timeout.reporter(),timeout.phone(),timeout.submitTime(),"completed","处理人",100,before.revision());
        assertThrows(ResourceConflictException.class,()->repairs.updateRepair(order.id(),stale));
        var fresh=new RepairUpsertRequest(null,null,"ac",timeout.content(),timeout.reporter(),timeout.phone(),timeout.submitTime(),"completed","处理人",100,timeout.revision());
        var completed=repairs.updateRepair(order.id(),fresh);repairs.timeoutRepairOrders(48);
        assertEquals("completed",mapper.getRepair(order.id()).status());assertEquals(timeout.revision()+1,completed.revision());
        assertThrows(IllegalArgumentException.class,()->repairs.updateRepair(order.id(),new RepairUpsertRequest(null,null,"ac",timeout.content(),timeout.reporter(),timeout.phone(),timeout.submitTime(),"processing","处理人",10,completed.revision())));
    }
    @Test void managementAndEnterpriseNamespacesCannotCollideAndManagementRetryUsesSameOrder() {
        var user=user();String id=UUID.randomUUID().toString();var enterprise=settlement.submitRepair(user.token(),request(id,"域隔离"));
        var admin=admins.createAdmin(new AdminUpsertRequest("repair_admin_"+UUID.randomUUID().toString().replace("-",""),
            "Test123456-Strong","测试管理员","super","测试","13800000000","enabled"));
        try {
            UserContext.setCurrentUser(new AuthUser("管理员","super",admin.id()));
            var input=new RepairUpsertRequest(null,null,"ac","域隔离","测试","13800000000","2026-10-13 10:00","pending",null,0,0L,id);
            var managed=repairs.createManagedRepair(input);assertEquals(managed.id(),repairs.createManagedRepair(input).id());
            assertNotEquals(enterprise.id(),managed.id());
            assertNotNull(mapper.repairSubmission("park",admin.id(),id));
            assertThrows(ResourceConflictException.class,()->repairs.createManagedRepair(new RepairUpsertRequest(null,null,"ac","变更内容","测试","13800000000","2026-10-13 10:00","pending",null,0,0L,id)));
        } finally {
            UserContext.clear();
            jdbc.update("DELETE FROM mv_repair_submission WHERE user_type='park' AND user_id=?",admin.id());
            jdbc.update("DELETE FROM mv_admin_user WHERE id=?",admin.id());
        }
    }
}
