package com.booking.mcp.client;

import com.booking.common.dto.ApiResponse;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.UUID;

/**
 * Gọi booking-order-service qua REST.
 */
@Component
public class BookingOrderClient {

    private final RestClient restClient;

    public BookingOrderClient(@Value("${clients.booking-order.base-url:http://localhost:8081}") String baseUrl) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
    }

    /** Tra cứu bàn theo mã QR (khách quét QR để gọi món). */
    public TableDto findTableByQr(String qrCode) {
        ApiResponse<TableDto> response = restClient.get()
                .uri("/api/tables/by-qr/{qrCode}", qrCode)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                });
        return response == null ? null : response.data();
    }

    public OrderStatusDto getOrderStatus(String orderId) {
        ApiResponse<OrderStatusDto> response = restClient.get()
                .uri("/api/orders/{id}", orderId)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                });
        return response == null ? null : response.data();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TableDto(Long id, String number, int capacity, String status, UUID qrCode, String qrCodeUrl) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record OrderStatusDto(UUID id, Long tableId, String status, long totalAmount) {
    }
}
