package com.booking.gateway.config;

import com.booking.gateway.ratelimit.TokenBucketRateLimiterGatewayFilterFactory;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.GatewayFilterSpec;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

/**
 * Định nghĩa route tĩnh cho gateway.
 *
 * <p>Đích đến dùng scheme {@code lb://<service-id>} nên instance được resolve động
 * qua Eureka + Spring Cloud LoadBalancer. Ngoài ra discovery locator (bật trong
 * application.yml) tự tạo route {@code /<service-id>/**} cho mọi service đăng ký.</p>
 *
 * <p>Mỗi route áp dụng: Token Bucket rate limit riêng + Circuit Breaker + Retry (GET).
 * Khi service đích lỗi, Circuit Breaker chuyển sang fallback 503 thân thiện.</p>
 */
@Configuration
public class RouteConfig {

    private static final String BOOKING_ORDER = "lb://booking-order-service";
    private static final String MENU_REVIEW = "lb://menu-review-service";
    private static final String PAYMENT_KITCHEN = "lb://payment-kitchen-service";
    private static final String AI_ASSISTANT = "lb://ai-assistant-service";

    private final TokenBucketRateLimiterGatewayFilterFactory rateLimiter;
    private final RateLimitProperties rateLimitProperties;

    public RouteConfig(TokenBucketRateLimiterGatewayFilterFactory rateLimiter,
                       RateLimitProperties rateLimitProperties) {
        this.rateLimiter = rateLimiter;
        this.rateLimitProperties = rateLimitProperties;
    }

    @Bean
    public RouteLocator gatewayRoutes(RouteLocatorBuilder builder) {
        return builder.routes()
                .route("booking-order-orders", r -> r
                        .path("/api/orders/**")
                        .filters(f -> resilience(rateLimit(f, "orders"), "bookingOrderCB", "booking-order"))
                        .uri(BOOKING_ORDER))
                .route("booking-order-tables", r -> r
                        .path("/api/tables/**")
                        .filters(f -> resilience(rateLimit(f, "tables"), "bookingOrderCB", "booking-order"))
                        .uri(BOOKING_ORDER))
                .route("booking-order-admin-tables", r -> r
                        .path("/api/admin/tables/**")
                        .filters(f -> resilience(rateLimit(f, "tables"), "bookingOrderCB", "booking-order"))
                        .uri(BOOKING_ORDER))
                .route("menu-review-service", r -> r
                        .path("/api/menu/**", "/api/dishes/**", "/api/categories/**",
                                "/api/combos/**")
                        .filters(f -> resilience(rateLimit(f, "menu"), "menuReviewCB", "menu-review"))
                        .uri(MENU_REVIEW))
                .route("payment-kitchen-payment", r -> r
                        .path("/api/payment/**")
                        .filters(f -> resilience(rateLimit(f, "payment"), "paymentKitchenCB", "payment-kitchen"))
                        .uri(PAYMENT_KITCHEN))
                .route("payment-kitchen-kds", r -> r
                        .path("/api/kds/**")
                        .filters(f -> resilience(rateLimit(f, "kds"), "paymentKitchenCB", "payment-kitchen"))
                        .uri(PAYMENT_KITCHEN))
                // Đặt route public TRƯỚC route /api/ai/** để khớp đúng (predicate chỉ định cụ thể hơn).
                .route("ai-assistant-public", r -> r
                        .path("/api/ai/public/**")
                        // SSE: tắt response-timeout 10s toàn cục, dùng chung rate limit "ai".
                        .filters(f -> rateLimit(f, "ai"))
                        .metadata("response-timeout", -1)
                        .uri(AI_ASSISTANT))
                .route("ai-assistant", r -> r
                        .path("/api/ai/**")
                        // SSE: tắt response-timeout 10s toàn cục cho route này, và không bọc
                        // CircuitBreaker/TimeLimiter để stream dài không bị cắt.
                        .filters(f -> rateLimit(f, "ai"))
                        .metadata("response-timeout", -1)
                        .uri(AI_ASSISTANT))
                .build();
    }

    private GatewayFilterSpec rateLimit(GatewayFilterSpec filters, String limitName) {
        GatewayFilter rateLimitFilter =
                rateLimiter.apply(TokenBucketRateLimiterGatewayFilterFactory.Config
                        .from(limitName, rateLimitProperties.limit(limitName)));
        return filters.filter(rateLimitFilter);
    }

    private GatewayFilterSpec resilience(GatewayFilterSpec filters, String circuitBreakerName, String fallbackService) {
        return filters
                .circuitBreaker(config -> config
                        .setName(circuitBreakerName)
                        .setFallbackUri("forward:/fallback/" + fallbackService))
                .retry(config -> config
                        .setRetries(2)
                        .setMethods(HttpMethod.GET)
                        .setStatuses(HttpStatus.BAD_GATEWAY, HttpStatus.SERVICE_UNAVAILABLE,
                                HttpStatus.GATEWAY_TIMEOUT));
    }
}
