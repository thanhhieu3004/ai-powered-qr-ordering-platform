package com.booking.menu.ai;

import com.booking.menu.domain.Dish;
import com.booking.menu.repository.DishRepository;
import com.booking.menu.repository.DishVectorRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Đồng bộ embedding cho món: gọi OpenAI embedding và ghi vào cột pgvector.
 */
@Service
public class DishEmbeddingService {

    private static final Logger log = LoggerFactory.getLogger(DishEmbeddingService.class);

    private final EmbeddingService embeddingService;
    private final DishRepository dishRepository;
    private final DishVectorRepository dishVectorRepository;

    public DishEmbeddingService(EmbeddingService embeddingService,
                                DishRepository dishRepository,
                                DishVectorRepository dishVectorRepository) {
        this.embeddingService = embeddingService;
        this.dishRepository = dishRepository;
        this.dishVectorRepository = dishVectorRepository;
    }

    /**
     * Embed một món (gọi khi tạo/cập nhật món).
     */
    public void embedDish(Dish dish) {
        if (!embeddingService.available()) {
            return;
        }
        embeddingService.embed(embeddingText(dish))
                .ifPresent(vector -> dishVectorRepository.updateEmbedding(dish.getId(), vector));
    }

    /**
     * Đồng bộ embedding cho tất cả món chưa có vector.
     *
     * @return số món đã xử lý
     */
    public int syncMissing() {
        if (!embeddingService.available()) {
            log.warn("Chưa cấu hình embedding model (thiếu OPENAI_API_KEY?) - bỏ qua sync embedding");
            return 0;
        }
        List<String> ids = dishVectorRepository.findIdsWithoutEmbedding();
        int processed = 0;
        for (String id : ids) {
            Dish dish = dishRepository.findById(id).orElse(null);
            if (dish == null) {
                continue;
            }
            embedDish(dish);
            processed++;
        }
        log.info("Đã sync embedding cho {} món", processed);
        return processed;
    }

    private String embeddingText(Dish dish) {
        return dish.getName() + ". " + (dish.getDescription() == null ? "" : dish.getDescription());
    }
}
