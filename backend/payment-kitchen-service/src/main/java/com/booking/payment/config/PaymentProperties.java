package com.booking.payment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Cấu hình cổng thanh toán (sandbox) - bind từ {@code payment.*}.
 */
@ConfigurationProperties(prefix = "payment")
public class PaymentProperties {

    /** TTL cache idempotency (giây). */
    private long idempotencyTtlSeconds = 86400L;

    private Vnpay vnpay = new Vnpay();
    private Momo momo = new Momo();

    public long getIdempotencyTtlSeconds() {
        return idempotencyTtlSeconds;
    }

    public void setIdempotencyTtlSeconds(long idempotencyTtlSeconds) {
        this.idempotencyTtlSeconds = idempotencyTtlSeconds;
    }

    public Vnpay getVnpay() {
        return vnpay;
    }

    public void setVnpay(Vnpay vnpay) {
        this.vnpay = vnpay;
    }

    public Momo getMomo() {
        return momo;
    }

    public void setMomo(Momo momo) {
        this.momo = momo;
    }

    public static class Vnpay {
        private String tmnCode = "DEMO01";
        private String hashSecret = "demo-vnpay-secret";
        private String payUrl = "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html";
        private String returnUrl = "http://localhost:8083/api/payment/vnpay/return";

        public String getTmnCode() {
            return tmnCode;
        }

        public void setTmnCode(String tmnCode) {
            this.tmnCode = tmnCode;
        }

        public String getHashSecret() {
            return hashSecret;
        }

        public void setHashSecret(String hashSecret) {
            this.hashSecret = hashSecret;
        }

        public String getPayUrl() {
            return payUrl;
        }

        public void setPayUrl(String payUrl) {
            this.payUrl = payUrl;
        }

        public String getReturnUrl() {
            return returnUrl;
        }

        public void setReturnUrl(String returnUrl) {
            this.returnUrl = returnUrl;
        }
    }

    public static class Momo {
        private String partnerCode = "MOMO_DEMO";
        private String accessKey = "demo-access-key";
        private String secretKey = "demo-secret-key";
        private String endpoint = "https://test-payment.momo.vn/v2/gateway/api/create";
        private String returnUrl = "http://localhost:8083/api/payment/momo/return";
        private String ipnUrl = "http://localhost:8083/api/payment/momo/ipn";

        public String getPartnerCode() {
            return partnerCode;
        }

        public void setPartnerCode(String partnerCode) {
            this.partnerCode = partnerCode;
        }

        public String getAccessKey() {
            return accessKey;
        }

        public void setAccessKey(String accessKey) {
            this.accessKey = accessKey;
        }

        public String getSecretKey() {
            return secretKey;
        }

        public void setSecretKey(String secretKey) {
            this.secretKey = secretKey;
        }

        public String getEndpoint() {
            return endpoint;
        }

        public void setEndpoint(String endpoint) {
            this.endpoint = endpoint;
        }

        public String getReturnUrl() {
            return returnUrl;
        }

        public void setReturnUrl(String returnUrl) {
            this.returnUrl = returnUrl;
        }

        public String getIpnUrl() {
            return ipnUrl;
        }

        public void setIpnUrl(String ipnUrl) {
            this.ipnUrl = ipnUrl;
        }
    }
}
