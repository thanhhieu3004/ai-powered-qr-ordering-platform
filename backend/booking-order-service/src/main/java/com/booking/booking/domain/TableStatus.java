package com.booking.booking.domain;

/**
 * Trạng thái bàn theo vòng đời phục vụ (mô hình QR - khách tự gọi món):
 * EMPTY → ORDERING → PAID → EMPTY (và CANCELLED ở nhánh hủy).
 */
public enum TableStatus {
    EMPTY,
    ORDERING,
    PAID,
    CANCELLED
}
