package com.booking.menu.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Bọc {@link EmbeddingModel} của Spring AI. Nếu chưa cấu hình OpenAI (không có API key)
 * thì {@link #available()} trả về false và các tính năng RAG sẽ fallback về tìm kiếm text.
 */
@Service
public class EmbeddingService {

    private static final Logger log = LoggerFactory.getLogger(EmbeddingService.class);

    private final ObjectProvider<EmbeddingModel> embeddingModelProvider;

    public EmbeddingService(ObjectProvider<EmbeddingModel> embeddingModelProvider) {
        this.embeddingModelProvider = embeddingModelProvider;
    }

    public boolean available() {
        return embeddingModelProvider.getIfAvailable() != null;
    }

    public Optional<float[]> embed(String text) {
        EmbeddingModel model = embeddingModelProvider.getIfAvailable();
        if (model == null || text == null || text.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(model.embed(text));
        } catch (Exception ex) {
            log.warn("Embedding thất bại: {}", ex.getMessage());
            return Optional.empty();
        }
    }
}
