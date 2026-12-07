package com.booking.booking.domain;

/**
 * Trạng thái từng món trong đơn (phục vụ KDS).
 */
public enum OrderItemStatus {
    PENDING,
    PREPARING,
    READY,
    SERVED
}
