package com.booking.ai.service;

import com.booking.ai.memory.ChatMessageCodec;
import com.booking.ai.memory.RedisChatMemoryRepository;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/**
 * Quản lý vòng đời session hội thoại: tạo, liệt kê, lấy lịch sử, xoá.
 */
@Service
public class ChatSessionService {

    private final ChatMemory chatMemory;
    private final RedisChatMemoryRepository repository;

    public ChatSessionService(ChatMemory chatMemory, RedisChatMemoryRepository repository) {
        this.chatMemory = chatMemory;
        this.repository = repository;
    }

    public String create() {
        return UUID.randomUUID().toString();
    }

    public List<String> list() {
        return repository.findConversationIds();
    }

    public List<MessageView> history(String sessionId) {
        return chatMemory.get(sessionId).stream()
                .map(ChatSessionService::toView)
                .toList();
    }

    public void delete(String sessionId) {
        chatMemory.clear(sessionId);
    }

    private static MessageView toView(Message message) {
        return new MessageView(message.getMessageType().name(), message.getText());
    }

    /**
     * @return role + nội dung tin nhắn để trả cho client.
     */
    public record MessageView(String role, String content) {
    }

    /**
     * Chỉ dùng cho test/khôi phục: kiểm tra codec có đọc được dữ liệu Redis hay không.
     */
    static List<Message> decode(String json) {
        return ChatMessageCodec.decode(json);
    }
}
