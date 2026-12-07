package com.booking.menu.config;

import com.booking.menu.messaging.MenuKafkaTopics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {

    @Bean
    public NewTopic dishStockChangedTopic() {
        return TopicBuilder.name(MenuKafkaTopics.DISH_STOCK_CHANGED).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic promoStockDepletedTopic() {
        return TopicBuilder.name(MenuKafkaTopics.PROMO_STOCK_DEPLETED).partitions(3).replicas(1).build();
    }
}
