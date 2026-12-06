package com.booking.payment.payment;

import com.booking.payment.domain.PaymentMethod;
import com.booking.payment.domain.PaymentStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public final class PaymentDtos {

    private PaymentDtos() {
    }

    public record PayRequest(
            @NotNull(message = "method không được để trống") PaymentMethod method,
            @Min(value = 1, message = "amount phải lớn hơn 0") long amount,
            UUID bookingId,
            UUID orderId,
            String orderInfo) {
    }

    public record PayResponse(
            UUID transactionId,
            PaymentMethod method,
            PaymentStatus status,
            long amount,
            String payUrl,
            String gatewayRef,
            boolean reused) {
    }

    public record TransactionResponse(
            UUID transactionId,
            PaymentMethod method,
            PaymentStatus status,
            long amount,
            String gatewayRef,
            String payUrl) {
    }

    public record CallbackAck(String code, String message) {
    }
}
