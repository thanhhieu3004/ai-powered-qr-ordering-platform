package com.booking.ai.security;

import com.booking.ai.AiAssistantProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;

/**
 * Lấy access token từ Keycloak bằng OAuth2 <b>client credentials</b> và cache tới khi gần hết hạn.
 *
 * <p>Token được gắn vào header {@code Authorization} của mọi request MCP tới
 * {@code mcp-server-service}.</p>
 */
@Component
public class KeycloakTokenProvider {

    private static final Logger log = LoggerFactory.getLogger(KeycloakTokenProvider.class);
    private static final Duration REFRESH_SKEW = Duration.ofSeconds(30);
    private static final Duration FAILURE_COOLDOWN = Duration.ofSeconds(10);

    private final AiAssistantProperties.Auth config;
    private final RestClient restClient;

    private String cachedToken;
    private Instant refreshAt = Instant.EPOCH;
    private Instant nextAttemptAt = Instant.EPOCH;

    public KeycloakTokenProvider(AiAssistantProperties properties) {
        this.config = properties.getMcp().getAuth();
        this.restClient = RestClient.builder().build();
    }

    /**
     * @return access token hợp lệ, hoặc {@code null} nếu tắt auth / không lấy được token.
     */
    public synchronized String getAccessToken() {
        if (!config.isEnabled()) {
            return null;
        }
        Instant now = Instant.now();
        if (cachedToken != null && now.isBefore(refreshAt)) {
            return cachedToken;
        }
        if (now.isBefore(nextAttemptAt)) {
            return cachedToken;
        }
        try {
            TokenResponse response = requestToken();
            if (response == null || response.access_token() == null || response.access_token().isBlank()) {
                throw new IllegalStateException("Keycloak trả về token rỗng");
            }
            long expiresIn = response.expires_in() == null ? 60 : response.expires_in();
            cachedToken = response.access_token();
            refreshAt = now.plusSeconds(Math.max(5, expiresIn)).minus(REFRESH_SKEW);
            nextAttemptAt = Instant.EPOCH;
            log.debug("Đã lấy access token mới từ Keycloak, hết hạn sau {}s", expiresIn);
            return cachedToken;
        } catch (Exception ex) {
            cachedToken = null;
            nextAttemptAt = now.plus(FAILURE_COOLDOWN);
            log.warn("Không lấy được token client-credentials từ Keycloak ({}): {}",
                    config.getTokenUri(), ex.getMessage());
            return null;
        }
    }

    private TokenResponse requestToken() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", config.getClientId());
        form.add("client_secret", config.getClientSecret());
        if (config.getScope() != null && !config.getScope().isBlank()) {
            form.add("scope", config.getScope());
        }
        return restClient.post()
                .uri(config.getTokenUri())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(TokenResponse.class);
    }

    record TokenResponse(String access_token, String token_type, Long expires_in) {
    }
}
