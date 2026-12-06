package com.booking.booking.web;

import com.booking.booking.service.BookingService;
import com.booking.booking.web.dto.BookingDtos;
import com.booking.common.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.UUID;

@RestController
@RequestMapping("/api/bookings")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;

    @PostMapping
    public ApiResponse<BookingDtos.BookingResponse> create(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody BookingDtos.CreateBookingRequest request) {
        return ApiResponse.ok(bookingService.create(request, idempotencyKey));
    }

    @PostMapping("/{id}/checkin")
    public ApiResponse<BookingDtos.BookingResponse> checkIn(@PathVariable UUID id) {
        return ApiResponse.ok(bookingService.checkIn(id));
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<BookingDtos.BookingResponse> cancel(@PathVariable UUID id) {
        return ApiResponse.ok(bookingService.cancel(id));
    }

    @GetMapping("/{id}")
    public ApiResponse<BookingDtos.BookingResponse> get(@PathVariable UUID id) {
        return ApiResponse.ok(bookingService.get(id));
    }

    /**
     * SSE stream trạng thái bàn/đơn realtime cho một booking.
     */
    @GetMapping(value = "/{id}/status", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter status(@PathVariable UUID id) {
        return bookingService.streamStatus(id);
    }
}
