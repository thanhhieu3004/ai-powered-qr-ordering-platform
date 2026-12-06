package com.booking.mcp.client;

import com.booking.common.dto.ApiResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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

    public List<TableDto> findAvailable(String startTime, String endTime, int partySize) {
        ApiResponse<List<TableDto>> response = restClient.get()
                .uri(uriBuilder -> uriBuilder.path("/api/tables/available")
                        .queryParam("startTime", startTime)
                        .queryParam("endTime", endTime)
                        .queryParam("partySize", partySize)
                        .build())
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                });
        return response == null ? List.of() : response.data();
    }

    public BookingDto createBooking(String phone, String name, Long tableId, String startTime,
                                    String endTime, String note, int partySize) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("tableId", tableId);
        body.put("customerPhone", phone);
        body.put("customerName", name);
        body.put("partySize", partySize);
        body.put("startTime", startTime);
        body.put("endTime", endTime);
        body.put("note", note);

        ApiResponse<BookingDto> response = restClient.post()
                .uri("/api/bookings")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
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

    public record TableDto(Long id, String number, int capacity, String status) {
    }

    public record BookingDto(UUID id, Long tableId, String customerPhone, String customerName, int partySize,
                             Instant startTime, Instant endTime, String status, String note) {
    }

    public record OrderStatusDto(UUID id, Long tableId, String status, long totalAmount) {
    }
}
