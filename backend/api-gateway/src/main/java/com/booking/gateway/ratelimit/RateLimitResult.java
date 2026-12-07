package com.booking.gateway.ratelimit;

/**
 * Kết quả của một lần kiểm tra token bucket.
 *
 * @param allowed         request có được phép đi tiếp không
 * @param remainingTokens số token còn lại sau khi trừ
 */
public record RateLimitResult(boolean allowed, long remainingTokens) {
}
