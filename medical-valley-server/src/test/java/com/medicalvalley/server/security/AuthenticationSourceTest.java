package com.medicalvalley.server.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.*;
import static org.junit.jupiter.api.Assertions.*;

class AuthenticationSourceTest {
    @Test void headersCannotChangePeerAndRequestContextIsNotStored() {
        var request=new MockHttpServletRequest(); request.setRemoteAddr("192.0.2.4");
        request.addHeader("Forwarded","for=203.0.113.9"); request.addHeader("X-Forwarded-For","203.0.113.9"); request.addHeader("X-Real-IP","203.0.113.9");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        try { assertEquals("192.0.2.4",new AuthenticationSource().current()); }
        finally { RequestContextHolder.resetRequestAttributes(); }
        assertEquals("internal",new AuthenticationSource().current());
    }
    @Test void ipRepresentationsAreCanonicalWithoutResolvingHostnames() {
        assertEquals(AuthenticationSource.canonical("::1"),AuthenticationSource.canonical("0:0:0:0:0:0:0:1"));
        assertEquals(AuthenticationSource.canonical("::ffff:192.0.2.4"),AuthenticationSource.canonical("192.0.2.4"));
        for(String invalid:new String[]{"attacker.invalid","deadbeef","abc","999.1.1.1","127.1"}) {
            assertEquals("unknown",AuthenticationSource.canonical(invalid));
        }
    }
}
