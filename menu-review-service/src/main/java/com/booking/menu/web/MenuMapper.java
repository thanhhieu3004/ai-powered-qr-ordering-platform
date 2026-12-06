package com.booking.menu.web;

import com.booking.menu.domain.Category;
import com.booking.menu.domain.Combo;
import com.booking.menu.domain.Dish;
import com.booking.menu.domain.DishReview;
import com.booking.menu.web.dto.MenuDtos;

import java.util.Arrays;
import java.util.List;

/**
 * Chuyển đổi entity &lt;-&gt; DTO (thủ công, đơn giản).
 */
public final class MenuMapper {

    private MenuMapper() {
    }

    public static MenuDtos.DishResponse toDish(Dish dish) {
        return new MenuDtos.DishResponse(
                dish.getId(), dish.getName(), dish.getDescription(), dish.getPrice(), dish.getCategoryId(),
                dish.getImageUrl(), dish.isActive(), toList(dish.getAllergens()), dish.getStock(), dish.getPromoStock());
    }

    public static MenuDtos.CategoryResponse toCategory(Category category) {
        return new MenuDtos.CategoryResponse(category.getId(), category.getName(),
                category.getDescription(), category.getDisplayOrder());
    }

    public static MenuDtos.ComboResponse toCombo(Combo combo) {
        List<MenuDtos.ComboItemDto> items = combo.getDetails().stream()
                .map(detail -> new MenuDtos.ComboItemDto(detail.getDishId(), detail.getQuantity()))
                .toList();
        return new MenuDtos.ComboResponse(combo.getId(), combo.getName(), combo.getDescription(),
                combo.getDiscountPercent(), combo.isActive(), items);
    }

    public static MenuDtos.ReviewResponse toReview(DishReview review) {
        return new MenuDtos.ReviewResponse(review.getId(), review.getDishId(), review.getCustomerPhone(),
                review.getRating(), review.getComment(), review.getSentiment(), review.getCreatedAt());
    }

    public static List<String> toList(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }
        return Arrays.stream(csv.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    public static String toCsv(List<String> values) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        return String.join(",", values.stream().map(String::trim).filter(s -> !s.isEmpty()).toList());
    }
}
