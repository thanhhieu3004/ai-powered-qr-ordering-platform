package com.booking.booking.config;

import com.booking.booking.event.KafkaTopics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Khai báo các topic cần thiết; {@code KafkaAdmin} sẽ tạo khi broker sẵn sàng.
 */
@Configuration
public class KafkaConfig {

    private static final int PARTITIONS = 3;
    private static final int REPLICAS = 1;

    @Bean
    public NewTopic bookingCreatedTopic() {
        return topic(KafkaTopics.BOOKING_CREATED);
    }

    @Bean
    public NewTopic bookingCheckedInTopic() {
        return topic(KafkaTopics.BOOKING_CHECKED_IN);
    }

    @Bean
    public NewTopic bookingCancelledTopic() {
        return topic(KafkaTopics.BOOKING_CANCELLED);
    }

    @Bean
    public NewTopic orderCreatedTopic() {
        return topic(KafkaTopics.ORDER_CREATED);
    }

    @Bean
    public NewTopic orderConfirmedTopic() {
        return topic(KafkaTopics.ORDER_CONFIRMED);
    }

    @Bean
    public NewTopic orderStatusChangedTopic() {
        return topic(KafkaTopics.ORDER_STATUS_CHANGED);
    }

    @Bean
    public NewTopic orderPaidTopic() {
        return topic(KafkaTopics.ORDER_PAID);
    }

    @Bean
    public NewTopic orderCancelledTopic() {
        return topic(KafkaTopics.ORDER_CANCELLED);
    }

    @Bean
    public NewTopic tableStatusChangedTopic() {
        return topic(KafkaTopics.TABLE_STATUS_CHANGED);
    }

    private NewTopic topic(String name) {
        return TopicBuilder.name(name).partitions(PARTITIONS).replicas(REPLICAS).build();
    }
}
