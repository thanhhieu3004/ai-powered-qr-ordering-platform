package com.booking.ai.service;

import com.booking.ai.AiAssistantProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

/**
 * Điều phối hội thoại: gọi LLM (nếu có) với tool-calling + memory, hoặc trả lời demo khi
 * chưa cấu hình OpenAI. Cả hai trường hợp đều stream token qua {@link Flux}.
 */
@Service
public class AiChatService {

    private static final Logger log = LoggerFactory.getLogger(AiChatService.class);

    private final ChatClient chatClient;
    private final ChatMemory chatMemory;
    private final boolean demo;

    public AiChatService(ObjectProvider<ChatModel> chatModelProvider,
                         ObjectProvider<ToolCallbackProvider> toolCallbackProvider,
                         ChatMemory chatMemory,
                         AiAssistantProperties properties,
                         @Value("${spring.ai.openai.api-key:}") String apiKey) {
        this.chatMemory = chatMemory;

        ChatModel model = chatModelProvider.getIfAvailable();
        ChatClient client = null;
        if (model != null) {
            ChatClient.Builder builder = ChatClient.builder(model)
                    .defaultSystem(properties.getSystemPrompt())
                    .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory)
                            .scheduler(Schedulers.boundedElastic())
                            .build());
            ToolCallbackProvider tools = toolCallbackProvider.getIfAvailable();
            if (tools != null) {
                builder.defaultToolCallbacks(tools);
            }
            client = builder.build();
        }
        this.chatClient = client;

        boolean realKey = apiKey != null && !apiKey.isBlank() && !"demo-not-set".equals(apiKey);
        String mode = properties.getMode() == null ? "auto" : properties.getMode().toLowerCase(Locale.ROOT);
        this.demo = "demo".equals(mode) || model == null || !realKey;
        if (demo) {
            log.info("AI Assistant chạy ở chế độ DEMO (mode={}, model={}, openaiKey={}). "
                            + "Đặt OPENAI_API_KEY + AI_MODE=openai để bật LLM thật.",
                    mode, model == null ? "none" : model.getClass().getSimpleName(),
                    realKey ? "có" : "chưa có");
        } else {
            log.info("AI Assistant dùng LLM thật (mode={})", mode);
        }
    }

    public boolean isDemo() {
        return demo;
    }

    public boolean hasToolCalling() {
        return chatClient != null;
    }

    /**
     * Stream câu trả lời token-by-token. {@code sessionId} phải khác rỗng.
     */
    public Flux<String> stream(String sessionId, String message) {
        if (demo) {
            return demoStream(sessionId, message);
        }
        return chatClient.prompt()
                .user(message)
                .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, sessionId))
                .stream()
                .content()
                .onErrorResume(ex -> {
                    log.warn("Gọi LLM thất bại (session={}): {}", sessionId, ex.getMessage());
                    return Flux.just("\n[AI tạm thời không phản hồi: " + safeMessage(ex) + "]");
                });
    }

    private Flux<String> demoStream(String sessionId, String message) {
        return Flux.defer(() -> {
            String answer = demoAnswer(message);
            chatMemory.add(sessionId, List.of(new UserMessage(message), new AssistantMessage(answer)));
            return Flux.fromArray(answer.split("(?<=\\s)"))
                    .delayElements(Duration.ofMillis(10));
        });
    }

    private String demoAnswer(String message) {
        return """
                Xin chào! Mình đang chạy ở chế độ DEMO vì chưa cấu hình OPENAI_API_KEY.

                Bạn vừa hỏi: "%s"

                Khi bật LLM thật (OPENAI_API_KEY + AI_MODE=openai), mình sẽ tự gọi các MCP tool:
                - find_dish_rag: tìm món theo mô tả, lọc dị ứng
                - check_table_availability: kiểm tra bàn trống
                - create_booking: đặt bàn
                - get_order_status: xem trạng thái đơn

                Bạn có thể xem tool đang kết nối tại GET /api/ai/mcp/tools.
                """.formatted(message == null ? "" : message.trim());
    }

    private static String safeMessage(Throwable ex) {
        String text = ex.getMessage();
        return text == null || text.isBlank() ? ex.getClass().getSimpleName() : text;
    }
}
