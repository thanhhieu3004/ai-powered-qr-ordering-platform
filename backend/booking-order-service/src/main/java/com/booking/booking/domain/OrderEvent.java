package com.booking.booking.domain;

/**
 * Sự kiện chuyển trạng thái đơn.
 */
public enum OrderEvent {
    CONFIRM,
    START_PREPARING,
    MARK_READY,
    SERVE,
    PAY,
    CANCEL
}
