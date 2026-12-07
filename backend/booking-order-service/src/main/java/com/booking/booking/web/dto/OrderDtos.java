package com.booking.booking.web.dto;

import com.booking.booking.domain.OrderItemStatus;
import com.booking.booking.domain.OrderStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * DTO cho API gọi món.
 */
public final class OrderDtos {

    private OrderDtos() {
    }

    public record CreateOrderRequest(
            UUID bookingId,
            @NotNull(message = "tableId không được để trống") Long tableId) {
    }

    public record AddOrderItemRequest(
            @NotBlank(message = "dishId không được để trống") String dishId,
            @Min(value = 1, message = "quantity tối thiểu 1")
            @Max(value = 99, message = "quantity tối đa 99") int quantity,
            String note) {
    }

    public record OrderItemResponse(
            String dishId,
            String dishName,
            int quantity,
            long unitPrice,
            OrderItemStatus status,
            String note) {
    }

    public record OrderResponse(
            UUID id,
            UUID bookingId,
            Long tableId,
            OrderStatus status,
            long totalAmount,
            List<OrderItemResponse> items,
            Instant createdAt,
            Instant updatedAt) {
    }
}
