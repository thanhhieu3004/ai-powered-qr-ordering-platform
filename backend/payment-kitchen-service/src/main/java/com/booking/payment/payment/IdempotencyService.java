package com.booking.payment.payment;

import com.booking.payment.config.PaymentProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;

/**
 * Idempotency cho tạo giao dịch: cache response theo key + khoá ngắn hạn chống race.
 */
@Service
public class IdempotencyService {

    private static final Logger log = LoggerFactory.getLogger(IdempotencyService.class);

    private static final String RESULT_PREFIX = "idempotency:pay:";
    private static final String LOCK_PREFIX = "idempotency:lock:pay:";

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final Duration ttl;

    public IdempotencyService(StringRedisTemplate redis, ObjectMapper objectMapper, PaymentProperties properties) {
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.ttl = Duration.ofSeconds(properties.getIdempotencyTtlSeconds());
    }

    public Optional<PaymentDtos.PayResponse> findResult(String key) {
        String cached = redis.opsForValue().get(RESULT_PREFIX + key);
        if (cached == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(cached, PaymentDtos.PayResponse.class));
        } catch (Exception e) {
            log.warn("Không đọc được idempotency cache: {}", e.getMessage());
            return Optional.empty();
        }
    }

    public void storeResult(String key, PaymentDtos.PayResponse response) {
        try {
            redis.opsForValue().set(RESULT_PREFIX + key, objectMapper.writeValueAsString(response), ttl);
        } catch (Exception e) {
            log.warn("Không ghi được idempotency cache: {}", e.getMessage());
        }
    }

    public boolean acquireLock(String key) {
        return Boolean.TRUE.equals(
                redis.opsForValue().setIfAbsent(LOCK_PREFIX + key, "1", Duration.ofSeconds(30)));
    }

    public void releaseLock(String key) {
        redis.delete(LOCK_PREFIX + key);
    }
}
