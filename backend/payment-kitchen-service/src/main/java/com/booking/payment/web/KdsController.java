package com.booking.payment.web;

import com.booking.common.dto.ApiResponse;
import com.booking.payment.domain.KitchenOrder;
import com.booking.payment.domain.KitchenOrderStatus;
import com.booking.payment.kds.KdsSseRegistry;
import com.booking.payment.kds.KitchenService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Kitchen Display System: SSE stream + thao tác trạng thái đơn bếp.
 */
@RestController
@RequestMapping("/api/kds")
public class KdsController {

    private final KdsSseRegistry sseRegistry;
    private final KitchenService kitchenService;

    public KdsController(KdsSseRegistry sseRegistry, KitchenService kitchenService) {
        this.sseRegistry = sseRegistry;
        this.kitchenService = kitchenService;
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestParam(defaultValue = "KITCHEN-1") String kitchenId) {
        return sseRegistry.register(kitchenId);
    }

    @GetMapping("/orders")
    public ApiResponse<List<KdsOrder>> orders(@RequestParam(defaultValue = "KITCHEN-1") String kitchenId) {
        return ApiResponse.ok(kitchenService.listByKitchen(kitchenId).stream().map(KdsController::toView).toList());
    }

    @PostMapping("/orders/{id}/status")
    public ApiResponse<KdsOrder> updateStatus(@PathVariable UUID id, @RequestParam KitchenOrderStatus status) {
        return ApiResponse.ok(toView(kitchenService.updateStatus(id, status)));
    }

    private static KdsOrder toView(KitchenOrder order) {
        List<KdsItem> items = order.getItems().stream()
                .map(item -> new KdsItem(item.getDishName(), item.getQuantity(), item.getNote(), item.getStatus()))
                .toList();
        return new KdsOrder(order.getId(), order.getOrderId(), order.getTableId(), order.getKitchenId(),
                order.getStatus(), items, order.getCreatedAt());
    }

    public record KdsItem(String dishName, int quantity, String note, KitchenOrderStatus status) {
    }

    public record KdsOrder(UUID id, UUID orderId, Long tableId, String kitchenId, KitchenOrderStatus status,
                           List<KdsItem> items, Instant createdAt) {
    }
}
