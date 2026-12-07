package com.booking.payment;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.scheduling.annotation.EnableScheduling;

import com.booking.payment.config.PaymentProperties;

/**
 * Payment-Kitchen Service.
 *
 * <ul>
 *   <li>Payment theo Strategy Pattern (VNPay / MoMo) + idempotency (Redis)</li>
 *   <li>Callback/IPN xác thực chữ ký, cập nhật giao dịch, phát Kafka</li>
 *   <li>Kitchen Display System (KDS) đẩy event realtime qua SSE</li>
 * </ul>
 */
@SpringBootApplication(scanBasePackages = {"com.booking.payment", "com.booking.common"})
@EnableDiscoveryClient
@EnableScheduling
@EnableConfigurationProperties(PaymentProperties.class)
public class PaymentKitchenApplication {

    public static void main(String[] args) {
        SpringApplication.run(PaymentKitchenApplication.class, args);
    }
}
