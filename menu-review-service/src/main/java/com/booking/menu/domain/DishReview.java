package com.booking.menu.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "dish_reviews")
@Getter
@Setter
@NoArgsConstructor
public class DishReview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "dish_id", nullable = false)
    private String dishId;

    @Column(name = "customer_phone")
    private String customerPhone;

    @Column(name = "rating", nullable = false)
    private int rating;

    @Column(name = "comment")
    private String comment;

    @Enumerated(EnumType.STRING)
    @Column(name = "sentiment", length = 20)
    private Sentiment sentiment;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public DishReview(String dishId, String customerPhone, int rating, String comment) {
        this.dishId = dishId;
        this.customerPhone = customerPhone;
        this.rating = rating;
        this.comment = comment;
        this.createdAt = Instant.now();
    }
}
