package com.booking.ai.config;

import com.booking.ai.AiAssistantProperties;
import com.booking.ai.security.KeycloakTokenProvider;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Kết nối tới MCP server qua streamable-http, kèm access token lấy từ Keycloak
 * (client credentials). Cấu hình thủ công để gắn được header bảo mật — starter MCP
 * mặc định không hỗ trợ OAuth2 client credentials.
 */
@Configuration
@ConditionalOnProperty(prefix = "ai.assistant.mcp", name = "enabled", havingValue = "true",
        matchIfMissing = true)
public class McpClientConfig {

    private static final Logger log = LoggerFactory.getLogger(McpClientConfig.class);

    @Bean(destroyMethod = "close")
    public McpSyncClient mcpSyncClient(AiAssistantProperties properties,
                                       KeycloakTokenProvider tokenProvider) {
        AiAssistantProperties.Mcp mcp = properties.getMcp();
        HttpClientStreamableHttpTransport transport = HttpClientStreamableHttpTransport
                .builder(mcp.getBaseUrl())
                .endpoint(mcp.getEndpoint())
                .connectTimeout(mcp.getConnectTimeout())
                .httpRequestCustomizer((request, method, uri, body, context) -> {
                    String token = tokenProvider.getAccessToken();
                    if (token != null && !token.isBlank()) {
                        request.header("Authorization", "Bearer " + token);
                    }
                })
                .build();

        McpSyncClient client = McpClient.sync(transport)
                .requestTimeout(mcp.getRequestTimeout())
                .clientInfo(new McpSchema.Implementation("ai-assistant-service", "1.0.0"))
                .build();

        if (mcp.isInitializeOnStartup()) {
            try {
                client.initialize();
                log.info("Đã kết nối MCP server {} ({} tool)", mcp.getBaseUrl(), toolCount(client));
            } catch (Exception ex) {
                log.warn("Chưa kết nối được MCP server {}: {}. Service vẫn khởi động, "
                        + "tool sẽ được thử lại khi có request.", mcp.getBaseUrl(), ex.getMessage());
            }
        }
        return client;
    }

    @Bean
    public ToolCallbackProvider mcpToolCallbackProvider(McpSyncClient mcpSyncClient) {
        return SyncMcpToolCallbackProvider.builder()
                .addMcpClient(mcpSyncClient)
                .build();
    }

    private int toolCount(McpSyncClient client) {
        try {
            return client.listTools().tools().size();
        } catch (Exception ex) {
            return 0;
        }
    }
}
