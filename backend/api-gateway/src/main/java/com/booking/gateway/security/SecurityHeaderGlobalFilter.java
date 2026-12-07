package com.booking.gateway.security;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.security.Principal;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Trích xuất danh tính từ JWT và relay xuống các service nội bộ qua header.
 *
 * <ul>
 *   <li>{@code sub}   -&gt; {@code X-User-Id}</li>
 *   <li>realm roles   -&gt; {@code X-User-Roles}</li>
 *   <li>scopes        -&gt; {@code X-User-Scopes}</li>
 * </ul>
 *
 * <p>Header do client gửi lên luôn bị loại bỏ trước khi set lại, tránh giả mạo danh tính.
 * Filter chạy ở mức ưu tiên cao nhất để header sẵn sàng cho các filter phía sau (rate limiter).</p>
 */
@Component
public class SecurityHeaderGlobalFilter implements GlobalFilter, Ordered {

    public static final String HEADER_USER_ID = "X-User-Id";
    public static final String HEADER_USER_ROLES = "X-User-Roles";
    public static final String HEADER_USER_SCOPES = "X-User-Scopes";

    private static final String REALM_ACCESS = "realm_access";
    private static final String ROLE_CLAIM = "roles";
    private static final String SCOPE = "scope";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return exchange.getPrincipal()
                .map(principal -> withIdentity(exchange, principal))
                .switchIfEmpty(Mono.fromSupplier(() -> stripIdentity(exchange)))
                .flatMap(chain::filter);
    }

    private ServerWebExchange withIdentity(ServerWebExchange exchange, Principal principal) {
        ServerHttpRequest request = exchange.getRequest().mutate().headers(headers -> {
            strip(headers);
            headers.set(HEADER_USER_ID, principal.getName());
            List<String> roles = extractRoles(principal);
            if (!roles.isEmpty()) {
                headers.set(HEADER_USER_ROLES, String.join(",", roles));
            }
            List<String> scopes = extractScopes(principal);
            if (!scopes.isEmpty()) {
                headers.set(HEADER_USER_SCOPES, String.join(",", scopes));
            }
        }).build();
        return exchange.mutate().request(request).build();
    }

    private ServerWebExchange stripIdentity(ServerWebExchange exchange) {
        ServerHttpRequest request = exchange.getRequest().mutate().headers(this::strip).build();
        return exchange.mutate().request(request).build();
    }

    private void strip(org.springframework.http.HttpHeaders headers) {
        headers.remove(HEADER_USER_ID);
        headers.remove(HEADER_USER_ROLES);
        headers.remove(HEADER_USER_SCOPES);
    }

    private List<String> extractRoles(Principal principal) {
        if (!(principal instanceof JwtAuthenticationToken jwtAuth)) {
            return principal instanceof org.springframework.security.core.Authentication auth
                    ? auth.getAuthorities().stream()
                            .map(GrantedAuthority::getAuthority)
                            .filter(authority -> authority.startsWith("ROLE_"))
                            .map(authority -> authority.substring("ROLE_".length()))
                            .toList()
                    : List.of();
        }
        Jwt jwt = jwtAuth.getToken();
        Map<String, Object> realmAccess = jwt.getClaim(REALM_ACCESS);
        Set<String> roles = new LinkedHashSet<>();
        if (realmAccess != null && realmAccess.get(ROLE_CLAIM) instanceof Collection<?> collection) {
            collection.forEach(role -> roles.add(String.valueOf(role)));
        }
        return List.copyOf(roles);
    }

    private List<String> extractScopes(Principal principal) {
        if (principal instanceof JwtAuthenticationToken jwtAuth) {
            String scope = jwtAuth.getToken().getClaimAsString(SCOPE);
            if (scope != null && !scope.isBlank()) {
                return List.of(scope.split("\\s+"));
            }
        }
        return List.of();
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }
}
