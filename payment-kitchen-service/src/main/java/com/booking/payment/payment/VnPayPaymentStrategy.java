package com.booking.payment.payment;

import com.booking.payment.config.PaymentProperties;
import com.booking.payment.domain.PaymentMethod;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Cổng VNPay (sandbox): dựng URL thanh toán + xác thực chữ ký HMAC-SHA512.
 */
@Component
public class VnPayPaymentStrategy implements PaymentStrategy {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final PaymentProperties.Vnpay config;

    public VnPayPaymentStrategy(PaymentProperties properties) {
        this.config = properties.getVnpay();
    }

    @Override
    public PaymentMethod method() {
        return PaymentMethod.VNPAY;
    }

    @Override
    public PaymentInitResult createPayment(PaymentDtos.PayRequest request, UUID transactionId) {
        Map<String, String> params = new TreeMap<>();
        params.put("vnp_Version", "2.1.0");
        params.put("vnp_Command", "pay");
        params.put("vnp_TmnCode", config.getTmnCode());
        params.put("vnp_Amount", String.valueOf(request.amount() * 100));
        params.put("vnp_CurrCode", "VND");
        params.put("vnp_TxnRef", transactionId.toString());
        params.put("vnp_OrderInfo", request.orderInfo() == null ? "Thanh toan don hang" : request.orderInfo());
        params.put("vnp_OrderType", "other");
        params.put("vnp_Locale", "vn");
        params.put("vnp_ReturnUrl", config.getReturnUrl());
        params.put("vnp_IpAddr", "127.0.0.1");
        params.put("vnp_CreateDate", LocalDateTime.now().format(DATE_FORMAT));

        String hashData = buildQuery(params);
        String secureHash = HmacUtils.hmacSha512Hex(config.getHashSecret(), hashData);
        String payUrl = config.getPayUrl() + "?" + hashData + "&vnp_SecureHash=" + secureHash;
        return new PaymentInitResult(payUrl, null);
    }

    @Override
    public CallbackData parseCallback(Map<String, String> rawParams) {
        Map<String, String> params = new TreeMap<>(rawParams);
        String secureHash = params.remove("vnp_SecureHash");
        params.remove("vnp_SecureHashType");

        String expected = HmacUtils.hmacSha512Hex(config.getHashSecret(), buildQuery(params));
        boolean valid = HmacUtils.constantTimeEquals(expected, secureHash);

        UUID transactionId = parseUuid(params.get("vnp_TxnRef"));
        boolean success = "00".equals(params.get("vnp_ResponseCode"));
        String gatewayRef = params.get("vnp_TransactionNo");
        long amount = parseLong(params.get("vnp_Amount")) / 100;
        String message = success ? "Thanh toán thành công" : "Thanh toán thất bại: " + params.get("vnp_ResponseCode");
        return new CallbackData(valid, success, transactionId, gatewayRef, amount, message);
    }

    private String buildQuery(Map<String, String> params) {
        StringBuilder builder = new StringBuilder();
        for (Map.Entry<String, String> entry : params.entrySet()) {
            if (entry.getValue() == null || entry.getValue().isEmpty()) {
                continue;
            }
            if (!builder.isEmpty()) {
                builder.append('&');
            }
            builder.append(entry.getKey()).append('=').append(urlEncode(entry.getValue()));
        }
        return builder.toString();
    }

    private String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private UUID parseUuid(String value) {
        try {
            return value == null ? null : UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private long parseLong(String value) {
        try {
            return value == null ? 0L : Long.parseLong(value);
        } catch (NumberFormatException e) {
            return 0L;
        }
    }
}
