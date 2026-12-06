package com.booking.payment.payment;

import com.booking.payment.domain.PaymentMethod;

import java.util.Map;
import java.util.UUID;

/**
 * Hợp đồng cho từng cổng thanh toán (Strategy Pattern).
 */
public interface PaymentStrategy {

    PaymentMethod method();

    /**
     * Tạo yêu cầu thanh toán: dựng URL thanh toán + mã tham chiếu cổng.
     */
    PaymentInitResult createPayment(PaymentDtos.PayRequest request, UUID transactionId);

    /**
     * Xác thực chữ ký và đọc thông tin từ callback/IPN.
     */
    CallbackData parseCallback(Map<String, String> params);

    record PaymentInitResult(String payUrl, String gatewayRef) {
    }

    record CallbackData(boolean valid, boolean success, UUID transactionId, String gatewayRef, long amount,
                        String message) {
    }
}
