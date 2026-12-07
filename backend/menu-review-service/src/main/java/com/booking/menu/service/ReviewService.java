package com.booking.menu.service;

import com.booking.menu.ai.SentimentAnalyzer;
import com.booking.menu.domain.DishReview;
import com.booking.menu.repository.DishReviewRepository;
import com.booking.menu.web.dto.MenuDtos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Review + job phân tích sentiment chạy nền.
 */
@Service
public class ReviewService {

    private static final Logger log = LoggerFactory.getLogger(ReviewService.class);

    private final DishReviewRepository reviewRepository;
    private final SentimentAnalyzer sentimentAnalyzer;

    public ReviewService(DishReviewRepository reviewRepository, SentimentAnalyzer sentimentAnalyzer) {
        this.reviewRepository = reviewRepository;
        this.sentimentAnalyzer = sentimentAnalyzer;
    }

    public DishReview create(String dishId, MenuDtos.ReviewRequest request) {
        DishReview review = new DishReview(dishId, request.customerPhone(), request.rating(), request.comment());
        return reviewRepository.save(review);
    }

    public List<DishReview> findByDish(String dishId) {
        return reviewRepository.findByDishIdOrderByCreatedAtDesc(dishId);
    }

    /**
     * Job phân tích sentiment cho các review chưa xử lý (mặc định 2h sáng).
     */
    @Scheduled(cron = "${menu.review.sentiment-cron:0 0 2 * * *}")
    public void analyzePendingSentiments() {
        List<DishReview> pending = reviewRepository.findBySentimentIsNullOrderByCreatedAtAsc();
        if (pending.isEmpty()) {
            return;
        }
        pending.forEach(review ->
                review.setSentiment(sentimentAnalyzer.analyze(review.getRating(), review.getComment())));
        reviewRepository.saveAll(pending);
        log.info("Đã phân tích sentiment cho {} review", pending.size());
    }
}
