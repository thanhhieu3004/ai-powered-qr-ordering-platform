package com.booking.gateway.ratelimit;

/**
 * Cấu hình cho một bucket token.
 *
 * @param capacity        sức chứa tối đa (burst), tương ứng số request tối đa tức thời
 * @param refillRate      số token nạp thêm mỗi giây (steady-state rps)
 * @param requestedTokens số token tiêu thụ cho mỗi request
 * @param ttlSeconds      TTL của key Redis để tự dọn bucket nhàn rỗi
 */
public record TokenBucketConfig(
        long capacity,
        long refillRate,
        long requestedTokens,
        long ttlSeconds
) {
}
