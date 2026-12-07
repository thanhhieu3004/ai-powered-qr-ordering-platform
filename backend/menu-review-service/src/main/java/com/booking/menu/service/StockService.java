package com.booking.menu.service;

import com.booking.menu.domain.Dish;
import com.booking.menu.messaging.MenuKafkaTopics;
import com.booking.menu.repository.DishRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Điều chỉnh tồn kho khi đơn được xác nhận/thanh toán và phát event thay đổi tồn kho.
 */
@Service
public class StockService {

    private static final Logger log = LoggerFactory.getLogger(StockService.class);

    private final DishRepository dishRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public StockService(DishRepository dishRepository,
                        KafkaTemplate<String, String> kafkaTemplate,
                        ObjectMapper objectMapper) {
        this.dishRepository = dishRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * Trừ tồn kho thường (an toàn, không âm).
     */
    @Transactional
    public void decrementStock(String dishId, int quantity) {
        int updated = dishRepository.decrementStock(dishId, quantity);
        if (updated == 0) {
            log.warn("Không đủ tồn kho để trừ: dish={} qty={}", dishId, quantity);
            return;
        }
        Dish dish = dishRepository.findById(dishId).orElse(null);
        if (dish != null) {
            publish(MenuKafkaTopics.DISH_STOCK_CHANGED, dishId, Map.of("dishId", dishId, "stock", dish.getStock()));
        }
    }

    /**
     * Trừ suất khuyến mãi (đã trừ atomic ở Redis trước đó) và phát event khi hết suất.
     */
    @Transactional
    public void decrementPromoStock(String dishId, int quantity) {
        int updated = dishRepository.decrementPromoStock(dishId, quantity);
        if (updated == 0) {
            log.warn("Không đủ suất khuyến mãi: dish={} qty={}", dishId, quantity);
            return;
        }
        Dish dish = dishRepository.findById(dishId).orElse(null);
        if (dish == null) {
            return;
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("dishId", dishId);
        payload.put("promoStock", dish.getPromoStock());
        publish(MenuKafkaTopics.DISH_STOCK_CHANGED, dishId, payload);
        if (dish.getPromoStock() <= 0) {
            publish(MenuKafkaTopics.PROMO_STOCK_DEPLETED, dishId, Map.of("dishId", dishId));
        }
    }

    private void publish(String topic, String key, Object payload) {
        try {
            kafkaTemplate.send(topic, key, objectMapper.writeValueAsString(payload));
        } catch (JsonProcessingException e) {
            log.warn("Không thể serialize payload cho topic {}: {}", topic, e.getMessage());
        }
    }
}
