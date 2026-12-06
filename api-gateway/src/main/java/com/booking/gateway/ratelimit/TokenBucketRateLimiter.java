package com.booking.gateway.ratelimit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * Token Bucket rate limiter phân tán dựa trên Redis.
 *
 * <p>Toàn bộ thuật toán (nạp token theo thời gian + tiêu thụ) được thực thi atomic
 * trong một Lua script, nên nhiều instance gateway dùng chung giới hạn mà không race condition.</p>
 *
 * <p>Kết quả trả về dạng reactive; nếu Redis lỗi, caller nên fail-open
 * (cho request đi tiếp) để không tự chặn cả hệ thống.</p>
 */
@Component
public class TokenBucketRateLimiter {

    private static final Logger log = LoggerFactory.getLogger(TokenBucketRateLimiter.class);

    private static final RedisScript<List> TOKEN_BUCKET_SCRIPT =
            RedisScript.of(new ClassPathResource("scripts/token_bucket.lua"), List.class);

    private final ReactiveStringRedisTemplate redis;

    public TokenBucketRateLimiter(ReactiveStringRedisTemplate redis) {
        this.redis = redis;
    }

    /**
     * Kiểm tra và tiêu thụ token cho một khoá.
     *
     * @param key    khoá bucket (đã gồm namespace route + định danh caller)
     * @param config cấu hình bucket
     * @return {@link RateLimitResult} hoặc {@link Mono#empty()} nếu Redis trả kết quả không hợp lệ
     */
    public Mono<RateLimitResult> isAllowed(String key, TokenBucketConfig config) {
        List<String> args = List.of(
                String.valueOf(config.capacity()),
                String.valueOf(config.refillRate()),
                String.valueOf(System.currentTimeMillis()),
                String.valueOf(config.requestedTokens()),
                String.valueOf(config.ttlSeconds()));

        return redis.execute(TOKEN_BUCKET_SCRIPT, List.of(key), args)
                .next()
                .map(this::toResult)
                .doOnError(error -> log.warn("Token bucket Redis error for key '{}': {}", key, error.getMessage()));
    }

    @SuppressWarnings("unchecked")
    private RateLimitResult toResult(Object raw) {
        if (raw instanceof List<?> values && values.size() >= 2) {
            long allowed = ((Number) values.get(0)).longValue();
            long remaining = ((Number) values.get(1)).longValue();
            return new RateLimitResult(allowed == 1, remaining);
        }
        throw new IllegalStateException("Unexpected token bucket script result: " + raw);
    }
}
