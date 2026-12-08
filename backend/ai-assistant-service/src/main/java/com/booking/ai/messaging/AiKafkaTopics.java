package com.booking.ai.messaging;

/**
 * Tên Kafka topic mà AI assistant tiêu thụ (khớp với booking-order-service).
 */
public final class AiKafkaTopics {

    public static final String TABLE_STATUS_CHANGED = "table.status.changed";

    private AiKafkaTopics() {
    }
}
