package com.qro.menu;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * Menu-Review Service: menu, tồn kho, khuyến mãi.
 *
 * <ul>
 *   <li>gRPC server cho order-service (check giá + tồn kho)</li>
 *   <li>Lua script Redis: trừ suất khuyến mãi atomic</li>
 *   <li>pgvector + RAG: tìm món theo mô tả tự nhiên (OpenAI embedding)</li>
 * </ul>
 */
@SpringBootApplication(scanBasePackages = {"com.qro.menu", "com.qro.common"})
@EnableDiscoveryClient
public class MenuReviewApplication {

    public static void main(String[] args) {
        SpringApplication.run(MenuReviewApplication.class, args);
    }
}