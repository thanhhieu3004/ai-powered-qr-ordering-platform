package com.booking.menu.messaging;

import com.booking.menu.service.StockService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Lắng nghe event từ booking-order-service để cập nhật tồn kho.
 */
@Component
public class OrderEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderEventConsumer.class);

    private final StockService stockService;
    private final ObjectMapper objectMapper;

    public OrderEventConsumer(StockService stockService, ObjectMapper objectMapper) {
        this.stockService = stockService;
        this.objectMapper = objectMapper;
    }

    /**
     * Khi đơn được xác nhận -&gt; trừ tồn kho thực cho từng món.
     */
    @KafkaListener(topics = MenuKafkaTopics.ORDER_CONFIRMED, groupId = "${spring.kafka.consumer.group-id:menu-review-service}")
    public void onOrderConfirmed(String payload) {
        try {
            JsonNode root = objectMapper.readTree(payload);
            JsonNode items = root.path("items");
            for (JsonNode item : items) {
                String dishId = item.path("dishId").asText(null);
                int quantity = item.path("quantity").asInt(0);
                if (dishId != null && quantity > 0) {
                    stockService.decrementStock(dishId, quantity);
                }
            }
        } catch (Exception ex) {
            log.warn("Xử lý order.confirmed thất bại: {}", ex.getMessage());
        }
    }

    /**
     * Khi có booking mới -&gt; chuẩn bị/đảm bảo suất khuyến mãi sẵn sàng (demo: chỉ log).
     */
    @KafkaListener(topics = MenuKafkaTopics.BOOKING_CREATED, groupId = "${spring.kafka.consumer.group-id:menu-review-service}")
    public void onBookingCreated(String payload) {
        log.info("Nhận booking.created để chuẩn bị tồn kho: {}", payload);
    }
}
