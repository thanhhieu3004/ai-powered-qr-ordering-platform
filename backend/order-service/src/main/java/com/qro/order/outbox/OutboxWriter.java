package com.qro.order.outbox;

import com.qro.order.domain.OutboxEvent;
import com.qro.order.repository.OutboxEventRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

/**
 * Ghi event vào bảng outbox TRONG CÙNG transaction với dữ liệu nghiệp vụ.
 * Việc đẩy sang Kafka do {@link OutboxPublisher} lo ở background.
 */
@Component
public class OutboxWriter {

    private final OutboxEventRepository repository;
    private final ObjectMapper objectMapper;

    public OutboxWriter(OutboxEventRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    public void write(String aggregateType, String aggregateId, String topic, Object payload) {
        repository.save(new OutboxEvent(aggregateType, aggregateId, topic, serialize(payload)));
    }

    private String serialize(Object payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không thể serialize payload outbox: " + e.getMessage(), e);
        }
    }
}
