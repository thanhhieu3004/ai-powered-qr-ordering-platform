package com.booking.mcp.mcp;

import io.modelcontextprotocol.spec.McpSchema;
import org.springaicommunity.mcp.annotation.McpArg;
import org.springaicommunity.mcp.annotation.McpPrompt;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * MCP Prompts: mẫu prompt gợi ý cho AI client.
 */
@Component
public class RestaurantMcpPrompts {

    @McpPrompt(name = "combo_recommendation", description = "Mẫu tư vấn combo cho khách")
    public McpSchema.GetPromptResult comboRecommendation(
            @McpArg(name = "partySize", description = "Số khách", required = true) Integer partySize,
            @McpArg(name = "budget", description = "Ngân sách ước tính (VND)", required = false) Long budget,
            @McpArg(name = "preference", description = "Khách thích ăn gì", required = false) String preference) {
        String template = """
                Bạn là chuyên gia tư vấn ẩm thực của nhà hàng.
                Khách đi %d người, ngân sách khoảng %s VND, sở thích: %s.
                Hãy dùng các tool (find_dish_rag, menu://today) để gợi ý 3 combo phù hợp,
                kèm lý do và giá ước tính. Tránh các món chứa dị ứng nếu khách nêu.
                """.formatted(partySize, budget == null ? "không giới hạn" : budget,
                (preference == null || preference.isBlank()) ? "không rõ" : preference);

        return new McpSchema.GetPromptResult("Mẫu tư vấn combo",
                List.of(new McpSchema.PromptMessage(McpSchema.Role.USER, new McpSchema.TextContent(template))));
    }
}
