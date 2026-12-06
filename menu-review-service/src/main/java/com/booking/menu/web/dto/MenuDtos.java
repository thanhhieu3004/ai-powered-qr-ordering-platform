package com.booking.menu.web.dto;

import com.booking.menu.domain.Sentiment;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;

/**
 * DTO cho REST API của menu-review-service.
 */
public final class MenuDtos {

    private MenuDtos() {
    }

    public record CategoryRequest(
            @NotBlank String name,
            String description,
            int displayOrder) {
    }

    public record CategoryResponse(Long id, String name, String description, int displayOrder) {
    }

    public record DishRequest(
            @NotBlank String name,
            String description,
            @Min(0) long price,
            Long categoryId,
            String imageUrl,
            List<String> allergens,
            @Min(0) int stock,
            @Min(0) int promoStock) {
    }

    public record DishResponse(
            String id,
            String name,
            String description,
            long price,
            Long categoryId,
            String imageUrl,
            boolean active,
            List<String> allergens,
            int stock,
            int promoStock) {
    }

    public record ComboItemDto(@NotBlank String dishId, @Min(1) int quantity) {
    }

    public record ComboRequest(
            @NotBlank String name,
            String description,
            @Min(0) @Max(100) int discountPercent,
            List<ComboItemDto> items) {
    }

    public record ComboResponse(
            Long id,
            String name,
            String description,
            int discountPercent,
            boolean active,
            List<ComboItemDto> items) {
    }

    public record ReviewRequest(
            @NotBlank String customerPhone,
            @Min(1) @Max(5) int rating,
            String comment) {
    }

    public record ReviewResponse(
            Long id,
            String dishId,
            String customerPhone,
            int rating,
            String comment,
            Sentiment sentiment,
            Instant createdAt) {
    }

    public record SyncEmbeddingResponse(int processed, boolean embeddingEnabled) {
    }

    public record StockDecrementRequest(@NotNull String dishId, @Min(1) int quantity) {
    }
}
