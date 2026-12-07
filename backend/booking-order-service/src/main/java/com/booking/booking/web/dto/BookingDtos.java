package com.booking.booking.web.dto;

import com.booking.booking.domain.BookingStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.UUID;

/**
 * DTO cho API đặt bàn.
 */
public final class BookingDtos {

    private BookingDtos() {
    }

    public record CreateBookingRequest(
            @NotNull(message = "tableId không được để trống") Long tableId,
            @NotBlank(message = "customerPhone không được để trống") String customerPhone,
            @NotBlank(message = "customerName không được để trống") String customerName,
            @NotNull(message = "partySize không được để trống")
            @Min(value = 1, message = "partySize tối thiểu 1")
            @Max(value = 50, message = "partySize tối đa 50") Integer partySize,
            @NotNull(message = "startTime không được để trống") Instant startTime,
            @NotNull(message = "endTime không được để trống") Instant endTime,
            String note) {
    }

    public record BookingResponse(
            UUID id,
            Long tableId,
            String customerPhone,
            String customerName,
            Integer partySize,
            Instant startTime,
            Instant endTime,
            BookingStatus status,
            String note,
            Instant createdAt) {
    }
}
