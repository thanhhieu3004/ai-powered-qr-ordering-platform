package com.booking.gateway.security;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityHeaderGlobalFilterTest {

    private final SecurityHeaderGlobalFilter filter = new SecurityHeaderGlobalFilter();

    @Test
    void relaysIdentityFromJwt() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .subject("user-123")
                .claim("realm_access", Map.of("roles", List.of("ADMIN", "WAITER")))
                .claim("scope", "mcp:read mcp:write")
                .build();
        JwtAuthenticationToken auth = new JwtAuthenticationToken(jwt, List.of());

        ServerWebExchange exchange = MockServerWebExchange.builder(MockServerHttpRequest.get("/api/bookings").build())
                .principal(auth)
                .build();

        AtomicReference<ServerWebExchange> captured = new AtomicReference<>();
        GatewayFilterChain chain = current -> {
            captured.set(current);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        HttpHeaders headers = captured.get().getRequest().getHeaders();
        assertThat(headers.getFirst(SecurityHeaderGlobalFilter.HEADER_USER_ID)).isEqualTo("user-123");
        assertThat(headers.getFirst(SecurityHeaderGlobalFilter.HEADER_USER_ROLES)).isEqualTo("ADMIN,WAITER");
        assertThat(headers.getFirst(SecurityHeaderGlobalFilter.HEADER_USER_SCOPES)).isEqualTo("mcp:read,mcp:write");
    }

    @Test
    void stripsSpoofedIdentityHeadersWhenAnonymous() {
        ServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/bookings")
                .header(SecurityHeaderGlobalFilter.HEADER_USER_ID, "attacker")
                .header(SecurityHeaderGlobalFilter.HEADER_USER_ROLES, "ADMIN")
                .build());

        AtomicReference<ServerWebExchange> captured = new AtomicReference<>();
        GatewayFilterChain chain = current -> {
            captured.set(current);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        HttpHeaders headers = captured.get().getRequest().getHeaders();
        assertThat(headers.getFirst(SecurityHeaderGlobalFilter.HEADER_USER_ID)).isNull();
        assertThat(headers.getFirst(SecurityHeaderGlobalFilter.HEADER_USER_ROLES)).isNull();
    }
}
