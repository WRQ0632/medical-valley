package com.medicalvalley.server.ai.service;

import com.medicalvalley.server.ai.config.AiTrafficProperties;
import java.util.ArrayList;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AiAdmissionLimiterTest {
    @Test void slidingWindowUsesAccountIdentityAndExactExpiry() {
        var settings=new AiTrafficProperties(); settings.setRequestsPerWindow(2);
        var now=new AtomicLong(); var limiter=new AiAdmissionLimiter(settings,now::get);
        limiter.acquire("park","1","first-client-session").close();
        now.set(1000); limiter.acquire("park","1","different-client-session").close();
        assertEquals(59,assertThrows(AiTrafficRejectedException.class,()->limiter.acquire("park","1","third-session")).retryAfterSeconds());
        limiter.acquire("settlement","1","enterprise-session").close();
        limiter.acquire("park","2","second-account").close();
        now.set(60000); limiter.acquire("park","1","fourth-session").close();
        assertEquals(1,assertThrows(AiTrafficRejectedException.class,()->limiter.acquire("park","1","fifth-session")).retryAfterSeconds());
        now.set(61000); limiter.acquire("park","1","fifth-session").close();
    }
    @Test void accountAndGlobalCapsAndDuplicateReleaseAreSafe() {
        var settings=new AiTrafficProperties(); settings.setGlobalConcurrency(2);
        var limiter=new AiAdmissionLimiter(settings,()->0L);
        var first=limiter.acquire("park","1","one"); var second=limiter.acquire("park","2","two");
        assertThrows(AiTrafficRejectedException.class,()->limiter.acquire("park","1","other"));
        assertThrows(AiTrafficRejectedException.class,()->limiter.acquire("park","3","three"));
        assertEquals(2,limiter.trackedAccounts());
        first.close(); first.close(); assertEquals(1,limiter.activeRequests());
        var replacement=limiter.acquire("park","1","one"); first.close(); assertEquals(2,limiter.activeRequests());
        replacement.close(); second.close(); assertEquals(0,limiter.activeRequests());
    }
    @Test void sameConversationCannotRunTwiceEvenWhenAccountCapIsHigher() {
        var settings=new AiTrafficProperties(); settings.setPerAccountConcurrency(2);
        var limiter=new AiAdmissionLimiter(settings,()->0L);
        var first=limiter.acquire("park","1","same");
        assertTrue(assertThrows(AiTrafficRejectedException.class,()->limiter.acquire("park","1","same")).getMessage().contains("该对话"));
        var other=limiter.acquire("park","1","different");
        assertEquals(2,limiter.activeRequests()); first.close(); other.close();
    }
    @Test void boundedAccountsAreEvictedOnlyWhenWindowExpiredAndInactive() {
        var settings=new AiTrafficProperties(); settings.setMaxTrackedAccounts(2);
        var now=new AtomicLong(); var limiter=new AiAdmissionLimiter(settings,now::get);
        var active=limiter.acquire("park","1","one"); limiter.acquire("park","2","two").close();
        assertThrows(AiTrafficRejectedException.class,()->limiter.acquire("park","3","three"));
        now.set(60000); limiter.acquire("park","3","three").close();
        assertEquals(2,limiter.trackedAccounts()); assertEquals(1,limiter.activeRequests());
        active.close(); limiter.acquire("park","4","four").close();
        assertEquals(2,limiter.trackedAccounts());
    }
    @Test void concurrentAdmissionNeverExceedsGlobalCap() throws Exception {
        var settings=new AiTrafficProperties();settings.setGlobalConcurrency(4);
        var limiter=new AiAdmissionLimiter(settings,()->0L);
        var held=new ConcurrentLinkedQueue<AiAdmissionLimiter.Lease>();
        var start=new CountDownLatch(1);var executor=Executors.newFixedThreadPool(12);
        try {
            var tasks=new ArrayList<Future<Boolean>>();
            for(int i=0;i<40;i++){ final String id=String.valueOf(i); tasks.add(executor.submit(()->{
                start.await();try {held.add(limiter.acquire("park",id,id));return true;}
                catch(AiTrafficRejectedException e){return false;}
            })); }
            start.countDown();int accepted=0;for(var task:tasks)if(task.get(5,TimeUnit.SECONDS))accepted++;
            assertEquals(4,accepted);assertEquals(4,limiter.activeRequests());
            held.forEach(AiAdmissionLimiter.Lease::close);assertEquals(0,limiter.activeRequests());
        } finally {held.forEach(AiAdmissionLimiter.Lease::close);executor.shutdownNow();}
    }
    @Test void invalidTrafficConfigurationIsRejectedByValidation() {
        var settings=new AiTrafficProperties(); settings.setGlobalConcurrency(0); settings.setWindowSeconds(0);
        try(var factory=jakarta.validation.Validation.buildDefaultValidatorFactory()) {
            assertEquals(2,factory.getValidator().validate(settings).size());
        }
    }
}
