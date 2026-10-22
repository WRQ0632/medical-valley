package com.medicalvalley.server.security;

import java.time.Duration;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AuthenticationAttemptLimiterTest {
    final AtomicLong now=new AtomicLong();
    final AuthenticationAttemptLimiter limiter=new AuthenticationAttemptLimiter(now::get,10000);
    void fail(String domain,String source,String account) { limiter.credentials(domain,source,account).failure(); }

    @Test void rollingBoundaryAndRetryAreDeterministic() {
        for(int i=0;i<5;i++) fail("park","a","u");
        assertEquals(300,assertThrows(AuthenticationWindowException.class,()->limiter.credentials("park","a","u")).retryAfterSeconds());
        now.set(Duration.ofSeconds(299).toNanos()+1);
        assertEquals(1,assertThrows(AuthenticationWindowException.class,()->limiter.credentials("park","a","u")).retryAfterSeconds());
        now.set(Duration.ofMinutes(5).toNanos());
        limiter.credentials("park","a","u").close();
    }
    @Test void domainsAreSeparateButSourceBudgetCannotBeSprayedOrResetBySuccess() {
        for(int i=0;i<30;i++) fail(i%2==0?"park":"settlement","a","u"+i);
        assertThrows(AuthenticationWindowException.class,()->limiter.credentials("settlement","a","fresh"));
        limiter.credentials("park","b","u0").close();
        // 同源成功不清其他账号已完成的失败；成功本身也不消耗失败预算。
        for(int i=0;i<20;i++) limiter.credentials("park","c","ok").close();
        for(int i=0;i<5;i++) fail("park","c","bad");
        limiter.credentials("park","c","ok").close();
        assertThrows(AuthenticationWindowException.class,()->limiter.credentials("park","c","bad"));
    }
    @Test void inflightReservationsAreAtomicAndReleaseIsIdempotent() throws Exception {
        var pool=Executors.newFixedThreadPool(12); var start=new CountDownLatch(1);
        var leases=new ConcurrentLinkedQueue<AuthenticationAttemptLimiter.Lease>();
        try {
            var futures=new java.util.ArrayList<Future<?>>();
            for(int i=0;i<12;i++) futures.add(pool.submit(()-> { start.await(); try { leases.add(limiter.credentials("park","a","u")); } catch(AuthenticationWindowException expected) {} return null; }));
            start.countDown(); for(var f:futures) f.get(5,TimeUnit.SECONDS);
            assertEquals(5,leases.size());
            assertEquals(1,assertThrows(AuthenticationWindowException.class,()->limiter.credentials("park","a","u")).retryAfterSeconds());
            leases.forEach(l->{l.close();l.close();});
            var one=limiter.credentials("park","a","u"); one.failure();one.failure();one.close();
            for(int i=0;i<4;i++) fail("park","a","u");
            assertThrows(AuthenticationWindowException.class,()->limiter.credentials("park","a","u"));
        } finally { pool.shutdownNow(); }
    }
    @Test void failuresUseCompletionTimeAndInflightDoesNotExpire() {
        var leases=new java.util.ArrayList<AuthenticationAttemptLimiter.Lease>();
        for(int i=0;i<5;i++) leases.add(limiter.credentials("park","a","u"));
        now.set(Duration.ofHours(1).toNanos());
        assertThrows(AuthenticationWindowException.class,()->limiter.credentials("park","a","u"));
        leases.forEach(AuthenticationAttemptLimiter.Lease::failure);
        now.addAndGet(Duration.ofMinutes(4).toNanos());
        assertThrows(AuthenticationWindowException.class,()->limiter.credentials("park","a","u"));
        now.addAndGet(Duration.ofMinutes(1).toNanos());
        limiter.credentials("park","a","u").close();
    }
    @Test void capacityFailsClosedWithoutEvictingActiveRecordsAndRecovers() {
        var bounded=new AuthenticationAttemptLimiter(now::get,1);
        var lease=bounded.credentials("park","a","u");
        assertThrows(AuthenticationWindowException.class,()->bounded.credentials("park","b","new"));
        now.set(Duration.ofHours(1).toNanos());
        assertThrows(AuthenticationWindowException.class,()->bounded.credentials("park","b","new"));
        lease.close(); bounded.credentials("park","b","new").failure();
        assertThrows(AuthenticationWindowException.class,()->bounded.credentials("park","c","third"));
        now.addAndGet(Duration.ofMinutes(5).toNanos());
        bounded.credentials("park","c","third").close();
    }
    @Test void acceptedSubmissionQuotasAreNotRefunded() {
        for(int i=0;i<10;i++) limiter.registration("a");
        assertEquals(600,assertThrows(AuthenticationWindowException.class,()->limiter.registration("a")).retryAfterSeconds());
        for(int i=0;i<30;i++) limiter.passwordWrite(1);
        assertThrows(AuthenticationWindowException.class,()->limiter.passwordWrite(1));
        limiter.passwordWrite(2);
        now.set(Duration.ofMinutes(1).toNanos()); limiter.passwordWrite(1);
        assertThrows(AuthenticationWindowException.class,()->limiter.registration("a"));
        now.set(Duration.ofMinutes(10).toNanos()); limiter.registration("a");
    }
    @Test void keysAreBoundedAndFoldCaseWidthAndAccentsWithoutChangingCredentials() {
        assertEquals(AuthenticationAttemptLimiter.accountKey(" Alice "),AuthenticationAttemptLimiter.accountKey("ＡLÍCE"));
        assertThrows(IllegalArgumentException.class,()->AuthenticationAttemptLimiter.accountKey("x".repeat(65)));
        assertThrows(IllegalArgumentException.class,()->AuthenticationAttemptLimiter.accountKey(" "));
    }
    @Test void restartDoesNotPromisePersistentOrSharedWindows() {
        for(int i=0;i<5;i++) fail("park","a","u");
        new AuthenticationAttemptLimiter(now::get,1).credentials("park","a","u").close();
    }
}
