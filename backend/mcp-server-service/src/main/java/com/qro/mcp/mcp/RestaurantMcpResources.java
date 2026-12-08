package com.qro.mcp.mcp;

import com.qro.mcp.client.MenuReviewClient;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springaicommunity.mcp.annotation.McpResource;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * MCP Resources: dữ liệu chỉ đọc mà AI client có thể đọc theo URI.
 */
@Component
public class RestaurantMcpResources {

    private final MenuReviewClient menuClient;
    private final ObjectMapper objectMapper;

    public RestaurantMcpResources(MenuReviewClient menuClient, ObjectMapper objectMapper) {
        this.menuClient = menuClient;
        this.objectMapper = objectMapper;
    }

    @McpResource(uri = "menu://today", name = "Menu hôm nay", description = "Danh sách món đang phục vụ",
            mimeType = "application/json")
    public String todayMenu() {
        List<MenuReviewClient.DishDto> dishes = menuClient.todayMenu();
        try {
            return objectMapper.writeValueAsString(dishes);
        } catch (JsonProcessingException e) {
            return "[]";
        }
    }
}
