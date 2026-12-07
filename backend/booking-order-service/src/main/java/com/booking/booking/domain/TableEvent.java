package com.booking.booking.domain;

/**
 * Sự kiện chuyển trạng thái bàn.
 */
public enum TableEvent {
    RESERVE,
    CHECK_IN,
    START_ORDER,
    PAY,
    COMPLETE,
    CANCEL
}
