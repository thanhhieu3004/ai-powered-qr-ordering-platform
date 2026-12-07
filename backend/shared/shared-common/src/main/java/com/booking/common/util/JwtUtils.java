package com.booking.common.util;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Đọc thông tin user từ JWT trong SecurityContext (Keycloak realm roles).
 */
public final class JwtUtils {

    private static final String REALM_ACCESS = "realm_access";
    private static final String ROLES = "roles";

    private JwtUtils() {
    }

    public static Optional<Jwt> currentJwt() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            return Optional.of(jwt);
        }
        return Optional.empty();
    }

    public static Optional<String> currentUserId() {
        return currentJwt().map(Jwt::getSubject);
    }

    public static List<String> currentRoles() {
        return currentJwt()
                .map(JwtUtils::extractRealmRoles)
                .orElseGet(List::of);
    }

    @SuppressWarnings("unchecked")
    private static List<String> extractRealmRoles(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaim(REALM_ACCESS);
        if (realmAccess == null) {
            return List.of();
        }
        Object roles = realmAccess.get(ROLES);
        if (roles instanceof Collection<?> collection) {
            return collection.stream().map(String::valueOf).toList();
        }
        return List.of();
    }
}
