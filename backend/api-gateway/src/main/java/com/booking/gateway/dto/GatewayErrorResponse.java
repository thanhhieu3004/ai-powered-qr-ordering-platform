package com.booking.gateway.dto;

import java.time.Instant;

/**
 * Envelope lỗi thống nhất cho gateway (giữ đúng shape {@code {success, error, timestamp}}
 * của các service nghiệp vụ, không phụ thuộc shared-common để giữ gateway thuần WebFlux).
 */
public record GatewayErrorResponse(boolean success, ErrorBody error, Instant timestamp) {

    public static GatewayErrorResponse of(String code, String message) {
        return new GatewayErrorResponse(false, new ErrorBody(code, message), Instant.now());
    }

    public record ErrorBody(String code, String message) {
    }
}
