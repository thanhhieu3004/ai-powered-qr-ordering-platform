package com.booking.booking.web;

import com.booking.booking.service.OrderService;
import com.booking.booking.web.dto.OrderDtos;
import com.booking.common.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    public ApiResponse<OrderDtos.OrderResponse> create(@Valid @RequestBody OrderDtos.CreateOrderRequest request) {
        return ApiResponse.ok(orderService.create(request));
    }

    @PostMapping("/{id}/items")
    public ApiResponse<OrderDtos.OrderResponse> addItem(@PathVariable UUID id,
                                                        @Valid @RequestBody OrderDtos.AddOrderItemRequest request) {
        return ApiResponse.ok(orderService.addItem(id, request));
    }

    @PostMapping("/{id}/confirm")
    public ApiResponse<OrderDtos.OrderResponse> confirm(@PathVariable UUID id) {
        return ApiResponse.ok(orderService.confirm(id));
    }

    @PostMapping("/{id}/prepare")
    public ApiResponse<OrderDtos.OrderResponse> prepare(@PathVariable UUID id) {
        return ApiResponse.ok(orderService.prepare(id));
    }

    @PostMapping("/{id}/ready")
    public ApiResponse<OrderDtos.OrderResponse> ready(@PathVariable UUID id) {
        return ApiResponse.ok(orderService.markReady(id));
    }

    @PostMapping("/{id}/serve")
    public ApiResponse<OrderDtos.OrderResponse> serve(@PathVariable UUID id) {
        return ApiResponse.ok(orderService.serve(id));
    }

    @PostMapping("/{id}/pay")
    public ApiResponse<OrderDtos.OrderResponse> pay(@PathVariable UUID id) {
        return ApiResponse.ok(orderService.pay(id));
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<OrderDtos.OrderResponse> cancel(@PathVariable UUID id) {
        return ApiResponse.ok(orderService.cancel(id));
    }

    @GetMapping("/{id}")
    public ApiResponse<OrderDtos.OrderResponse> get(@PathVariable UUID id) {
        return ApiResponse.ok(orderService.get(id));
    }

    /**
     * Đơn của một bàn - khách quét QR xem lại các đơn đã gọi cho bàn.
     */
    @GetMapping("/by-table/{tableId}")
    public ApiResponse<java.util.List<OrderDtos.OrderResponse>> byTable(@PathVariable Long tableId) {
        return ApiResponse.ok(orderService.findByTable(tableId));
    }
}
