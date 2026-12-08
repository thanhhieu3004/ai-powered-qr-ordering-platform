package com.booking.ai.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Lắng nghe {@code table.status.changed} và xoá hội thoại AI của bàn khi bàn được dọn.
 *
 * <p>Hội thoại của khách được khoá theo bàn ({@code table:{tableId}}). Khi bàn chuyển về
 * {@code EMPTY} (đã dọn xong, sẵn sàng đón khách mới), memory bị xoá để khách mới bắt đầu
 * cuộc trò chuyện sạch.</p>
 */
@Component
@ConditionalOnProperty(prefix = "ai.assistant.memory", name = "reset-on-table-cleared",
        havingValue = "true", matchIfMissing = true)
public class TableStatusResetConsumer {

    private static final Logger log = LoggerFactory.getLogger(TableStatusResetConsumer.class);
    private static final String CLEARED_STATUS = "EMPTY";

    private final ChatMemory chatMemory;
    private final ObjectMapper objectMapper;

    public TableStatusResetConsumer(ChatMemory chatMemory, ObjectMapper objectMapper) {
        this.chatMemory = chatMemory;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = AiKafkaTopics.TABLE_STATUS_CHANGED,
            groupId = "${spring.kafka.consumer.group-id:ai-assistant-service}")
    public void onTableStatusChanged(String payload) {
        try {
            JsonNode root = objectMapper.readTree(payload);
            long tableId = root.path("tableId").asLong(-1);
            String status = root.path("status").asText("");
            if (tableId > 0 && CLEARED_STATUS.equalsIgnoreCase(status)) {
                chatMemory.clear("table:" + tableId);
                log.info("Đã reset hội thoại AI của bàn {} (trạng thái {})", tableId, status);
            }
        } catch (Exception ex) {
            log.warn("Xử lý table.status.changed thất bại: {}", ex.getMessage());
        }
    }
}
