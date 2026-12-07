package com.booking.booking.stream;

import com.booking.booking.domain.BookingStatus;
import com.booking.booking.domain.OrderStatus;
import com.booking.booking.domain.TableStatus;

import java.time.Instant;
import java.util.UUID;

/**
 * Payload đẩy qua SSE khi trạng thái bàn/đơn thay đổi.
 */
public record StatusUpdate(
        String type,
        UUID bookingId,
        Long tableId,
        TableStatus tableStatus,
        UUID orderId,
        OrderStatus orderStatus,
        BookingStatus bookingStatus,
        String message,
        Instant timestamp) {

    public static StatusUpdate table(UUID bookingId, Long tableId, TableStatus tableStatus, String message) {
        return new StatusUpdate("TABLE", bookingId, tableId, tableStatus, null, null, null, message, Instant.now());
    }

    public static StatusUpdate order(UUID bookingId, Long tableId, UUID orderId, OrderStatus orderStatus, String message) {
        return new StatusUpdate("ORDER", bookingId, tableId, null, orderId, orderStatus, null, message, Instant.now());
    }

    public static StatusUpdate booking(UUID bookingId, Long tableId, BookingStatus bookingStatus, String message) {
        return new StatusUpdate("BOOKING", bookingId, tableId, null, null, null, bookingStatus, message, Instant.now());
    }
}
