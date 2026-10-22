package com.medicalvalley.server.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.time.Duration;
import java.util.*;
import java.util.function.LongSupplier;
import org.springframework.stereotype.Component;

/** 单实例有界滚动窗口。原子预留失败预算，结算失败才写事件；不等待、不锁数据库。 */
@Component
public class AuthenticationAttemptLimiter {
    private static final long MINUTE = Duration.ofMinutes(1).toNanos();
    private final LongSupplier clock;
    private final int capacity;
    private final Map<String, Bucket> pairs = new LinkedHashMap<>(), sources = new LinkedHashMap<>(), registrations = new LinkedHashMap<>(), writes = new LinkedHashMap<>();
    private static final class Bucket {
        final ArrayDeque<Long> events = new ArrayDeque<>();
        final long window;
        final int limit;
        int pending;
        Bucket(int limit, long window) { this.limit=limit; this.window=window; }
        void expire(long now) { while (!events.isEmpty() && now-events.peekFirst() >= window) events.removeFirst(); }
        long retry(long now) {
            // 在途请求可能立即完成且释放，返回提示而非承诺；已落盘内存事件按最早到期估算。
            return pending > 0 ? 1 : Math.max(1, (window-(now-events.peekFirst())+999_999_999L)/1_000_000_000L);
        }
    }
    public AuthenticationAttemptLimiter() { this(System::nanoTime, 10000); }
    AuthenticationAttemptLimiter(LongSupplier clock, int capacity) {
        if (capacity < 1) throw new IllegalArgumentException("窗口容量必须为正数");
        this.clock=clock; this.capacity=capacity;
    }
    public static String accountKey(String account) {
        if (account == null || account.isBlank() || account.codePointCount(0, account.length()) > 64) {
            throw new IllegalArgumentException("账号长度须为1～64个字符");
        }
        // 仅窗口键作保守归并，不修改认证输入；不声称完全等价MySQL所有collation。
        String folded=Normalizer.normalize(account.trim(), Normalizer.Form.NFKD)
            .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).stripTrailing();
        return digest(folded);
    }
    private static String digest(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    public synchronized Lease credentials(String domain, String source, String identity) {
        long now=clock.getAsLong();
        String pairKey=digest(domain+"|"+source+"|"+identity), sourceKey=digest(source);
        Bucket pair=bucket(pairs,pairKey,5,5*MINUTE,now);
        Bucket aggregate=bucket(sources,sourceKey,30,5*MINUTE,now);
        check(pair,now); check(aggregate,now);
        pair.pending++; aggregate.pending++;
        return new Lease(pair,aggregate);
    }
    public synchronized void registration(String source) { consume(registrations,digest(source),10,10*MINUTE); }
    public synchronized void passwordWrite(long operator) { consume(writes,digest("park|"+operator),30,MINUTE); }
    private void consume(Map<String,Bucket> map,String key,int limit,long window) {
        long now=clock.getAsLong(); Bucket bucket=bucket(map,key,limit,window,now); check(bucket,now); bucket.events.addLast(now);
    }
    private Bucket bucket(Map<String,Bucket> map,String key,int limit,long window,long now) {
        Bucket current=map.get(key);
        if (current!=null) { current.expire(now); return current; }
        // 每表最多10000项，每次最多扫描32项，轮转检查；不淘汰有效记录或在途请求。
        var iterator=map.entrySet().iterator();
        var retained=new ArrayList<Map.Entry<String,Bucket>>();
        for (int scanned=0; scanned<32 && iterator.hasNext(); scanned++) {
            var entry=iterator.next(); Bucket b=entry.getValue(); b.expire(now);
            if (b.pending>0 || !b.events.isEmpty()) retained.add(Map.entry(entry.getKey(),b));
            iterator.remove();
        }
        retained.forEach(entry -> map.put(entry.getKey(),entry.getValue()));
        if (map.size() >= capacity) throw new AuthenticationWindowException(1);
        current=new Bucket(limit,window); map.put(key,current); return current;
    }
    private void check(Bucket bucket,long now) {
        if (bucket.events.size()+bucket.pending >= bucket.limit) throw new AuthenticationWindowException(bucket.retry(now));
    }
    public final class Lease implements AutoCloseable {
        private final Bucket pair, source;
        private boolean finished;
        private Lease(Bucket pair,Bucket source) { this.pair=pair; this.source=source; }
        public void failure() { finish(true); }
        @Override public void close() { finish(false); }
        private void finish(boolean failed) {
            synchronized(AuthenticationAttemptLimiter.this) {
                if (finished) return;
                finished=true;
                long now=clock.getAsLong();
                for (Bucket bucket : List.of(pair,source)) {
                    bucket.expire(now); bucket.pending--;
                    if (failed) bucket.events.addLast(now);
                }
            }
        }
    }
}
