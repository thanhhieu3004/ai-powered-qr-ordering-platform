package com.booking.mcp.client;

import com.booking.common.dto.ApiResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;

/**
 * Gọi menu-review-service qua REST (menu hôm nay + RAG search).
 */
@Component
public class MenuReviewClient {

    private final RestClient restClient;

    public MenuReviewClient(@Value("${clients.menu.base-url:http://localhost:8082}") String baseUrl) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
    }

    public List<DishDto> todayMenu() {
        ApiResponse<List<DishDto>> response = restClient.get()
                .uri("/api/dishes")
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                });
        return response == null ? List.of() : response.data();
    }

    public List<DishDto> ragSearch(String query, List<String> allergies, int limit) {
        ApiResponse<List<DishDto>> response = restClient.get()
                .uri(uriBuilder -> {
                    var builder = uriBuilder.path("/api/dishes/rag").queryParam("query", query).queryParam("limit", limit);
                    if (allergies != null) {
                        allergies.forEach(allergy -> builder.queryParam("allergies", allergy));
                    }
                    return builder.build();
                })
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                });
        return response == null ? List.of() : response.data();
    }

    public record DishDto(String id, String name, String description, long price, List<String> allergens,
                          int stock, int promoStock) {
    }
}
