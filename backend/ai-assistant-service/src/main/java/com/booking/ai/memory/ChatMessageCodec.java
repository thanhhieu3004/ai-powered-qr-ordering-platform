package com.booking.ai.memory;

import com.booking.common.util.JsonUtils;
import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;

import java.util.ArrayList;
import java.util.List;

/**
 * Mã hoá / giải mã {@link Message} của Spring AI sang JSON gọn (role + text) để lưu Redis.
 *
 * <p>Tool-call/tool-response được bỏ qua: nội dung cuối cùng vẫn nằm trong assistant message,
 * đủ để khôi phục ngữ cảnh hội thoại.</p>
 */
public final class ChatMessageCodec {

    private static final String USER = "USER";
    private static final String ASSISTANT = "ASSISTANT";
    private static final String SYSTEM = "SYSTEM";

    private ChatMessageCodec() {
    }

    public static String encode(List<Message> messages) {
        List<StoredMessage> stored = new ArrayList<>();
        for (Message message : messages) {
            String text = message.getText();
            if (text == null || text.isBlank()) {
                continue;
            }
            String role = switch (message.getMessageType()) {
                case USER -> USER;
                case ASSISTANT -> ASSISTANT;
                case SYSTEM -> SYSTEM;
                default -> null;
            };
            if (role != null) {
                stored.add(new StoredMessage(role, text));
            }
        }
        return JsonUtils.toJson(stored);
    }

    public static List<Message> decode(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        List<StoredMessage> stored = JsonUtils.fromJson(json, new TypeReference<>() {
        });
        List<Message> messages = new ArrayList<>(stored.size());
        for (StoredMessage item : stored) {
            if (item == null || item.text() == null || item.text().isBlank()) {
                continue;
            }
            switch (item.role() == null ? "" : item.role()) {
                case USER -> messages.add(new UserMessage(item.text()));
                case ASSISTANT -> messages.add(new AssistantMessage(item.text()));
                case SYSTEM -> messages.add(new SystemMessage(item.text()));
                default -> {
                    // bỏ qua role lạ (TOOL/...)
                }
            }
        }
        return messages;
    }

    /**
     * @return {@link MessageType} tương ứng với role đã lưu, hoặc {@code null}.
     */
    public static MessageType typeOf(String role) {
        if (role == null) {
            return null;
        }
        return switch (role) {
            case USER -> MessageType.USER;
            case ASSISTANT -> MessageType.ASSISTANT;
            case SYSTEM -> MessageType.SYSTEM;
            default -> null;
        };
    }

    public record StoredMessage(String role, String text) {
    }
}
