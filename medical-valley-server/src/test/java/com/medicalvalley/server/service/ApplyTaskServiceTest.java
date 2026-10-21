package com.medicalvalley.server.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medicalvalley.server.mapper.*;
import com.medicalvalley.server.modules.settlement.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ApplyTaskServiceTest {
    SettlementService settlement=mock(SettlementService.class);
    ParkQueryMapper users=mock(ParkQueryMapper.class);
    ApplyTaskMapper mapper=mock(ApplyTaskMapper.class);
    ApplyTaskService service=new ApplyTaskService(settlement,users,mapper,new ObjectMapper(),new ApplyMaterialRecognition());
    @BeforeEach void setup() {
        when(settlement.getCurrentUser("session")).thenReturn(new SettlementAuthUser("test","测试企业",1L));
        when(users.lockEnterpriseUser(1)).thenReturn(new EnterpriseUserItem(1L,"test","unused","测试企业",null,"测试","13800000000","pending",null,null,false));
    }
    ApplyTaskMapper.Row row(String status,int revision) {
        return new ApplyTaskMapper.Row("task",1,status,revision,"{\"enterpriseName\":\"测试企业\",\"contactName\":\"测试\",\"contactPhone\":\"13800000000\"}",status.equals("submitted")?42L:null,status.equals("submitted")?"SQ42":null);
    }
    void noSubmission() { verify(settlement,never()).submitApply(anyString(),any()); verify(mapper,never()).attach(anyString(),anyLong(),anyLong()); }
    @Test void guessedIdCannotSubmitAnotherOwnersTask() {
        assertThrows(IllegalArgumentException.class,()->service.submit("session","another",new ApplyTaskItem.SubmitRequest(0,true)));
        verify(mapper).lock("another",1L); noSubmission();
    }
    @Test void staleRevisionCannotSubmit() {
        when(mapper.lock("task",1L)).thenReturn(row("editing",2));
        assertThrows(IllegalArgumentException.class,()->service.submit("session","task",new ApplyTaskItem.SubmitRequest(1,true))); noSubmission();
    }
    @Test void confirmationRequired() {
        when(mapper.lock("task",1L)).thenReturn(row("editing",0));
        assertThrows(IllegalArgumentException.class,()->service.submit("session","task",new ApplyTaskItem.SubmitRequest(0,false))); noSubmission();
    }
    @Test void retryDoesNotDuplicateApplicationOrMaterials() {
        when(mapper.lock("task",1L)).thenReturn(row("submitted",1));
        assertEquals(42L,service.submit("session","task",new ApplyTaskItem.SubmitRequest(0,true)).applyId()); noSubmission();
    }
    @Test void submissionCopiesMaterialsAndMarksTask() {
        when(mapper.lock("task",1L)).thenReturn(row("editing",0),row("submitted",1));
        when(settlement.submitApply(eq("session"),any())).thenReturn(new SettlementApplySubmitResponse(42L,"SQ42"));
        assertEquals("submitted",service.submit("session","task",new ApplyTaskItem.SubmitRequest(0,true)).status());
        var order=inOrder(users,mapper,settlement);
        order.verify(users).lockEnterpriseUser(1L); order.verify(mapper).lock("task",1L);
        order.verify(settlement).submitApply(eq("session"),any()); order.verify(mapper).attach("task",42L,1L);
        order.verify(mapper).submitted("task",42L,"SQ42");
    }
    @Test void rejectedSubmissionCannotMarkSuccess() {
        when(mapper.lock("task",1L)).thenReturn(row("editing",0));
        when(settlement.submitApply(anyString(),any())).thenThrow(new IllegalArgumentException("已有待审核申请"));
        assertThrows(IllegalArgumentException.class,()->service.submit("session","task",new ApplyTaskItem.SubmitRequest(0,true)));
        verify(mapper,never()).attach(anyString(),anyLong(),anyLong()); verify(mapper,never()).submitted(anyString(),anyLong(),anyString());
    }
    @Test void deleteOnlyOwnedEditingTaskAndAttachments() {
        when(mapper.lock("task",1L)).thenReturn(row("editing",3));
        service.deleteDraft("session","task",3);
        var order=inOrder(users,mapper);
        order.verify(users).lockEnterpriseUser(1L);
        order.verify(mapper).lock("task",1L);
        order.verify(mapper).deleteMaterials("task");
        order.verify(mapper).deleteDraft("task",1L);
    }
    @Test void deletionRejectsSubmittedTask() {
        when(mapper.lock("task",1L)).thenReturn(row("submitted",3));
        assertThrows(IllegalArgumentException.class,()->service.deleteDraft("session","task",3));
        verify(mapper,never()).deleteMaterials(anyString());
        verify(mapper,never()).deleteDraft(anyString(),anyLong());
    }
    @Test void deletionRejectsStaleRevision() {
        when(mapper.lock("task",1L)).thenReturn(row("editing",3));
        assertThrows(IllegalArgumentException.class,()->service.deleteDraft("session","task",2));
        verify(mapper,never()).deleteMaterials(anyString());
    }
    @Test void deletionRejectsAnotherAccountsTask() {
        assertThrows(IllegalArgumentException.class,()->service.deleteDraft("session","other",0));
        verify(mapper).lock("other",1L);
        verify(mapper,never()).deleteMaterials(anyString());
    }

}
