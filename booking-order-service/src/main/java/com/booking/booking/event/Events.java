package com.booking.booking.event;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Payload của các domain event được phát qua outbox -&gt; Kafka.
 */
public final class Events {

    private Events() {
    }

    public record BookingCreated(
            UUID bookingId,
            Long tableId,
            String customerName,
            String customerPhone,
            int partySize,
            Instant startTime,
            Instant endTime) {
    }

    public record BookingStatusChanged(
            UUID bookingId,
            Long tableId,
            String status) {
    }

    public record OrderLine(
            String dishId,
            String dishName,
            int quantity,
            long unitPrice,
            String note) {
    }

    public record OrderCreated(
            UUID orderId,
            UUID bookingId,
            Long tableId,
            long totalAmount,
            List<OrderLine> items) {
    }

    public record OrderStatusChanged(
            UUID orderId,
            UUID bookingId,
            Long tableId,
            String status,
            long totalAmount) {
    }

    public record TableStatusChanged(
            Long tableId,
            String status) {
    }
}
