package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.GlobalExceptionHandler;
import com.medicalvalley.server.common.ResourceConflictException;
import com.medicalvalley.server.service.SettlementService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.mockito.Mockito.*;

class RepairRequestValidationTest {
    @Test void missingRequestIdAndInvalidPhoneAreRejectedBeforeSubmission() throws Exception {
        var service=mock(SettlementService.class);
        var mvc=MockMvcBuilders.standaloneSetup(new SettlementRepairController(service)).setControllerAdvice(new GlobalExceptionHandler()).build();
        mvc.perform(post("/api/settlement/repairs/submit").header("Authorization","Bearer test").contentType("application/json")
            .content("{\"repairType\":\"ac\",\"content\":\"故障\",\"reporter\":\"测试\",\"phone\":\"13800000000\"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/settlement/repairs/submit").header("Authorization","Bearer test").contentType("application/json")
            .content("{\"repairType\":\"ac\",\"content\":\"故障\",\"reporter\":\"测试\",\"phone\":\"invalid\",\"requestId\":\"11111111-1111-1111-1111-111111111111\"}")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
    @Test void sameIdDifferentPayloadReturnsConflictRatherThanInternalError() throws Exception {
        var service=mock(SettlementService.class);
        when(service.submitRepair(anyString(),any())).thenThrow(new ResourceConflictException("重复请求内容不同"));
        var mvc=MockMvcBuilders.standaloneSetup(new SettlementRepairController(service)).setControllerAdvice(new GlobalExceptionHandler()).build();
        mvc.perform(post("/api/settlement/repairs/submit").header("Authorization","Bearer test").contentType("application/json")
            .content("{\"repairType\":\"ac\",\"content\":\"故障\",\"reporter\":\"测试\",\"phone\":\"13800000000\",\"requestId\":\"11111111-1111-1111-1111-111111111111\"}")).andExpect(status().isConflict());
    }
}
