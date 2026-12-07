package com.booking.menu.repository;

import com.booking.menu.domain.DishReview;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DishReviewRepository extends JpaRepository<DishReview, Long> {

    List<DishReview> findByDishIdOrderByCreatedAtDesc(String dishId);

    List<DishReview> findBySentimentIsNullOrderByCreatedAtAsc();
}
