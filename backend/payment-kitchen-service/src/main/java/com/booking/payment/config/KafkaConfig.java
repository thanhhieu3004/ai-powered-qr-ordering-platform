package com.booking.payment.config;

import com.booking.payment.messaging.PaymentKafkaTopics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {

    @Bean
    public NewTopic paymentSuccessTopic() {
        return topic(PaymentKafkaTopics.PAYMENT_SUCCESS);
    }

    @Bean
    public NewTopic paymentFailedTopic() {
        return topic(PaymentKafkaTopics.PAYMENT_FAILED);
    }

    @Bean
    public NewTopic kitchenOrderCreatedTopic() {
        return topic(PaymentKafkaTopics.KITCHEN_ORDER_CREATED);
    }

    @Bean
    public NewTopic kitchenFoodReadyTopic() {
        return topic(PaymentKafkaTopics.KITCHEN_FOOD_READY);
    }

    private NewTopic topic(String name) {
        return TopicBuilder.name(name).partitions(3).replicas(1).build();
    }
}
