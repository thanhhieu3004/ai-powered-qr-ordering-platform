package com.booking.booking.event;

/**
 * Tên Kafka topic (trùng với {@code OutboxEvent.eventType}).
 */
public final class KafkaTopics {

    public static final String ORDER_CREATED = "order.created";
    public static final String ORDER_CONFIRMED = "order.confirmed";
    public static final String ORDER_STATUS_CHANGED = "order.status.changed";
    public static final String ORDER_PAID = "order.paid";
    public static final String ORDER_CANCELLED = "order.cancelled";
    public static final String TABLE_STATUS_CHANGED = "table.status.changed";

    private KafkaTopics() {
    }
}
