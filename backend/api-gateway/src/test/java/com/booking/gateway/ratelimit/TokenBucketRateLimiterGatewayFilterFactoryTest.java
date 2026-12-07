package com.booking.gateway.ratelimit;

import com.booking.gateway.config.RateLimitProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TokenBucketRateLimiterGatewayFilterFactoryTest {

    private TokenBucketRateLimiter rateLimiter;
    private UserOrIpKeyResolver keyResolver;
    private RateLimitProperties properties;
    private TokenBucketRateLimiterGatewayFilterFactory factory;

    @BeforeEach
    void setUp() {
        rateLimiter = mock(TokenBucketRateLimiter.class);
        keyResolver = mock(UserOrIpKeyResolver.class);
        properties = new RateLimitProperties();
        properties.setEnabled(true);
        factory = new TokenBucketRateLimiterGatewayFilterFactory(
                rateLimiter, keyResolver, properties, new ObjectMapper().findAndRegisterModules());
    }

    @Test
    void allowsRequestAndSetsRateLimitHeaders() {
        when(keyResolver.resolve(any())).thenReturn(Mono.just("user:1"));
        when(rateLimiter.isAllowed(anyString(), any())).thenReturn(Mono.just(new RateLimitResult(true, 7)));

        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/bookings").build());
        AtomicBoolean chained = new AtomicBoolean(false);
        GatewayFilterChain chain = current -> {
            chained.set(true);
            return Mono.empty();
        };

        GatewayFilter filter = factory.apply(TokenBucketRateLimiterGatewayFilterFactory.Config.from(
                "bookings", properties.limit("bookings")));
        filter.filter(exchange, chain).block();

        assertThat(chained).isTrue();
        assertThat(exchange.getResponse().getHeaders().getFirst(TokenBucketRateLimiterGatewayFilterFactory.HEADER_REMAINING))
                .isEqualTo("7");
        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }

    @Test
    void rejectsRequestWith429WhenBucketEmpty() {
        when(keyResolver.resolve(any())).thenReturn(Mono.just("user:1"));
        when(rateLimiter.isAllowed(anyString(), any())).thenReturn(Mono.just(new RateLimitResult(false, 0)));

        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/bookings").build());
        AtomicBoolean chained = new AtomicBoolean(false);
        GatewayFilterChain chain = current -> {
            chained.set(true);
            return Mono.empty();
        };

        GatewayFilter filter = factory.apply(TokenBucketRateLimiterGatewayFilterFactory.Config.from(
                "bookings", properties.limit("bookings")));
        filter.filter(exchange, chain).block();

        assertThat(chained).isFalse();
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(exchange.getResponse().getHeaders().getFirst("Retry-After")).isEqualTo("1");
        assertThat(exchange.getResponse().getBodyAsString().block()).contains("RATE_LIMITED");
    }

    @Test
    void failsOpenWhenRedisUnavailable() {
        when(keyResolver.resolve(any())).thenReturn(Mono.just("user:1"));
        when(rateLimiter.isAllowed(anyString(), any()))
                .thenReturn(Mono.error(new IllegalStateException("redis down")));

        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/bookings").build());
        AtomicBoolean chained = new AtomicBoolean(false);
        GatewayFilterChain chain = current -> {
            chained.set(true);
            return Mono.empty();
        };

        GatewayFilter filter = factory.apply(TokenBucketRateLimiterGatewayFilterFactory.Config.from(
                "bookings", properties.limit("bookings")));
        filter.filter(exchange, chain).block();

        assertThat(chained).isTrue();
    }
}
