package com.booking.payment.messaging;

import com.booking.payment.kds.KitchenService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Khi booking-order xác nhận đơn -&gt; tạo đơn bếp và đẩy lên KDS.
 */
@Component
public class OrderConfirmedConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderConfirmedConsumer.class);

    private final KitchenService kitchenService;
    private final ObjectMapper objectMapper;
    private final String defaultKitchenId;

    public OrderConfirmedConsumer(KitchenService kitchenService,
                                  ObjectMapper objectMapper,
                                  @Value("${kitchen.default-id:KITCHEN-1}") String defaultKitchenId) {
        this.kitchenService = kitchenService;
        this.objectMapper = objectMapper;
        this.defaultKitchenId = defaultKitchenId;
    }

    @KafkaListener(topics = PaymentKafkaTopics.ORDER_CONFIRMED,
            groupId = "${spring.kafka.consumer.group-id:payment-kitchen-service}")
    public void onOrderConfirmed(String payload) {
        try {
            JsonNode root = objectMapper.readTree(payload);
            UUID orderId = UUID.fromString(root.path("orderId").asText());
            Long tableId = root.hasNonNull("tableId") ? root.get("tableId").asLong() : null;
            List<KitchenService.OrderItemInput> items = new ArrayList<>();
            for (JsonNode item : root.path("items")) {
                items.add(new KitchenService.OrderItemInput(
                        item.path("dishId").asText(),
                        item.path("dishName").asText(),
                        item.path("quantity").asInt(),
                        item.path("note").asText(null)));
            }
            kitchenService.createFromOrder(orderId, tableId, defaultKitchenId, items);
            log.info("Đã tạo đơn bếp cho order {} ({} món)", orderId, items.size());
        } catch (Exception ex) {
            log.warn("Xử lý order.confirmed thất bại: {}", ex.getMessage());
        }
    }
}
