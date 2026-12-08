package com.booking.booking.domain;

/**
 * Sự kiện chuyển trạng thái bàn. Không còn RESERVE/CHECK_IN vì đã bỏ đặt bàn.
 */
public enum TableEvent {
    START_ORDER,
    PAY,
    COMPLETE,
    CANCEL
}
