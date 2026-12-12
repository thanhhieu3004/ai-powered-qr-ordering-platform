package com.qro.mcp.mcp;

import com.qro.mcp.client.MenuReviewClient;
import org.springaicommunity.mcp.annotation.McpTool;
import org.springaicommunity.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * MCP Tools: các hành động AI client có thể gọi.
 *
 * <p>Chỉ giữ những tool thực sự cần AI/reasoning. Các thao tác tra cứu đơn giản theo
 * khoá xác định (bàn theo QR, đơn theo ID) do frontend gọi thẳng REST API, không cần
 * đi qua LLM/MCP.</p>
 */
@Component
public class RestaurantMcpTools {

    private final MenuReviewClient menuClient;

    public RestaurantMcpTools(MenuReviewClient menuClient) {
        this.menuClient = menuClient;
    }

    @McpTool(name = "find_dish_rag",
            description = "Tìm món ăn theo mô tả tự nhiên (ví dụ 'món chay không cay dưới 100k'), có thể lọc dị ứng")
    public List<MenuReviewClient.DishDto> findDishRag(
            @McpToolParam(description = "Mô tả món cần tìm", required = true) String query,
            @McpToolParam(description = "Danh sách dị ứng cần tránh (ví dụ ['shellfish','gluten'])", required = false)
            List<String> allergies) {
        return menuClient.ragSearch(query, allergies == null ? List.of() : allergies, 10);
    }
}