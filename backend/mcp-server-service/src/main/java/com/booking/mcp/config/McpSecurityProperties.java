package com.booking.mcp.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Cấu hình bảo mật cho MCP server. Có thể tắt khi chạy smoke test cục bộ.
 */
@ConfigurationProperties(prefix = "mcp.security")
public class McpSecurityProperties {

    private boolean enabled = true;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
}
