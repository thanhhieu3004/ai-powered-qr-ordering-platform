package com.booking.mcp.mcp;

import com.booking.mcp.client.MenuReviewClient;
import com.booking.mcp.service.PolicyService;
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
    private final PolicyService policyService;
    private final ObjectMapper objectMapper;

    public RestaurantMcpResources(MenuReviewClient menuClient, PolicyService policyService, ObjectMapper objectMapper) {
        this.menuClient = menuClient;
        this.policyService = policyService;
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

    @McpResource(uri = "policy://deposit", name = "Chính sách đặt cọc",
            description = "Quy định đặt cọc và hoàn cọc", mimeType = "text/markdown")
    public String depositPolicy() {
        return policyService.depositPolicy();
    }
}
