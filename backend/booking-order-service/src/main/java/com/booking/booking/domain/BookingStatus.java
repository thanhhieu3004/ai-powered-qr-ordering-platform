package com.booking.booking.domain;

/**
 * Trạng thái vòng đời của một lượt đặt bàn.
 */
public enum BookingStatus {
    PENDING,
    CONFIRMED,
    CHECKED_IN,
    CANCELLED,
    COMPLETED,
    NO_SHOW
}
