package com.medicalvalley.server.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medicalvalley.server.common.GlobalExceptionHandler;
import com.medicalvalley.server.controller.SettlementRepairController;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.settlement.EnterpriseUserItem;
import com.medicalvalley.server.modules.settlement.SettlementAuthUser;
import com.medicalvalley.server.service.SettlementService;
import com.medicalvalley.server.service.session.SessionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

class AuthInterceptorTest {
    @AfterEach void clearContext() { UserContext.clear(); }
    private void check(String accountStatus, boolean hasSession, int expectedStatus) throws Exception {
        var mapper = mock(ParkQueryMapper.class);
        var sessions = mock(SessionService.class);
        if (hasSession) when(sessions.getSettlementUser("test")).thenReturn(new SettlementAuthUser("test", "企业", 9L));
        if (accountStatus != null) when(mapper.getEnterpriseUserById(9L)).thenReturn(
            new EnterpriseUserItem(9L, "test", "", "企业", null, "测试", "13800000000", accountStatus, null, "", false));
        var service = new SettlementService(mapper, null, null, null, null, sessions);
        var mvc = MockMvcBuilders.standaloneSetup(new SettlementRepairController(service))
            .addInterceptors(new AuthInterceptor(null, service, new ObjectMapper()))
            .setControllerAdvice(new GlobalExceptionHandler()).build();
        // 无效请求体只有在认证放行并到达控制器后才会返回 400。
        var result = mvc.perform(post("/api/settlement/repairs/submit").header("Authorization", "Bearer test")
            .contentType("application/json").content("{}"))
            .andExpect(status().is(expectedStatus));
        if ("disabled".equals(accountStatus)) {
            result.andExpect(jsonPath("$.code").value("SETTLEMENT_ACCOUNT_DISABLED"));
            var actual = new ObjectMapper().readTree(result.andReturn().getResponse().getContentAsString());
            var expected = new ObjectMapper().valueToTree(new GlobalExceptionHandler()
                .handleSettlementAccountDisabled(new com.medicalvalley.server.service.SettlementAccountDisabledException()));
            org.junit.jupiter.api.Assertions.assertEquals(expected, actual);
        } else {
            result.andExpect(jsonPath("$.code").doesNotExist());
        }
        verify(mapper, never()).lockEnterpriseUser(anyLong());
        if (hasSession && (accountStatus == null || "disabled".equals(accountStatus))) {
            verify(sessions).removeSettlementSession("test");
        }
    }

    @Test void disabledAccountIsForbiddenBeforeSubmission() throws Exception { check("disabled", true, 403); }
    @Test void deletedAccountIsUnauthorized() throws Exception { check(null, true, 401); }
    @Test void expiredSessionIsUnauthorized() throws Exception { check(null, false, 401); }
    @Test void unverifiedPendingAccountCanReachSubmissionValidation() throws Exception { check("pending", true, 400); }
    @Test void activeAccountCanReachSubmissionValidation() throws Exception { check("active", true, 400); }

    @Test void ordinaryForbiddenDoesNotMasqueradeAsDisabledAccount() throws Exception {
        var service = mock(SettlementService.class);
        when(service.getCurrentUser("test")).thenThrow(new SecurityException("无权操作"));
        MockMvcBuilders.standaloneSetup(new SettlementRepairController(service))
            .addInterceptors(new AuthInterceptor(null, service, new ObjectMapper())).build()
            .perform(post("/api/settlement/repairs/submit").header("Authorization", "Bearer test")
                .contentType("application/json").content("{}"))
            .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").doesNotExist());
    }

    @Test void rejectedRequestDoesNotRetainPreviousThreadIdentity() throws Exception {
        var service = mock(SettlementService.class);
        when(service.getCurrentUser("test")).thenThrow(new IllegalArgumentException("会话已过期"));
        UserContext.setCurrentUser(new com.medicalvalley.server.modules.auth.AuthUser("旧身份", "super", 9L));
        MockMvcBuilders.standaloneSetup(new SettlementRepairController(service))
            .addInterceptors(new AuthInterceptor(null, service, new ObjectMapper())).build()
            .perform(post("/api/settlement/repairs/submit").header("Authorization", "Bearer test")
                .contentType("application/json").content("{}"))
            .andExpect(status().isUnauthorized());
        org.junit.jupiter.api.Assertions.assertNull(UserContext.getCurrentUser());
    }
}
