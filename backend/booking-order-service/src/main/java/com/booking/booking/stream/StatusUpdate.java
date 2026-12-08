package com.booking.booking.stream;

import com.booking.booking.domain.OrderStatus;
import com.booking.booking.domain.TableStatus;

import java.time.Instant;
import java.util.UUID;

/**
 * Payload đẩy qua SSE khi trạng thái bàn/đơn thay đổi. Khoá stream là {@code tableId}.
 */
public record StatusUpdate(
        String type,
        Long tableId,
        TableStatus tableStatus,
        UUID orderId,
        OrderStatus orderStatus,
        String message,
        Instant timestamp) {

    public static StatusUpdate table(Long tableId, TableStatus tableStatus, String message) {
        return new StatusUpdate("TABLE", tableId, tableStatus, null, null, message, Instant.now());
    }

    public static StatusUpdate order(Long tableId, UUID orderId, OrderStatus orderStatus, String message) {
        return new StatusUpdate("ORDER", tableId, null, orderId, orderStatus, message, Instant.now());
    }
}
