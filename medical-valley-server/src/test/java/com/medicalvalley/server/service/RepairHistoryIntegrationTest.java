package com.medicalvalley.server.service;

import com.medicalvalley.server.common.ResourceConflictException;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.repair.*;
import com.medicalvalley.server.modules.settlement.*;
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

@SpringBootTest(properties="app.ai.enabled=false")
@org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named="REPAIR_DB_TEST",matches="true")
class RepairHistoryIntegrationTest {
    @Autowired org.springframework.test.web.servlet.MockMvc mvc;
    @Autowired com.medicalvalley.server.service.session.SessionService sessions;
    @Autowired AdminService admins;
    @Autowired AuthService auth;
    @Autowired RepairService repairs;
    @Autowired SettlementService settlement;
    @Autowired ParkQueryMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactions;

    final java.util.List<Long> orderIds=new java.util.ArrayList<>();
    final java.util.List<Long> userIds=new java.util.ArrayList<>();
    final java.util.List<Long> adminIds=new java.util.ArrayList<>();
    @AfterEach void cleanup() {
        AuthenticationTestContext.close();
        for(long id:orderIds) mapper.deleteRepair(id);
        for(long id:userIds) {
            jdbc.update("DELETE FROM mv_repair_submission WHERE user_type='settlement' AND user_id=?",id);
            jdbc.update("DELETE FROM mv_session WHERE user_type='settlement' AND user_id=?",id);
            jdbc.update("DELETE FROM mv_enterprise_user WHERE id=?",id);
        }
        for(long id:adminIds) {
            jdbc.update("DELETE FROM mv_session WHERE user_type='park' AND user_id=?",id);
            jdbc.update("DELETE FROM mv_admin_user WHERE id=?",id);
        }
    }
    RepairUpsertRequest request(RepairItem row,String status,String handler,int progress) {
        return new RepairUpsertRequest(null,null,row.type(),row.content(),row.reporter(),row.phone(),row.submitTime(),status,handler,progress,row.revision());
    }
    RepairItem create() {
        var row=repairs.createRepair(new RepairUpsertRequest(null,null,"ac","合成报修","测试","13800000000","2026-10-21 10:00","pending",null,0));
        orderIds.add(row.id());return row;
    }
    @Test void httpHistoryRequiresManagementPermissionAndCorrectAuthenticationDomain() throws Exception {
        var row=create();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/repairs/"+row.id()+"/history"))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isUnauthorized());
        AuthenticationTestContext.open();
        var admin=admins.createAdmin(new com.medicalvalley.server.modules.admin.AdminUpsertRequest("rh_admin_"+UUID.randomUUID().toString().replace("-",""),"Test123456-Strong","测试管理员","property","测试","13800000000","enabled"));
        adminIds.add(admin.id());
        String token=UUID.randomUUID().toString();sessions.saveAdminSession(token,new com.medicalvalley.server.modules.auth.AuthUser("测试管理员","property",admin.id()));
        auth.changePassword(token,new SettlementPasswordUpdateRequest("Test123456-Strong","History synthetic changed passphrase"));
        token=auth.login(new com.medicalvalley.server.modules.auth.LoginRequest(admin.account(),"History synthetic changed passphrase")).token();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/repairs/"+row.id()+"/history").header("Authorization","Bearer "+token))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.data.repair.id").value(row.id()));
        jdbc.update("UPDATE mv_admin_user SET role_code='unknown' WHERE id=?",admin.id());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/repairs/"+row.id()+"/history").header("Authorization","Bearer "+token))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isForbidden());
        var user=settlement.register(new SettlementRegisterRequest("rh_http_"+UUID.randomUUID().toString().replace("-",""),"Test123456-Strong","企业","甲","13800000000"));
        userIds.add(user.user().enterpriseUserId());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/repairs/"+row.id()+"/history").header("Authorization","Bearer "+user.token()))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isUnauthorized());
        var owned=settlement.submitRepair(user.token(),new SettlementRepairRequest("ac","合成报修","测试","13800000000",UUID.randomUUID().toString()));
        orderIds.add(owned.id());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/settlement/repairs/"+owned.id()+"/history").header("Authorization","Bearer "+user.token()))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.data.events[0].action").value("created"));
    }
    @Test void transitionRecordsAreAtomicAndFirstTimesAreStable() {
        var row=create();var initial=repairs.getRepairHistory(row.id());
        assertNotNull(initial.timing().receivedAt());assertNull(initial.timing().firstProcessedAt());
        assertEquals("created",initial.events().getFirst().action());
        var processing=repairs.updateRepair(row.id(),request(row,"processing","甲",20));
        assertNotNull(repairs.getRepairHistory(row.id()).timing().firstProcessedAt());
        jdbc.update("UPDATE mv_repair_order SET first_processed_at=DATE_SUB(received_at,INTERVAL 1 SECOND) WHERE id=?",row.id());
        var first=repairs.getRepairHistory(row.id());
        var changed=repairs.updateRepair(row.id(),request(processing,"processing","乙",30));
        var completed=repairs.updateRepair(row.id(),request(changed,"completed","乙",100));
        var history=repairs.getRepairHistory(row.id());
        assertEquals(first.timing().firstProcessedAt(),history.timing().firstProcessedAt());
        assertNotNull(history.timing().completedAt());assertEquals(4,history.events().size());
        var last=history.events().getFirst();assertEquals("processing",last.fromStatus());assertEquals("completed",last.status());
        assertEquals("乙",last.handler());assertEquals(30,last.fromProgress());assertEquals(100,last.progress());
        assertEquals(completed.revision(),repairs.updateRepair(row.id(),request(completed,"completed","乙",100)).revision());
        assertEquals(4,repairs.getRepairHistory(row.id()).events().size());
        jdbc.update("UPDATE mv_repair_order SET completed_at='2026-10-21 11:00:00' WHERE id=?",row.id());
        repairs.updateRepair(row.id(),request(completed,"completed","丙",100));
        assertEquals("2026-10-21 11:00:00",repairs.getRepairHistory(row.id()).timing().completedAt());
        assertThrows(ResourceConflictException.class,()->repairs.updateRepair(row.id(),request(processing,"processing","甲",20)));
        mapper.deleteRepair(row.id());assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM mv_repair_event WHERE repair_id=?",Integer.class,row.id()));
    }
    @Test void legacyEditsAndDirectCompletionNeverInventAResponseTime() {
        var row=create();jdbc.update("UPDATE mv_repair_order SET received_at=NULL,status='processing',handler_name='甲',progress=20 WHERE id=?",row.id());
        jdbc.update("DELETE FROM mv_repair_event WHERE repair_id=?",row.id());
        var legacy=repairs.getRepairHistory(row.id());assertNull(legacy.timing().receivedAt());assertTrue(legacy.events().isEmpty());
        var edited=repairs.updateRepair(row.id(),request(mapper.getRepair(row.id()),"processing","乙",30));
        assertNull(repairs.getRepairHistory(row.id()).timing().firstProcessedAt());
        jdbc.update("UPDATE mv_repair_order SET status='completed',progress=100 WHERE id=?",row.id());
        repairs.updateRepair(row.id(),request(mapper.getRepair(row.id()),"completed","丙",100));
        assertNull(repairs.getRepairHistory(row.id()).timing().completedAt());
        var direct=create();repairs.updateRepair(direct.id(),request(direct,"completed","甲",100));
        assertNull(repairs.getRepairHistory(direct.id()).timing().firstProcessedAt());
        assertNotNull(repairs.getRepairHistory(direct.id()).timing().completedAt());
        assertNotNull(edited);
    }
    @Test void eventInsertFailureRollsBackStateRevisionAndTime() {
        var row=create();
        // 制造下一修订号的唯一键冲突，确保先更新工单后写轨迹失败时整体回滚。
        jdbc.update("INSERT INTO mv_repair_event(repair_id,revision,action,status,progress) VALUES(?,?,'updated','pending',0)",row.id(),row.revision()+1);
        assertThrows(RuntimeException.class,()->repairs.updateRepair(row.id(),request(row,"processing","甲",20)));
        assertEquals(row,mapper.getRepair(row.id()));assertNull(repairs.getRepairHistory(row.id()).timing().firstProcessedAt());
        assertThrows(IllegalStateException.class,()->new TransactionTemplate(transactions).execute(status->{
            var created=create();assertFalse(repairs.getRepairHistory(created.id()).events().isEmpty());throw new IllegalStateException("rollback");
        }));
    }
    @Test void racingUpdatesHaveExactlyOneWinnerAndOneEvent() throws Exception {
        var row=create();var pool=Executors.newFixedThreadPool(2);var start=new CountDownLatch(1);
        try {
            var tasks=new java.util.ArrayList<Future<Boolean>>();
            for(int i=0;i<2;i++) tasks.add(pool.submit(()->{ start.await();try { repairs.updateRepair(row.id(),request(row,"processing","甲",20));return true; } catch(ResourceConflictException expected){return false;} }));
            start.countDown();int successes=0;for(var task:tasks) if(task.get(10,TimeUnit.SECONDS)) successes++;
            assertEquals(1,successes);assertEquals(2,repairs.getRepairHistory(row.id()).events().size());
        } finally {pool.shutdownNow();}
    }
    @Test void schedulerAndManualCompletionRacePreservesTerminalStateAndEventRevisions() throws Exception {
        var row=create();jdbc.update("UPDATE mv_repair_order SET submit_time=DATE_SUB(NOW(),INTERVAL 72 HOUR) WHERE id=?",row.id());
        var current=mapper.getRepair(row.id());var start=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(2);
        try {
            var scheduler=pool.submit(()->{start.await();repairs.timeoutRepairOrders(48);return true;});
            var operator=pool.submit(()->{start.await();try {repairs.updateRepair(row.id(),request(current,"completed","甲",100));return true;} catch(ResourceConflictException expected){return false;}});
            start.countDown();scheduler.get(10,TimeUnit.SECONDS);boolean completed=operator.get(10,TimeUnit.SECONDS);
            if(!completed) repairs.updateRepair(row.id(),request(mapper.getRepair(row.id()),"completed","甲",100));
            repairs.timeoutRepairOrders(48);
            var history=repairs.getRepairHistory(row.id());assertEquals("completed",history.repair().status());
            assertEquals(history.repair().revision()+1,history.events().size());assertEquals("completed",history.events().getFirst().status());
        } finally {pool.shutdownNow();}
    }
    @Test void enterpriseHistoryUsesVerifiedIdOrUnboundOwnerNeverName() {
        var a=settlement.register(new SettlementRegisterRequest("rh_"+UUID.randomUUID().toString().replace("-",""),"Test123456-Strong","同名企业","甲","13800000000"));
        var b=settlement.register(new SettlementRegisterRequest("rh_"+UUID.randomUUID().toString().replace("-",""),"Test123456-Strong","同名企业","乙","13800000000"));
        userIds.add(a.user().enterpriseUserId());userIds.add(b.user().enterpriseUserId());
        var input=new SettlementRepairRequest("ac","合成报修","测试","13800000000",UUID.randomUUID().toString());
        var row=settlement.submitRepair(a.token(),input);
        orderIds.add(row.id());
        assertEquals(row.id(),settlement.getRepairHistory(a.token(),row.id()).repair().id());
        assertEquals(1,settlement.getRepairHistory(a.token(),row.id()).events().size());
        settlement.submitRepair(a.token(),input);assertEquals(1,repairs.getRepairHistory(row.id()).events().size());
        assertThrows(IllegalArgumentException.class,()->settlement.getRepairHistory(b.token(),row.id()));
        jdbc.update("UPDATE mv_repair_order SET enterprise_id=61 WHERE id=?",row.id());
        assertThrows(IllegalArgumentException.class,()->settlement.getRepairHistory(a.token(),row.id()));
        jdbc.update("UPDATE mv_enterprise_user SET enterprise_id=61,enterprise_verified=1 WHERE id=?",b.user().enterpriseUserId());
        assertEquals(row.id(),settlement.getRepairHistory(b.token(),row.id()).repair().id());
        jdbc.update("UPDATE mv_enterprise_user SET status='disabled' WHERE id=?",b.user().enterpriseUserId());
        assertThrows(SecurityException.class,()->settlement.getRepairHistory(b.token(),row.id()));
    }
    @Test void timingUsesWholeDatabaseSamplesAndExcludesUnknownOrNegativeDurations() {
        new TransactionTemplate(transactions).execute(status->{
            jdbc.update("UPDATE mv_repair_order SET received_at=NULL,first_processed_at=NULL,completed_at=NULL");
            var empty=repairs.getRepairStats().timing();assertEquals(0,empty.responseSampleCount());assertNull(empty.avgResponseMinutes());
            assertEquals(0,empty.completionSampleCount());assertNull(empty.avgCompletionMinutes());
            var a=create();var b=create();var invalid=create();
            jdbc.update("UPDATE mv_repair_order SET received_at='2026-10-21 10:00:00',first_processed_at='2026-10-21 10:10:00',completed_at='2026-10-21 11:00:00',status='completed' WHERE id=?",a.id());
            jdbc.update("UPDATE mv_repair_order SET received_at='2026-10-21 10:00:00',first_processed_at='2026-10-21 10:00:00',completed_at='2026-10-21 10:00:00',status='completed' WHERE id=?",b.id());
            jdbc.update("UPDATE mv_repair_order SET received_at='2026-10-21 10:00:00',first_processed_at='2026-10-21 09:00:00',completed_at='2026-10-21 09:00:00',status='completed' WHERE id=?",invalid.id());
            var stats=repairs.getRepairStats().timing();assertEquals(2,stats.responseSampleCount());assertEquals(5.0,stats.avgResponseMinutes());
            assertEquals(2,stats.completionSampleCount());assertEquals(30.0,stats.avgCompletionMinutes());
            status.setRollbackOnly();return null;
        });
    }
    @Test void timeoutCreatesOneEventAndHistoryIsCappedToLatestRevisions() {
        var row=create();jdbc.update("UPDATE mv_repair_order SET submit_time=DATE_SUB(NOW(),INTERVAL 72 HOUR) WHERE id=?",row.id());
        repairs.timeoutRepairOrders(48);repairs.timeoutRepairOrders(48);
        var history=repairs.getRepairHistory(row.id());assertEquals(2,history.events().size());
        assertEquals("timeout",history.events().getFirst().action());assertEquals("系统",history.events().getFirst().actor());
        for(int i=2;i<110;i++) jdbc.update("INSERT INTO mv_repair_event(repair_id,revision,action,status,progress) VALUES(?,?,'updated','timeout',0)",row.id(),i);
        history=repairs.getRepairHistory(row.id());assertEquals(100,history.events().size());assertEquals(109,history.events().getFirst().revision());assertEquals(10,history.events().getLast().revision());
    }
}
