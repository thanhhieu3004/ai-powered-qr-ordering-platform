package com.booking.menu;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Menu-Review Service: menu, tồn kho, khuyến mãi, review.
 *
 * <ul>
 *   <li>gRPC server cho booking-order-service (check giá + tồn kho)</li>
 *   <li>Lua script Redis: trừ suất khuyến mãi atomic</li>
 *   <li>pgvector + RAG: tìm món theo mô tả tự nhiên (OpenAI embedding)</li>
 *   <li>Job phân tích sentiment review định kỳ</li>
 * </ul>
 */
@SpringBootApplication(scanBasePackages = {"com.booking.menu", "com.booking.common"})
@EnableDiscoveryClient
@EnableScheduling
public class MenuReviewApplication {

    public static void main(String[] args) {
        SpringApplication.run(MenuReviewApplication.class, args);
    }
}
