package com.booking.common.dto;

/**
 * Business error codes shared across services.
 */
public enum ErrorCode {
    VALIDATION_ERROR,
    BAD_REQUEST,
    NOT_FOUND,
    CONFLICT,
    IDEMPOTENCY_CONFLICT,
    LOCK_CONFLICT,
    RATE_LIMITED,
    UNAUTHORIZED,
    FORBIDDEN,
    SERVICE_UNAVAILABLE,
    INTERNAL_ERROR
}
