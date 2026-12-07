package com.booking.ai.memory;

import com.booking.ai.AiAssistantProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.messages.Message;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;

/**
 * {@link ChatMemoryRepository} lưu lịch sử hội thoại trong Redis.
 *
 * <p>Key: {@code chat:memory:{conversationId}} → JSON array {@code [{role,text}]}, TTL 24h.
 * Dùng {@code SCAN} để liệt kê session, không chặn Redis như {@code KEYS}.</p>
 */
@Repository
public class RedisChatMemoryRepository implements ChatMemoryRepository {

    private static final Logger log = LoggerFactory.getLogger(RedisChatMemoryRepository.class);

    private final StringRedisTemplate redis;
    private final AiAssistantProperties.Memory config;

    public RedisChatMemoryRepository(StringRedisTemplate redis, AiAssistantProperties properties) {
        this.redis = redis;
        this.config = properties.getMemory();
    }

    @Override
    public List<String> findConversationIds() {
        String pattern = config.getKeyPrefix() + "*";
        List<String> ids = new ArrayList<>();
        try (Cursor<String> cursor = redis.scan(
                ScanOptions.scanOptions().match(pattern).count(100).build())) {
            while (cursor.hasNext()) {
                String key = cursor.next();
                ids.add(key.substring(config.getKeyPrefix().length()));
            }
        }
        return ids;
    }

    @Override
    public List<Message> findByConversationId(String conversationId) {
        String json = redis.opsForValue().get(key(conversationId));
        return ChatMessageCodec.decode(json);
    }

    @Override
    public void saveAll(String conversationId, List<Message> messages) {
        if (messages == null || messages.isEmpty()) {
            deleteByConversationId(conversationId);
            return;
        }
        redis.opsForValue().set(key(conversationId), ChatMessageCodec.encode(messages), config.getTtl());
    }

    @Override
    public void deleteByConversationId(String conversationId) {
        Boolean removed = redis.delete(key(conversationId));
        log.debug("Xoá chat memory {}: {}", conversationId, removed);
    }

    private String key(String conversationId) {
        return config.getKeyPrefix() + conversationId;
    }
}
