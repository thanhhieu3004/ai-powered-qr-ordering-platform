package com.booking.payment.payment;

import com.booking.payment.config.PaymentProperties;
import com.booking.payment.domain.PaymentMethod;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentSignatureTest {

    private final PaymentProperties properties = new PaymentProperties();
    private final VnPayPaymentStrategy vnpay = new VnPayPaymentStrategy(properties);
    private final MoMoPaymentStrategy momo = new MoMoPaymentStrategy(properties);

    @Test
    void vnpayPayUrlIsSignedAndVerifiable() {
        UUID transactionId = UUID.randomUUID();
        PaymentStrategy.PaymentInitResult init = vnpay.createPayment(
                new PaymentDtos.PayRequest(PaymentMethod.VNPAY, 100_000, null, null, "test"), transactionId);

        Map<String, String> params = parseQuery(init.payUrl());
        assertThat(params).containsKey("vnp_SecureHash");

        PaymentStrategy.CallbackData data = vnpay.parseCallback(params);
        assertThat(data.valid()).isTrue();
        assertThat(data.transactionId()).isEqualTo(transactionId);
        assertThat(data.amount()).isEqualTo(100_000);
    }

    @Test
    void vnpayDetectsTamperedSignature() {
        UUID transactionId = UUID.randomUUID();
        Map<String, String> params = parseQuery(vnpay.createPayment(
                new PaymentDtos.PayRequest(PaymentMethod.VNPAY, 50_000, null, null, "test"), transactionId).payUrl());
        params.put("vnp_Amount", "999999999");

        assertThat(vnpay.parseCallback(params).valid()).isFalse();
    }

    @Test
    void momoCallbackSignatureVerified() {
        UUID transactionId = UUID.randomUUID();
        PaymentProperties.Momo config = properties.getMomo();

        Map<String, String> params = new TreeMap<>();
        params.put("partnerCode", config.getPartnerCode());
        params.put("orderId", transactionId.toString());
        params.put("requestId", transactionId.toString());
        params.put("amount", "100000");
        params.put("orderInfo", "test");
        params.put("orderType", "momo_wallet");
        params.put("transId", "987654");
        params.put("resultCode", "0");
        params.put("message", "Successful");
        params.put("payType", "qr");
        params.put("responseTime", "1700000000000");
        params.put("extraData", "");

        String raw = "accessKey=" + config.getAccessKey()
                + "&amount=" + params.get("amount")
                + "&extraData="
                + "&message=" + params.get("message")
                + "&orderId=" + params.get("orderId")
                + "&orderInfo=" + params.get("orderInfo")
                + "&orderType=" + params.get("orderType")
                + "&partnerCode=" + params.get("partnerCode")
                + "&payType=" + params.get("payType")
                + "&requestId=" + params.get("requestId")
                + "&responseTime=" + params.get("responseTime")
                + "&resultCode=" + params.get("resultCode")
                + "&transId=" + params.get("transId");
        params.put("signature", HmacUtils.hmacSha256Hex(config.getSecretKey(), raw));

        PaymentStrategy.CallbackData data = momo.parseCallback(params);
        assertThat(data.valid()).isTrue();
        assertThat(data.success()).isTrue();
        assertThat(data.transactionId()).isEqualTo(transactionId);
        assertThat(data.gatewayRef()).isEqualTo("987654");
    }

    private Map<String, String> parseQuery(String url) {
        String query = url.substring(url.indexOf('?') + 1);
        Map<String, String> params = new LinkedHashMap<>();
        for (String pair : query.split("&")) {
            int idx = pair.indexOf('=');
            String value = java.net.URLDecoder.decode(pair.substring(idx + 1), java.nio.charset.StandardCharsets.UTF_8);
            params.put(pair.substring(0, idx), value);
        }
        return params;
    }
}
