package com.medicalvalley.server.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.modules.settlement.SettlementAuthUser;
import com.medicalvalley.server.service.*;
import org.junit.jupiter.api.*;
import org.springframework.mock.web.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PasswordLifecycleGateTest {
    final AuthService park=mock(AuthService.class);
    final SettlementService settlement=mock(SettlementService.class);
    final AuthInterceptor gate=new AuthInterceptor(park,settlement,new ObjectMapper());
    @AfterEach void clear() {UserContext.clear();}
    boolean check(String method,String path,boolean enterprise,boolean required) throws Exception {
        when(park.requireCurrentUser("t")).thenReturn(new AuthUser("合成","super",1L,required));
        when(settlement.getCurrentUser("t")).thenReturn(new SettlementAuthUser("合成","企业",1L,required));
        var request=new MockHttpServletRequest(method,path);request.addHeader("Authorization","Bearer t");
        var response=new MockHttpServletResponse();boolean result=gate.preHandle(request,response,new Object());
        if(!result){assertEquals(403,response.getStatus());assertTrue(response.getContentAsString().contains("PASSWORD_CHANGE_REQUIRED"));assertNull(UserContext.getCurrentUser());}
        return result;
    }
    @Test void exactAllowlistOnlyForBothDomains() throws Exception {
        for(boolean enterprise:new boolean[]{false,true}) {
            String auth=enterprise?"/api/settlement/auth":"/api/auth";
            String password=enterprise?"/api/settlement/profile/password":"/api/auth/password";
            assertTrue(check("GET",auth+"/me",enterprise,true));
            assertTrue(check("POST",auth+"/logout",enterprise,true));
            assertTrue(check("PUT",password,enterprise,true));
            assertFalse(check("GET",password,enterprise,true));
            assertFalse(check("POST",auth+"/me",enterprise,true));
            assertFalse(check("GET",auth+"/future-business",enterprise,true));
            assertFalse(check("PUT",password+"/",enterprise,true));
            assertFalse(check("PUT",password+";bypass",enterprise,true));
        }
    }
    @Test void restrictedSuperCannotAccessBusinessButOrdinaryUsersStillCan() throws Exception {
        assertFalse(check("GET","/api/admins",false,true));
        assertFalse(check("GET","/api/settlement/profile",true,true));
        assertFalse(check("POST","/api/ai/chat",false,true));
        assertTrue(check("GET","/api/admins",false,false));
    }
    @Test void wrongDomainOrRevokedTokenIsUnauthorized() throws Exception {
        when(park.requireCurrentUser("t")).thenThrow(new IllegalArgumentException("expired"));
        var request=new MockHttpServletRequest("GET","/api/auth/me");request.addHeader("Authorization","Bearer t");
        var response=new MockHttpServletResponse();assertFalse(gate.preHandle(request,response,new Object()));assertEquals(401,response.getStatus());
    }
}
