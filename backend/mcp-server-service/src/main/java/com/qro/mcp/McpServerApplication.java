package com.qro.mcp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * MCP Server (Level 3): cung cấp Tools/Resources/Prompts cho AI client qua giao thức MCP.
 *
 * <p>Bảo vệ bằng OAuth2 Resource Server (Keycloak, client credentials). Các tool gọi
 * ngược sang order-service và menu-review-service qua REST.</p>
 */
@SpringBootApplication(scanBasePackages = {"com.qro.mcp", "com.qro.common"})
@EnableDiscoveryClient
public class McpServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(McpServerApplication.class, args);
    }
}
