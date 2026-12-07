package com.booking.common.dto;

import java.time.Instant;

/**
 * Standard API envelope returned by all services.
 *
 * @param <T> payload type
 */
public record ApiResponse<T>(
        boolean success,
        T data,
        ErrorBody error,
        Instant timestamp
) {

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, data, null, Instant.now());
    }

    public static <T> ApiResponse<T> ok() {
        return new ApiResponse<>(true, null, null, Instant.now());
    }

    public static <T> ApiResponse<T> error(ErrorCode code, String message) {
        return new ApiResponse<>(false, null, new ErrorBody(code.name(), message), Instant.now());
    }

    public record ErrorBody(String code, String message) {
    }
}
