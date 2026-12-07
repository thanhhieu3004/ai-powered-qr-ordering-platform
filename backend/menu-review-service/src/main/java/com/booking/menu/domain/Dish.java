package com.booking.menu.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/**
 * Món ăn.
 *
 * <p>Cột {@code embedding vector(1536)} KHÔNG map trong entity (Hibernate không quản lý);
 * phần embedding được ghi/đọc bằng native SQL để dùng toán tử pgvector {@code <=>}.
 * {@code allergens} lưu CSV (ví dụ {@code "gluten,shellfish"}).</p>
 */
@Entity
@Table(name = "dishes")
@Getter
@Setter
@NoArgsConstructor
public class Dish {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private String id;

    @Column(name = "category_id")
    private Long categoryId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "description")
    private String description;

    @Column(name = "price", nullable = false)
    private long price;

    @Column(name = "image_url")
    private String imageUrl;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "allergens")
    private String allergens;

    @Column(name = "stock", nullable = false)
    private int stock;

    @Column(name = "promo_stock", nullable = false)
    private int promoStock;

    public Dish(String name, String description, long price, Long categoryId) {
        this.id = UUID.randomUUID().toString();
        this.name = name;
        this.description = description;
        this.price = price;
        this.categoryId = categoryId;
        this.active = true;
    }
}
