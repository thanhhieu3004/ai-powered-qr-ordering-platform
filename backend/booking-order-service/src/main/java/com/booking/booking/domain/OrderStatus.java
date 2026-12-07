package com.booking.booking.domain;

/**
 * Trạng thái đơn gọi món:
 * DRAFT → CONFIRMED → PREPARING → READY → SERVED → PAID (và CANCELLED).
 */
public enum OrderStatus {
    DRAFT,
    CONFIRMED,
    PREPARING,
    READY,
    SERVED,
    PAID,
    CANCELLED
}
