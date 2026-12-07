package com.booking.mcp.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Bảo vệ endpoint MCP {@code /mcp} bằng JWT của Keycloak.
 *
 * <p>Yêu cầu scope {@code mcp:read} hoặc {@code mcp:write} (client credentials). Có thể tắt
 * bằng {@code mcp.security.enabled=false} khi chạy smoke test.</p>
 */
@Configuration
@EnableWebSecurity
@EnableConfigurationProperties(McpSecurityProperties.class)
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, McpSecurityProperties properties)
            throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers("/actuator/health/**", "/actuator/info").permitAll();
                    if (!properties.isEnabled()) {
                        auth.anyRequest().permitAll();
                    } else {
                        auth.requestMatchers("/mcp", "/mcp/**")
                                .hasAnyAuthority("SCOPE_mcp:read", "SCOPE_mcp:write");
                        auth.anyRequest().authenticated();
                    }
                })
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()));
        return http.build();
    }

    /**
     * Map claim {@code scope}/{@code scp} thành authority {@code SCOPE_...}.
     */
    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter scopes = new JwtGrantedAuthoritiesConverter();
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(scopes);
        return converter;
    }
}
