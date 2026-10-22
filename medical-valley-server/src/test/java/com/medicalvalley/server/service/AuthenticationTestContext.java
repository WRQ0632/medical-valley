package com.medicalvalley.server.service;

import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.security.UserContext;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.*;

/** 仅合成集成测试：显式操作者及每测试独立来源，避免跨测试共享生产窗口。 */
final class AuthenticationTestContext {
    private static final AtomicInteger next=new AtomicInteger();
    static void open() {
        UserContext.setCurrentUser(new AuthUser("合成测试操作者","super",1L));
        int id=next.incrementAndGet(); var request=new MockHttpServletRequest();
        request.setRemoteAddr("198.18."+(id/250)+"."+(id%250+1));
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }
    static void close() { UserContext.clear();RequestContextHolder.resetRequestAttributes(); }
}
