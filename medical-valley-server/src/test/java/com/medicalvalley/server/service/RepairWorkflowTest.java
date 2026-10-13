package com.medicalvalley.server.service;

import com.medicalvalley.server.common.ResourceConflictException;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.repair.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RepairWorkflowTest {
    private RepairUpsertRequest request(String status,String handler,int progress,long revision) {
        return new RepairUpsertRequest(null,null,"ac","故障","测试","13800000000","2026-10-13 10:00",status,handler,progress,revision);
    }
    private ParkQueryMapper mapper(String status,long revision) {
        var mapper=mock(ParkQueryMapper.class);
        when(mapper.lockRepair(1)).thenReturn(new RepairItem(1,"BX1","ac","故障","测试","13800000000","2026-10-13 10:00",status,"处理人",0,revision));
        return mapper;
    }
    @Test void staleRevisionCannotWriteAfterSchedulerOrAnotherOperator() {
        var mapper=mapper("timeout",2); var service=new RepairService(mapper);
        assertThrows(ResourceConflictException.class,()->service.updateRepair(1,request("completed","处理人",100,1)));
        verify(mapper,never()).updateRepair(anyLong(),anyString(),anyString(),anyString(),anyString(),anyString(),anyString(),any(),anyInt());
    }
    @Test void completedCannotReopenAndTimeoutCannotBeManuallyIntroduced() {
        assertThrows(IllegalArgumentException.class,()->new RepairService(mapper("completed",0)).updateRepair(1,request("processing","处理人",50,0)));
        assertThrows(IllegalArgumentException.class,()->new RepairService(mapper("processing",0)).updateRepair(1,request("timeout","处理人",50,0)));
        assertThrows(IllegalArgumentException.class,()->new RepairService(mapper("processing",0)).updateRepair(1,request("pending","处理人",0,0)));
    }
    @Test void handlerProgressAndImmutableSubmissionTimeAreEnforced() {
        var service=new RepairService(mapper("pending",0));
        assertThrows(IllegalArgumentException.class,()->service.updateRepair(1,request("processing","",10,0)));
        assertThrows(IllegalArgumentException.class,()->service.updateRepair(1,request("processing","处理人",100,0)));
        assertThrows(IllegalArgumentException.class,()->service.updateRepair(1,request("completed","处理人",90,0)));
        assertThrows(IllegalArgumentException.class,()->service.updateRepair(1,request("pending",null,10,0)));
        var changed=new RepairUpsertRequest(null,null,"ac","故障","测试","13800000000","2026-10-14 10:00","pending",null,0,0L);
        assertThrows(IllegalArgumentException.class,()->service.updateRepair(1,changed));
    }
    @Test void allowedCompletionAndTimeoutRecoveryWriteOnceWithNormalizedValues() {
        var mapper=mapper("timeout",3);var service=new RepairService(mapper);
        service.updateRepair(1,request("processing","处理人",30,3));
        verify(mapper).updateRepair(1,"ac","故障","测试","13800000000","2026-10-13 10:00","processing","处理人",30);
        var complete=mapper("pending",0);
        new RepairService(complete).updateRepair(1,request("completed","处理人",100,0));
        verify(complete).updateRepair(1,"ac","故障","测试","13800000000","2026-10-13 10:00","completed","处理人",100);
    }
    @Test void newWorkMustStartPendingAndContentMustFitStoredColumns() {
        var service=new RepairService(mock(ParkQueryMapper.class));
        assertThrows(IllegalArgumentException.class,()->service.createRepair(request("completed","处理人",100,0)));
        assertThrows(IllegalArgumentException.class,()->service.createRepair(request("pending",null,10,0)));
        var longContent=new RepairUpsertRequest(null,null,"ac","x".repeat(256),"测试","13800000000","2026-10-13 10:00","pending",null,0);
        assertThrows(IllegalArgumentException.class,()->service.createRepair(longContent));
    }
}
