package com.booking.gateway.ratelimit;

import com.booking.gateway.config.RateLimitProperties;
import com.booking.gateway.dto.GatewayErrorResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

/**
 * Gateway filter factory áp dụng {@link TokenBucketRateLimiter} cho một route.
 *
 * <p>Tên filter trong cấu hình/route là {@code TokenBucketRateLimiter} (suy ra từ tên class,
 * bỏ hậu tố {@code GatewayFilterFactory}). Có thể dùng trong YAML như sau:</p>
 *
 * <pre>
 * filters:
 *   - name: TokenBucketRateLimiter
 *     args:
 *       name: bookings
 *       capacity: 10
 *       refillRate: 10
 *       requestedTokens: 1
 *       ttlSeconds: 60
 * </pre>
 *
 * <p>Khi Redis gặp sự cố, filter <b>fail-open</b> (cho request đi tiếp) để tránh tự chặn
 * toàn bộ hệ thống vì lỗi hạ tầng phụ trợ.</p>
 */
@Component
public class TokenBucketRateLimiterGatewayFilterFactory
        extends AbstractGatewayFilterFactory<TokenBucketRateLimiterGatewayFilterFactory.Config> {

    private static final Logger log = LoggerFactory.getLogger(TokenBucketRateLimiterGatewayFilterFactory.class);

    public static final String HEADER_REMAINING = "X-RateLimit-Remaining";
    public static final String HEADER_CAPACITY = "X-RateLimit-Capacity";

    private final TokenBucketRateLimiter rateLimiter;
    private final UserOrIpKeyResolver keyResolver;
    private final RateLimitProperties properties;
    private final ObjectMapper objectMapper;

    public TokenBucketRateLimiterGatewayFilterFactory(TokenBucketRateLimiter rateLimiter,
                                                      UserOrIpKeyResolver keyResolver,
                                                      RateLimitProperties properties,
                                                      ObjectMapper objectMapper) {
        super(Config.class);
        this.rateLimiter = rateLimiter;
        this.keyResolver = keyResolver;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> {
            if (!properties.isEnabled()) {
                return chain.filter(exchange);
            }
            TokenBucketConfig bucket = config.toBucketConfig();
            return keyResolver.resolve(exchange)
                    .flatMap(key -> rateLimiter.isAllowed(bucketKey(config, key), bucket))
                    .map(result -> decorate(exchange, config, result))
                    .onErrorResume(error -> {
                        log.warn("Rate limiter unavailable, failing open: {}", error.getMessage());
                        return Mono.just(true);
                    })
                    .flatMap(allowed -> allowed
                            ? chain.filter(exchange)
                            : tooManyRequests(exchange, config));
        };
    }

    /**
     * Ghi các header rate limit lên response và trả về quyết định cho request đi tiếp hay không.
     */
    private boolean decorate(ServerWebExchange exchange, Config config, RateLimitResult result) {
        ServerHttpResponse response = exchange.getResponse();
        response.getHeaders().set(HEADER_REMAINING, Long.toString(result.remainingTokens()));
        response.getHeaders().set(HEADER_CAPACITY, Long.toString(config.getCapacity()));
        if (!result.allowed()) {
            response.getHeaders().set("Retry-After", "1");
        }
        return result.allowed();
    }

    private String bucketKey(Config config, String callerKey) {
        return "ratelimit:" + config.getName() + ":" + callerKey;
    }

    private Mono<Void> tooManyRequests(ServerWebExchange exchange, Config config) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        GatewayErrorResponse body = GatewayErrorResponse.of(
                "RATE_LIMITED",
                "Bạn đã gửi quá nhiều yêu cầu cho '%s' (tối đa %d yêu cầu, nạp lại %d/giây). Vui lòng thử lại sau."
                        .formatted(config.getName(), config.getCapacity(), config.getRefillRate()));
        DataBuffer buffer = response.bufferFactory().wrap(serialize(body));
        return response.writeWith(Mono.just(buffer));
    }

    private byte[] serialize(GatewayErrorResponse body) {
        try {
            return objectMapper.writeValueAsBytes(body);
        } catch (JsonProcessingException e) {
            return "{\"success\":false,\"error\":{\"code\":\"RATE_LIMITED\",\"message\":\"Too Many Requests\"}}"
                    .getBytes(StandardCharsets.UTF_8);
        }
    }

    /**
     * Cấu hình bucket cho filter (bind từ args trong YAML hoặc dựng bằng code).
     */
    public static class Config {
        private String name = "default";
        private long capacity = 10;
        private long refillRate = 10;
        private long requestedTokens = 1;
        private long ttlSeconds = 60;

        public Config() {
        }

        public static Config from(String name, RateLimitProperties.Limit limit) {
            Config config = new Config();
            config.setName(name);
            config.setCapacity(limit.getCapacity());
            config.setRefillRate(limit.getRefillRate());
            config.setRequestedTokens(limit.getRequestedTokens());
            config.setTtlSeconds(limit.getTtlSeconds());
            return config;
        }

        public TokenBucketConfig toBucketConfig() {
            return new TokenBucketConfig(capacity, refillRate, requestedTokens, ttlSeconds);
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public long getCapacity() {
            return capacity;
        }

        public void setCapacity(long capacity) {
            this.capacity = capacity;
        }

        public long getRefillRate() {
            return refillRate;
        }

        public void setRefillRate(long refillRate) {
            this.refillRate = refillRate;
        }

        public long getRequestedTokens() {
            return requestedTokens;
        }

        public void setRequestedTokens(long requestedTokens) {
            this.requestedTokens = requestedTokens;
        }

        public long getTtlSeconds() {
            return ttlSeconds;
        }

        public void setTtlSeconds(long ttlSeconds) {
            this.ttlSeconds = ttlSeconds;
        }
    }
}
