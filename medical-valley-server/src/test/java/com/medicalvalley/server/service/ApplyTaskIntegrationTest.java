package com.medicalvalley.server.service;

import com.medicalvalley.server.mapper.ApplyTaskMapper;
import com.medicalvalley.server.modules.settlement.*;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 必须显式隔离库门禁；并发与事务真实性不能由 Mockito 单测替代。 */
@SpringBootTest(properties="app.ai.enabled=false")
@org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named="APPLY_TASK_DB_TEST",matches="true")
@EnabledIfEnvironmentVariable(named="DB_URL",matches="jdbc:mysql://127\\.0\\.0\\.1:[0-9]+/medical_valley_review_.*")
class ApplyTaskIntegrationTest {
    @Autowired org.springframework.test.web.servlet.MockMvc mvc;
    @Autowired org.springframework.transaction.PlatformTransactionManager transactions;
    @Autowired ApplyTaskService tasks;
    @Autowired ApplyMaterialService applyMaterials;
    @Autowired SettlementService settlement;
    @Autowired JdbcTemplate jdbc;
    @MockitoSpyBean ApplyTaskMapper mapper;
    String token;
    @BeforeEach void register() {
        AuthenticationTestContext.open();
        token=settlement.register(new SettlementRegisterRequest(UUID.randomUUID().toString(),"Test123456-Strong","任务测试企业","测试","13800000000")).token();
    }
    MockMultipartFile file() { return new MockMultipartFile("file","test.png","image/png",new byte[]{(byte)137,80,78,71}); }
    @AfterEach void clearAuthContext() { AuthenticationTestContext.close(); }
    @Test void restoreIsolationAndStaleSave() throws Exception {
        var task=tasks.create(token);
        task=tasks.upload(token,task.id(),task.revision(),"business_license",file());
        assertEquals(1,tasks.latest(token).materials().size());
        assertArrayEquals(file().getBytes(),tasks.download(token,task.id(),task.materials().getFirst().id()).content());
        var other=settlement.register(new SettlementRegisterRequest(UUID.randomUUID().toString(),"Test123456-Strong","任务测试企业","测试","13800000000")).token();
        String id=task.id();
        assertNull(tasks.latest(other));
        long materialId=task.materials().getFirst().id();
        assertThrows(IllegalArgumentException.class,()->tasks.download(other,id,materialId));
        assertThrows(IllegalArgumentException.class,()->tasks.remove(other,id,1,1));
        assertThrows(IllegalArgumentException.class,()->tasks.save(token,id,new ApplyTaskItem.SaveRequest(0,new SettlementApplyRequest("公司","测试","13800000000",null,null,null,null))));
    }
    @Test void concurrentSubmitCreatesOneApplicationAndOneMaterialCopy() throws Exception {
        var draft=tasks.create(token);
        var task=tasks.upload(token,draft.id(),draft.revision(),"business_license",file());
        var start=new CountDownLatch(1); var pool=Executors.newFixedThreadPool(2);
        Callable<ApplyTaskItem> submit=()->{ assertTrue(start.await(5,TimeUnit.SECONDS)); return tasks.submit(token,task.id(),new ApplyTaskItem.SubmitRequest(task.revision(),true)); };
        try {
            var a=pool.submit(submit); var b=pool.submit(submit); start.countDown();
            var first=a.get(15,TimeUnit.SECONDS); var second=b.get(15,TimeUnit.SECONDS);
            assertEquals(first.applyId(),second.applyId());
            assertEquals(1,settlement.listApplies(token,1,20).total());
            assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM mv_apply_material WHERE apply_id=?",Integer.class,first.applyId()));
        } finally { pool.shutdownNow(); }
    }
    @Test void concurrentUploadsCannotExceedFiveFiles() throws Exception {
        var current=tasks.create(token);
        for(int i=0;i<4;i++) current=tasks.upload(token,current.id(),current.revision(),"other",file());
        var task=current; var start=new CountDownLatch(1); var pool=Executors.newFixedThreadPool(2);
        Callable<Boolean> upload=()->{ assertTrue(start.await(5,TimeUnit.SECONDS)); try { tasks.upload(token,task.id(),task.revision(),"other",file()); return true; } catch(IllegalArgumentException e) { return false; } };
        try {
            var a=pool.submit(upload); var b=pool.submit(upload); start.countDown();
            assertEquals(1,(a.get(15,TimeUnit.SECONDS)?1:0)+(b.get(15,TimeUnit.SECONDS)?1:0));
            assertEquals(5,tasks.latest(token).materials().size());
        } finally { pool.shutdownNow(); }
    }
    @Test void concurrentFormalApplicationUploadsCannotExceedFiveFiles() throws Exception {
        long applyId=settlement.submitApply(token,
            new SettlementApplyRequest("材料并发测试企业","测试","13800000000",null,null,null,null)).applyId();
        for(int i=0;i<4;i++) applyMaterials.upload(token,applyId,file());
        var start=new CountDownLatch(1); var pool=Executors.newFixedThreadPool(2);
        Callable<Boolean> upload=()->{ assertTrue(start.await(5,TimeUnit.SECONDS)); try { applyMaterials.upload(token,applyId,file()); return true; } catch(IllegalArgumentException e) { return false; } };
        try {
            var a=pool.submit(upload); var b=pool.submit(upload); start.countDown();
            assertEquals(1,(a.get(15,TimeUnit.SECONDS)?1:0)+(b.get(15,TimeUnit.SECONDS)?1:0));
            assertEquals(5,applyMaterials.list(token,applyId).size());
        } finally { pool.shutdownNow(); }
    }
    @Test void httpUploadDownloadAndConfirmedSubmission() throws Exception {
        var task=tasks.create(token);
        String base="/api/settlement/apply/tasks/"+task.id();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart(base+"/materials")
            .file(file()).param("expectedRevision","0").param("category","business_license")
            .header("Authorization","Bearer "+token))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.data.materials[0].recognitionStatus").value("manual_required"));
        var saved=tasks.latest(token);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(base+"/materials/"+saved.materials().getFirst().id()+"/download")
            .header("Authorization","Bearer "+token))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().bytes(file().getBytes()));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(base+"/submit")
            .header("Authorization","Bearer "+token).contentType("application/json").content("{\"expectedRevision\":1,\"confirmed\":true}"))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.data.status").value("submitted"));
    }
    @Test void attachmentFailureRollsBackApplicationAndAccountBinding() {
        var task=tasks.create(token);
        doThrow(new IllegalStateException("simulated attachment failure")).when(mapper).attach(eq(task.id()),anyLong(),anyLong());
        assertThrows(IllegalStateException.class,()->tasks.submit(token,task.id(),new ApplyTaskItem.SubmitRequest(task.revision(),true)));
        assertEquals(0,settlement.listApplies(token,1,20).total());
        assertEquals("editing",tasks.latest(token).status());
    }
    @Test void deleteDraftViaHttpRemovesAttachmentsAndDoesNotReappear() throws Exception {
        var initial=tasks.create(token);
        var task=tasks.upload(token,initial.id(),initial.revision(),"other",file());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/settlement/apply/tasks/"+task.id())
            .param("expectedRevision",String.valueOf(task.revision())).header("Authorization","Bearer "+token))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        assertNull(tasks.latest(token));
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM mv_apply_task_material WHERE task_id=?",Integer.class,task.id()));
        assertEquals(0,settlement.listApplies(token,1,20).total());
    }
    @Test void deletionFailureRollsBackAttachmentRemoval() throws Exception {
        var initial=tasks.create(token);
        var task=tasks.upload(token,initial.id(),initial.revision(),"other",file());
        doThrow(new IllegalStateException("simulated delete failure")).when(mapper).deleteDraft(task.id(),settlement.getCurrentUser(token).enterpriseUserId());
        assertThrows(IllegalStateException.class,()->tasks.deleteDraft(token,task.id(),task.revision()));
        assertEquals(1,tasks.latest(token).materials().size());
    }
    @Test void concurrentDeletionAndSubmissionCannotDeleteSubmittedApplication() throws Exception {
        var task=tasks.create(token);
        var start=new CountDownLatch(1); var pool=Executors.newFixedThreadPool(2);
        try {
            var deletion=pool.submit(()->{
                assertTrue(start.await(5,TimeUnit.SECONDS));
                try { tasks.deleteDraft(token,task.id(),task.revision()); return true; }
                catch(IllegalArgumentException rejected) { return false; }
            });
            var submission=pool.submit(()->{
                assertTrue(start.await(5,TimeUnit.SECONDS));
                try { tasks.submit(token,task.id(),new ApplyTaskItem.SubmitRequest(task.revision(),true)); return true; }
                catch(IllegalArgumentException rejected) { return false; }
            });
            start.countDown();
            boolean deleted=deletion.get(15,TimeUnit.SECONDS),submitted=submission.get(15,TimeUnit.SECONDS);
            assertNotEquals(deleted,submitted);
            assertEquals(submitted?1:0,settlement.listApplies(token,1,20).total());
            if(submitted) {
                var result=tasks.latest(token);
                assertEquals("submitted",result.status());
                assertThrows(IllegalArgumentException.class,()->tasks.deleteDraft(token,result.id(),result.revision()));
            } else assertNull(tasks.latest(token));
        } finally { pool.shutdownNow(); }
    }

    @Test void oldSnapshotCannotRestoreDeletedDraftWhenStartingAgain() throws Exception {
        var task=tasks.create(token);
        var snapshot=new CountDownLatch(1); var resume=new CountDownLatch(1);
        var pool=Executors.newSingleThreadExecutor();
        try {
            var future=pool.submit(()->new org.springframework.transaction.support.TransactionTemplate(transactions).execute(status->{
                assertEquals(task.id(),jdbc.queryForObject("SELECT id FROM mv_apply_task WHERE id=?",String.class,task.id()));
                snapshot.countDown();
                try { assertTrue(resume.await(10,TimeUnit.SECONDS)); }
                catch(InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException(e); }
                return tasks.create(token);
            }));
            assertTrue(snapshot.await(10,TimeUnit.SECONDS));
            tasks.deleteDraft(token,task.id(),task.revision());
            resume.countDown();
            var next=future.get(15,TimeUnit.SECONDS);
            assertNotEquals(task.id(),next.id());
            assertEquals(next.id(),tasks.latest(token).id());
        } finally { resume.countDown(); pool.shutdownNow(); }
    }

}
