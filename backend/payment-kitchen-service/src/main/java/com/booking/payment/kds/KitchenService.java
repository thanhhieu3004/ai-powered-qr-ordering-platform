package com.booking.payment.kds;

import com.booking.common.exception.BusinessException;
import com.booking.payment.domain.KitchenOrder;
import com.booking.payment.domain.KitchenOrderItem;
import com.booking.payment.domain.KitchenOrderStatus;
import com.booking.payment.messaging.PaymentKafkaTopics;
import com.booking.payment.repository.KitchenOrderRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Nghiệp vụ bếp: tạo đơn bếp từ order.confirmed, đổi trạng thái, đẩy SSE + Kafka.
 */
@Service
public class KitchenService {

    private static final Logger log = LoggerFactory.getLogger(KitchenService.class);

    private final KitchenOrderRepository kitchenOrderRepository;
    private final KdsSseRegistry sseRegistry;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public KitchenService(KitchenOrderRepository kitchenOrderRepository,
                          KdsSseRegistry sseRegistry,
                          KafkaTemplate<String, String> kafkaTemplate,
                          ObjectMapper objectMapper) {
        this.kitchenOrderRepository = kitchenOrderRepository;
        this.sseRegistry = sseRegistry;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public KitchenOrder createFromOrder(UUID orderId, Long tableId, String kitchenId, List<OrderItemInput> items) {
        KitchenOrder existing = kitchenOrderRepository.findByOrderId(orderId).orElse(null);
        if (existing != null) {
            return existing;
        }
        KitchenOrder kitchenOrder = new KitchenOrder(orderId, tableId, kitchenId);
        items.forEach(item -> kitchenOrder.addItem(
                new KitchenOrderItem(item.dishId(), item.dishName(), item.quantity(), item.note())));
        kitchenOrderRepository.save(kitchenOrder);

        sseRegistry.broadcast(kitchenId, event("ORDER_NEW", kitchenOrder, "Đơn mới vào bếp"));
        publish(PaymentKafkaTopics.KITCHEN_ORDER_CREATED, kitchenOrder);
        return kitchenOrder;
    }

    @Transactional
    public KitchenOrder updateStatus(UUID kitchenOrderId, KitchenOrderStatus status) {
        KitchenOrder kitchenOrder = kitchenOrderRepository.findById(kitchenOrderId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy đơn bếp " + kitchenOrderId));
        kitchenOrder.setStatus(status);
        if (status == KitchenOrderStatus.PREPARING && kitchenOrder.getStartedAt() == null) {
            kitchenOrder.setStartedAt(Instant.now());
        }
        if (status == KitchenOrderStatus.READY) {
            kitchenOrder.setCompletedAt(Instant.now());
        }
        kitchenOrder.getItems().forEach(item -> item.setStatus(status));
        kitchenOrderRepository.save(kitchenOrder);

        sseRegistry.broadcast(kitchenOrder.getKitchenId(),
                event("ORDER_STATUS", kitchenOrder, "Đơn bếp chuyển sang " + status));
        if (status == KitchenOrderStatus.READY) {
            publish(PaymentKafkaTopics.KITCHEN_FOOD_READY, kitchenOrder);
        }
        return kitchenOrder;
    }

    public List<KitchenOrder> listByKitchen(String kitchenId) {
        return kitchenOrderRepository.findByKitchenIdAndStatusInOrderByCreatedAtAsc(kitchenId,
                List.of(KitchenOrderStatus.NEW, KitchenOrderStatus.PREPARING));
    }

    private Map<String, Object> event(String type, KitchenOrder kitchenOrder, String message) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", type);
        payload.put("kitchenOrderId", kitchenOrder.getId());
        payload.put("orderId", kitchenOrder.getOrderId());
        payload.put("tableId", kitchenOrder.getTableId());
        payload.put("status", kitchenOrder.getStatus());
        payload.put("message", message);
        payload.put("items", kitchenOrder.getItems().stream()
                .map(item -> Map.of("dishName", item.getDishName(), "quantity", item.getQuantity(),
                        "note", item.getNote() == null ? "" : item.getNote()))
                .toList());
        return payload;
    }

    private void publish(String topic, KitchenOrder kitchenOrder) {
        try {
            kafkaTemplate.send(topic, kitchenOrder.getId().toString(), objectMapper.writeValueAsString(event(
                    topic, kitchenOrder, "kitchen event")));
        } catch (Exception e) {
            log.warn("Không gửi được event {}: {}", topic, e.getMessage());
        }
    }

    public record OrderItemInput(String dishId, String dishName, int quantity, String note) {
    }
}
