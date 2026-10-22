package com.medicalvalley.server.service;

import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.repair.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;

/** 真MySQL锁交错；超大阈值只选中本测试的2000年合成工单，不改其他种子。 */
@SpringBootTest(properties="app.ai.enabled=false")
@EnabledIfEnvironmentVariable(named="REPAIR_DB_TEST",matches="true")
@EnabledIfEnvironmentVariable(named="DB_URL",matches="jdbc:mysql://127\\.0\\.0\\.1:[0-9]+/medical_valley_review_.*")
class RepairTimeoutConcurrencyTest {
    static final int HOURS=200_000;
    @Autowired RepairService repairs;
    @Autowired ParkQueryMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactions;
    final List<Long> ids=new ArrayList<>();
    @AfterEach void cleanup() { for(long id:ids) mapper.deleteRepair(id); }
    RepairItem create() {
        var row=repairs.createRepair(new RepairUpsertRequest(null,null,"ac","并发合成工单","测试","13800000000","2000-01-01 00:00","pending",null,0));
        ids.add(row.id());
        // 人工保存会规范化到分钟，确保次索引键实际改变，重现原PRIMARY/submit_time反向锁序。
        jdbc.update("UPDATE mv_repair_order SET submit_time='2000-01-01 00:00:30' WHERE id=?",row.id());
        return mapper.getRepair(row.id());
    }
    RepairUpsertRequest complete(RepairItem row) {
        return new RepairUpsertRequest(null,null,row.type(),row.content(),row.reporter(),row.phone(),row.submitTime(),"completed","测试处理人",100,row.revision());
    }
    void assertConsistent(long id,String status,int events) {
        var h=repairs.getRepairHistory(id);
        assertEquals(status,h.repair().status());
        assertEquals(events,h.events().size());
        assertEquals(events-1,h.repair().revision());
        for(int i=0;i<events;i++) assertEquals(events-1-i,h.events().get(i).revision());
        assertEquals(status,h.events().getFirst().status());
    }

    @Test void primaryLockHolderCanCompleteWhileTimeoutScannerWaitsWithoutSecondaryIndexCycle() throws Exception {
        var row=create(); var pool=Executors.newSingleThreadExecutor();
        try {
            final Future<?>[] scan=new Future<?>[1];
            new TransactionTemplate(transactions).executeWithoutResult(status -> {
                mapper.lockRepair(row.id());
                scan[0]=pool.submit(() -> repairs.timeoutRepairOrders(HOURS));
                awaitPrimaryWait(scan[0]);
                repairs.updateRepair(row.id(),complete(row));
            });
            assertEquals(0,scan[0].get(10,TimeUnit.SECONDS));
            assertConsistent(row.id(),"completed",2);
            var completedAt=repairs.getRepairHistory(row.id()).timing().completedAt();
            assertNotNull(completedAt);
            assertEquals(0,repairs.timeoutRepairOrders(HOURS));
            assertEquals(completedAt,repairs.getRepairHistory(row.id()).timing().completedAt());
            assertConsistent(row.id(),"completed",2);
        } finally { pool.shutdownNow(); assertTrue(pool.awaitTermination(10,TimeUnit.SECONDS)); }
    }

    void awaitPrimaryWait(Future<?> blocked) {
        long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(8);
        while(System.nanoTime()<end) {
            // 查询真实等待关系，不以固定延迟假定另一个事务已经取得扫描锁。
            long waits=jdbc.queryForObject("""
                SELECT COUNT(*) FROM performance_schema.data_lock_waits w
                JOIN performance_schema.data_locks r ON r.ENGINE_LOCK_ID=w.REQUESTING_ENGINE_LOCK_ID
                WHERE r.OBJECT_SCHEMA=DATABASE() AND r.OBJECT_NAME='mv_repair_order' AND r.INDEX_NAME='PRIMARY'
                """,Long.class);
            if(waits>0) return;
            if(blocked.isDone()) fail("预期阻塞的工单操作提前结束");
            java.util.concurrent.locks.LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(5));
        }
        fail("未观察到工单PRIMARY锁等待");
    }

    @Test void committedTimeoutMakesWaitingManualRevisionStaleAndRetryCompletes() throws Exception {
        var row=create();var pool=Executors.newSingleThreadExecutor();
        final Future<?>[] manual=new Future<?>[1];
        try {
            new TransactionTemplate(transactions).executeWithoutResult(status -> {
                assertEquals(1,repairs.timeoutRepairOrders(HOURS));
                manual[0]=pool.submit(()->repairs.updateRepair(row.id(),complete(row)));
                awaitPrimaryWait(manual[0]);
            });
            var error=assertThrows(ExecutionException.class,()->manual[0].get(10,TimeUnit.SECONDS));
            assertInstanceOf(com.medicalvalley.server.common.ResourceConflictException.class,error.getCause());
            assertConsistent(row.id(),"timeout",2);
            repairs.updateRepair(row.id(),complete(mapper.getRepair(row.id())));
            assertEquals(0,repairs.timeoutRepairOrders(HOURS));
            assertConsistent(row.id(),"completed",3);
            assertEquals("timeout",repairs.getRepairHistory(row.id()).events().getFirst().fromStatus());
        } finally {pool.shutdownNow();assertTrue(pool.awaitTermination(10,TimeUnit.SECONDS));}
    }

    @Test void concurrentSchedulersWriteExactlyOneTimeoutEventPerOrder() throws Exception {
        var a=create();var b=create();var start=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> run=()->{assertTrue(start.await(10,TimeUnit.SECONDS));return repairs.timeoutRepairOrders(HOURS);};
            var one=pool.submit(run);var two=pool.submit(run);start.countDown();
            assertEquals(2,one.get(10,TimeUnit.SECONDS)+two.get(10,TimeUnit.SECONDS));
            for(var row:List.of(a,b)) {
                assertConsistent(row.id(),"timeout",2);
                assertEquals("pending",repairs.getRepairHistory(row.id()).events().getFirst().fromStatus());
            }
        } finally { start.countDown();pool.shutdownNow();assertTrue(pool.awaitTermination(10,TimeUnit.SECONDS)); }
    }

    @Test void timeoutEventFailureRollsBackAllOrdersAndRevisionsInBatch() {
        var first=create();var second=create();
        jdbc.update("INSERT INTO mv_repair_event(repair_id,revision,action,status,progress) VALUES(?,1,'updated','pending',0)",second.id());
        assertThrows(RuntimeException.class,()->repairs.timeoutRepairOrders(HOURS));
        assertConsistent(first.id(),"pending",1);
        assertEquals(0,mapper.getRepair(second.id()).revision());
        assertEquals("pending",mapper.getRepair(second.id()).status());
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM mv_repair_event WHERE repair_id IN (?,?) AND action='timeout'",Integer.class,first.id(),second.id()));
        jdbc.update("DELETE FROM mv_repair_event WHERE repair_id=? AND revision=1",second.id());
        assertEquals(2,repairs.timeoutRepairOrders(HOURS));
        assertConsistent(first.id(),"timeout",2);assertConsistent(second.id(),"timeout",2);
    }
}
