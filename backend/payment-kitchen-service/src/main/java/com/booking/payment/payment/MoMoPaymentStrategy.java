package com.booking.payment.payment;

import com.booking.payment.config.PaymentProperties;
import com.booking.payment.domain.PaymentMethod;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

/**
 * Cổng MoMo (sandbox): dựng chữ ký HMAC-SHA256 và xác thực callback/IPN.
 */
@Component
public class MoMoPaymentStrategy implements PaymentStrategy {

    private final PaymentProperties.Momo config;

    public MoMoPaymentStrategy(PaymentProperties properties) {
        this.config = properties.getMomo();
    }

    @Override
    public PaymentMethod method() {
        return PaymentMethod.MOMO;
    }

    @Override
    public PaymentInitResult createPayment(PaymentDtos.PayRequest request, UUID transactionId) {
        String orderId = transactionId.toString();
        String requestId = transactionId.toString();
        String orderInfo = request.orderInfo() == null ? "Thanh toan don hang" : request.orderInfo();
        String amount = String.valueOf(request.amount());

        String rawSignature = "accessKey=" + config.getAccessKey()
                + "&amount=" + amount
                + "&extraData="
                + "&ipnUrl=" + config.getIpnUrl()
                + "&orderId=" + orderId
                + "&orderInfo=" + orderInfo
                + "&partnerCode=" + config.getPartnerCode()
                + "&redirectUrl=" + config.getReturnUrl()
                + "&requestId=" + requestId
                + "&requestType=captureWallet";
        String signature = HmacUtils.hmacSha256Hex(config.getSecretKey(), rawSignature);

        // Trong sandbox thật, đây là kết quả POST /create trả về payUrl. Ở đây dựng URL mô phỏng.
        String payUrl = config.getEndpoint() + "?partnerCode=" + config.getPartnerCode()
                + "&orderId=" + orderId + "&requestId=" + requestId
                + "&amount=" + amount + "&signature=" + signature;
        return new PaymentInitResult(payUrl, null);
    }

    @Override
    public CallbackData parseCallback(Map<String, String> params) {
        String rawSignature = "accessKey=" + config.getAccessKey()
                + "&amount=" + value(params, "amount")
                + "&extraData=" + value(params, "extraData")
                + "&message=" + value(params, "message")
                + "&orderId=" + value(params, "orderId")
                + "&orderInfo=" + value(params, "orderInfo")
                + "&orderType=" + value(params, "orderType")
                + "&partnerCode=" + value(params, "partnerCode")
                + "&payType=" + value(params, "payType")
                + "&requestId=" + value(params, "requestId")
                + "&responseTime=" + value(params, "responseTime")
                + "&resultCode=" + value(params, "resultCode")
                + "&transId=" + value(params, "transId");
        String expected = HmacUtils.hmacSha256Hex(config.getSecretKey(), rawSignature);
        boolean valid = HmacUtils.constantTimeEquals(expected, params.get("signature"));

        UUID transactionId = parseUuid(value(params, "orderId"));
        boolean success = "0".equals(value(params, "resultCode"));
        String gatewayRef = value(params, "transId");
        long amount = parseLong(value(params, "amount"));
        String message = success ? "Thanh toán thành công" : "Thanh toán thất bại: " + value(params, "message");
        return new CallbackData(valid, success, transactionId, gatewayRef, amount, message);
    }

    private String value(Map<String, String> params, String key) {
        String value = params.get(key);
        return value == null ? "" : value;
    }

    private UUID parseUuid(String value) {
        try {
            return value == null || value.isEmpty() ? null : UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private long parseLong(String value) {
        try {
            return value == null || value.isEmpty() ? 0L : Long.parseLong(value);
        } catch (NumberFormatException e) {
            return 0L;
        }
    }
}
