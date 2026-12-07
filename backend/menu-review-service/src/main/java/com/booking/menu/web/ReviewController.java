package com.booking.menu.web;

import com.booking.menu.service.ReviewService;
import com.booking.menu.web.dto.MenuDtos;
import com.booking.common.dto.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/dishes/{dishId}/reviews")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @PostMapping
    public ApiResponse<MenuDtos.ReviewResponse> create(@PathVariable String dishId,
                                                       @Valid @RequestBody MenuDtos.ReviewRequest request) {
        return ApiResponse.ok(MenuMapper.toReview(reviewService.create(dishId, request)));
    }

    @GetMapping
    public ApiResponse<List<MenuDtos.ReviewResponse>> byDish(@PathVariable String dishId) {
        return ApiResponse.ok(reviewService.findByDish(dishId).stream().map(MenuMapper::toReview).toList());
    }
}
