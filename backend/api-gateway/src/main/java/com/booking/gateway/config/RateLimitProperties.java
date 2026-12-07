package com.booking.gateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Cấu hình rate limit cho gateway, bind từ {@code gateway.rate-limit.*}.
 *
 * <p>Mỗi route có một "limit" đặt theo tên logic (ví dụ {@code bookings}, {@code orders}).
 * Nếu một route không cấu hình, dùng giá trị mặc định của {@link Limit}.</p>
 */
@ConfigurationProperties(prefix = "gateway.rate-limit")
public class RateLimitProperties {

    /** Bật/tắt toàn bộ rate limiting (tiện cho test và môi trường dev). */
    private boolean enabled = true;

    /** Theo tên logic route -> cấu hình bucket. */
    private Map<String, Limit> limits = new LinkedHashMap<>();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public Map<String, Limit> getLimits() {
        return limits;
    }

    public void setLimits(Map<String, Limit> limits) {
        this.limits = limits;
    }

    /**
     * Lấy cấu hình theo tên, trả về mặc định nếu chưa khai báo.
     */
    public Limit limit(String name) {
        return limits.getOrDefault(name, new Limit());
    }

    /**
     * Một bucket token.
     */
    public static class Limit {
        /** Sức chứa tối đa (burst). */
        private long capacity = 10;
        /** Số token nạp mỗi giây (steady-state rps). */
        private long refillRate = 10;
        /** Số token mỗi request. */
        private long requestedTokens = 1;
        /** TTL key Redis (giây). */
        private long ttlSeconds = 60;

        public long getCapacity() {
            return capacity;
        }

        public void setCapacity(long capacity) {
            this.capacity = capacity;
        }

        public long getRefillRate() {
            return refillRate;
        }

        public void setRefillRate(long refillRate) {
            this.refillRate = refillRate;
        }

        public long getRequestedTokens() {
            return requestedTokens;
        }

        public void setRequestedTokens(long requestedTokens) {
            this.requestedTokens = requestedTokens;
        }

        public long getTtlSeconds() {
            return ttlSeconds;
        }

        public void setTtlSeconds(long ttlSeconds) {
            this.ttlSeconds = ttlSeconds;
        }
    }
}
