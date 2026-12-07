package com.booking.booking.domain;

/**
 * Trạng thái bàn theo vòng đời phục vụ:
 * EMPTY → RESERVED → OCCUPIED → ORDERING → PAID → EMPTY (và CANCELLED ở nhánh hủy).
 */
public enum TableStatus {
    EMPTY,
    RESERVED,
    OCCUPIED,
    ORDERING,
    PAID,
    CANCELLED
}
