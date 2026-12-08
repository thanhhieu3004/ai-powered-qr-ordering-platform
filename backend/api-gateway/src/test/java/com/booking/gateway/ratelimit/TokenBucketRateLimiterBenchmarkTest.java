package com.booking.gateway.ratelimit;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Benchmark before/after cho Redis Token Bucket rate limiter.
 *
 * <p><b>Before:</b> không giới hạn - mọi request đều đi vào downstream/DB.</p>
 * <p><b>After:</b> Redis + Lua token bucket - chỉ request còn token mới đi vào
 * downstream/DB, phần còn lại bị chặn ngay (HTTP 429).</p>
 *
 * <p>Chạy với Redis thật (Testcontainers). Kết quả được ghi ra
 * {@code target/cv-evidence/redis-rate-limiter-before-after.md} để dùng làm
 * dẫn chứng cho CV.</p>
 *
 * <pre>
 * cd backend
 * mvn -pl api-gateway -am test -Dtest=TokenBucketRateLimiterBenchmarkTest -DfailIfNoTests=false
 * </pre>
 */
@Testcontainers(disabledWithoutDocker = true)
@Tag("benchmark")
class TokenBucketRateLimiterBenchmarkTest {

    private static final DockerImageName REDIS_IMAGE = DockerImageName.parse("redis:7-alpine");

    /** Mô phỏng connection pool hữu hạn của DB - đây là tài nguyên rate limiter bảo vệ. */
    private static final int DB_POOL_SIZE = 8;

    @Container
    static final GenericContainer<?> REDIS = new GenericContainer<>(REDIS_IMAGE)
            .withExposedPorts(6379);

    private static LettuceConnectionFactory connectionFactory;
    private static TokenBucketRateLimiter rateLimiter;

    @BeforeAll
    static void setUp() {
        RedisStandaloneConfiguration configuration =
                new RedisStandaloneConfiguration(REDIS.getHost(), REDIS.getMappedPort(6379));
        connectionFactory = new LettuceConnectionFactory(configuration);
        connectionFactory.afterPropertiesSet();

        ReactiveStringRedisTemplate redis = new ReactiveStringRedisTemplate(connectionFactory);
        rateLimiter = new TokenBucketRateLimiter(redis);
    }

    @AfterAll
    static void tearDown() {
        if (connectionFactory != null) {
            connectionFactory.destroy();
        }
    }

    @Test
    void allowsExactlyBurstCapacityThenRejects() {
        TokenBucketConfig config = new TokenBucketConfig(10, 0, 1, 60);
        String key = uniqueKey("burst");

        int allowed = 0;
        for (int i = 0; i < 25; i++) {
            if (rateLimiter.isAllowed(key, config).block().allowed()) {
                allowed++;
            }
        }

        assertThat(allowed).isEqualTo(10);
    }

    @Test
    void refillsTokensOverTime() throws InterruptedException {
        // 20 token/giây: sau ~300ms sẽ nạp lại đầy bucket (capacity = 5).
        TokenBucketConfig config = new TokenBucketConfig(5, 20, 1, 60);
        String key = uniqueKey("refill");

        for (int i = 0; i < 5; i++) {
            rateLimiter.isAllowed(key, config).block();
        }

        Thread.sleep(300);

        int allowed = 0;
        for (int i = 0; i < 10; i++) {
            if (rateLimiter.isAllowed(key, config).block().allowed()) {
                allowed++;
            }
        }

        assertThat(allowed).isBetween(4, 5);
    }

    @Test
    void isAtomicUnderConcurrentLoad() throws Exception {
        // 200 request đồng thời nhưng chỉ 50 token: Lua đảm bảo đúng 50 request được đi.
        TokenBucketConfig config = new TokenBucketConfig(50, 0, 1, 120);
        String key = uniqueKey("atomic");
        int requests = 200;

        ExecutorService pool = Executors.newFixedThreadPool(32);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>(requests);
        try {
            for (int i = 0; i < requests; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return rateLimiter.isAllowed(key, config).block().allowed();
                }));
            }
            start.countDown();

            int allowed = 0;
            for (Future<Boolean> future : futures) {
                if (future.get(10, TimeUnit.SECONDS)) {
                    allowed++;
                }
            }
            assertThat(allowed).isEqualTo(50);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void benchmarkNoLimitVsRedisRateLimit() throws Exception {
        int requests = 300;
        int concurrency = 24;
        long downstreamNanos = TimeUnit.MILLISECONDS.toNanos(5);

        // BEFORE: không có rate limiter, mọi request đều chạm DB pool.
        Semaphore beforePool = new Semaphore(DB_POOL_SIZE);
        WorkloadResult before = runWorkload(requests, concurrency, () -> {
            simulateDatabaseHit(beforePool, downstreamNanos);
            return true;
        });

        // AFTER: bucket capacity 30, không refill trong test -> đúng 30 request chạm DB.
        TokenBucketConfig config = new TokenBucketConfig(30, 0, 1, 120);
        String key = uniqueKey("bench");
        AtomicInteger downstreamHits = new AtomicInteger();
        Semaphore afterPool = new Semaphore(DB_POOL_SIZE);

        WorkloadResult after = runWorkload(requests, concurrency, () -> {
            boolean allowed = rateLimiter.isAllowed(key, config).block().allowed();
            if (allowed) {
                simulateDatabaseHit(afterPool, downstreamNanos);
                downstreamHits.incrementAndGet();
            }
            return allowed;
        });

        assertThat(before.allowed()).isEqualTo(requests);
        assertThat(after.allowed()).isEqualTo(30);
        assertThat(downstreamHits.get()).isEqualTo(30);
        assertThat(after.elapsedNanos()).isLessThan(before.elapsedNanos());

        Path report = writeReport(before, after, requests, concurrency, config, downstreamNanos);
        System.out.println("[CV-EVIDENCE] Redis rate limiter report: " + report.toAbsolutePath());
    }

    private static WorkloadResult runWorkload(int requests, int concurrency, Callable<Boolean> request)
            throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(concurrency);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<RequestSample>> futures = new ArrayList<>(requests);

        long begin = System.nanoTime();
        try {
            for (int i = 0; i < requests; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    long startedAt = System.nanoTime();
                    boolean allowed = request.call();
                    return new RequestSample(allowed, System.nanoTime() - startedAt);
                }));
            }
            start.countDown();

            List<Long> allLatencies = new ArrayList<>(requests);
            List<Long> acceptedLatencies = new ArrayList<>(requests);
            int allowedCount = 0;

            for (Future<RequestSample> future : futures) {
                RequestSample sample = future.get(60, TimeUnit.SECONDS);
                allLatencies.add(sample.latencyNanos());
                if (sample.allowed()) {
                    allowedCount++;
                    acceptedLatencies.add(sample.latencyNanos());
                }
            }

            return new WorkloadResult(
                    allowedCount,
                    System.nanoTime() - begin,
                    percentile(allLatencies, 95),
                    percentile(acceptedLatencies, 95));
        } finally {
            pool.shutdownNow();
        }
    }

    private static void simulateDatabaseHit(Semaphore pool, long nanos) {
        boolean acquired = false;
        try {
            pool.acquire();
            acquired = true;
            simulateDownstream(nanos);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for DB connection", ex);
        } finally {
            if (acquired) {
                pool.release();
            }
        }
    }

    private static void simulateDownstream(long nanos) {
        // Busy-wait thay vì Thread.sleep: trên Windows, sleep bị làm tròn ~16ms
        // và sẽ làm sai lệch phép đo downstream 1-5ms.
        long deadline = System.nanoTime() + nanos;
        while (System.nanoTime() < deadline) {
            Thread.onSpinWait();
        }
    }

    private static long percentile(List<Long> values, int percentile) {
        if (values.isEmpty()) {
            return 0;
        }
        List<Long> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int index = (int) Math.ceil(percentile / 100.0 * sorted.size()) - 1;
        return sorted.get(Math.max(0, Math.min(index, sorted.size() - 1)));
    }

    private static String uniqueKey(String prefix) {
        return "ratelimit:" + prefix + ":" + UUID.randomUUID();
    }

    private static Path writeReport(WorkloadResult before,
                                    WorkloadResult after,
                                    int requests,
                                    int concurrency,
                                    TokenBucketConfig config,
                                    long downstreamNanos) throws IOException {
        double beforeMs = before.elapsedNanos() / 1_000_000.0;
        double afterMs = after.elapsedNanos() / 1_000_000.0;
        double beforeRps = requests / (before.elapsedNanos() / 1_000_000_000.0);
        double afterRps = requests / (after.elapsedNanos() / 1_000_000_000.0);
        double dbReduction = 100.0 * (1.0 - (double) after.allowed() / before.allowed());
        double speedup = afterRps / beforeRps;
        double downstreamMs = downstreamNanos / 1_000_000.0;

        String content = """
                # Redis Token Bucket Rate Limiter - Before/After benchmark

                - Date: %s
                - Redis: redis:7-alpine (Testcontainers)
                - Workload: %d requests, %d concurrent, simulated DB pool = %d connections, %.2f ms/query
                - Bucket: capacity=%d, refillRate=%d/s, requestedTokens=%d

                | Metric | Before: no limiter | After: Redis Lua token bucket | Delta |
                |---|---:|---:|---:|
                | Requests allowed | %d | %d | -%s |
                | Requests rejected (429) | 0 | %d | +%d |
                | Downstream/DB hits | %d | %d | -%s |
                | Total elapsed | %.1f ms | %.1f ms | %.1fx faster |
                | Throughput | %.1f req/s | %.1f req/s | %.1fx |
                | P95 latency, all requests | %.2f ms | %.2f ms | |
                | P95 latency, accepted requests | %.2f ms | %.2f ms | |

                > Before: every request reaches the downstream/DB path.
                > After: only requests with an available token reach the downstream/DB path;
                > the rest are rejected immediately with HTTP 429, protecting the database.

                ## How to reproduce

                ```bash
                cd backend
                mvn -pl api-gateway -am test -Dtest=TokenBucketRateLimiterBenchmarkTest -DfailIfNoTests=false
                ```
                """.formatted(
                Instant.now(),
                requests, concurrency, DB_POOL_SIZE, downstreamMs,
                config.capacity(), config.refillRate(), config.requestedTokens(),
                before.allowed(), after.allowed(), pct(dbReduction),
                requests - after.allowed(), requests - after.allowed(),
                before.allowed(), after.allowed(), pct(dbReduction),
                beforeMs, afterMs, speedup,
                beforeRps, afterRps, speedup,
                before.p95AllNanos() / 1_000_000.0, after.p95AllNanos() / 1_000_000.0,
                before.p95AcceptedNanos() / 1_000_000.0, after.p95AcceptedNanos() / 1_000_000.0);

        Path directory = Path.of("target", "cv-evidence");
        Files.createDirectories(directory);
        Path report = directory.resolve("redis-rate-limiter-before-after.md");
        Files.writeString(report, content, StandardCharsets.UTF_8);
        return report;
    }

    private static String pct(double value) {
        return String.format(Locale.ROOT, "%.1f%%", value);
    }

    private record RequestSample(boolean allowed, long latencyNanos) {
    }

    private record WorkloadResult(int allowed, long elapsedNanos, long p95AllNanos, long p95AcceptedNanos) {
    }
}