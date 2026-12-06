package com.booking.ai;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * AI Assistant (Level 2): ChatClient + MCP client + Redis ChatMemory + SSE streaming.
 *
 * <p>Service này kết nối tới {@code mcp-server-service} bằng MCP streamable-http và xác thực
 * bằng luồng OAuth2 client-credentials của Keycloak. Câu trả lời được stream token-by-token
 * qua {@code text/event-stream}.</p>
 */
@SpringBootApplication(scanBasePackages = {"com.booking.ai", "com.booking.common"})
@EnableConfigurationProperties(AiAssistantProperties.class)
@EnableDiscoveryClient
public class AiAssistantApplication {

    public static void main(String[] args) {
        SpringApplication.run(AiAssistantApplication.class, args);
    }
}
