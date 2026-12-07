package com.booking.gateway;

import com.booking.gateway.config.RateLimitProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * API Gateway: điểm vào duy nhất của hệ thống.
 *
 * <ul>
 *   <li>JWT Resource Server (Keycloak) - xác thực &amp; relay danh tính xuống service</li>
 *   <li>Redis Token Bucket rate limiting (Lua script atomic) theo route</li>
 *   <li>Resilience4j Circuit Breaker + Retry, fallback 503 thân thiện</li>
 *   <li>Định tuyến động qua Eureka ({@code lb://service-id}) + discovery locator</li>
 * </ul>
 */
@SpringBootApplication
@EnableDiscoveryClient
@EnableConfigurationProperties(RateLimitProperties.class)
public class ApiGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
