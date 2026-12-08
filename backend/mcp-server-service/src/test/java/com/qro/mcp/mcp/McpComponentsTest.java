package com.qro.mcp.mcp;

import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class McpComponentsTest {

    @Test
    void comboPromptBuildsUserMessage() {
        RestaurantMcpPrompts prompts = new RestaurantMcpPrompts();

        McpSchema.GetPromptResult result = prompts.comboRecommendation(4, 500_000L, "hải sản");

        assertThat(result.messages()).hasSize(1);
        McpSchema.PromptMessage message = result.messages().get(0);
        assertThat(message.role()).isEqualTo(McpSchema.Role.USER);
        assertThat(((McpSchema.TextContent) message.content()).text())
                .contains("4 người")
                .contains("hải sản")
                .contains("3 combo");
    }
}
