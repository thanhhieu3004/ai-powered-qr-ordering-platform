package com.qro.ai.service;

import com.qro.ai.AiAssistantProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;
import reactor.netty.http.client.PrematureCloseException;
import reactor.util.retry.Retry;

import java.net.ConnectException;
import java.time.Duration;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Điều phối hội thoại: gọi LLM (nếu có) với tool-calling + memory, hoặc trả lời demo khi
 * chưa cấu hình OpenAI. Cả hai trường hợp đều stream token qua {@link Flux}.
 */
@Service
public class AiChatService {

    private static final Logger log = LoggerFactory.getLogger(AiChatService.class);

    /**
     * Tool ghi dữ liệu bị chặn tuyệt đối với khách công khai, kể cả khi bị cấu hình nhầm
     * vào allow-list. Khớp token snake_case: {@code create_order}, {@code add_item},
     * {@code confirm_order}, {@code cancel_order}...
     */
    private static final Pattern MUTATING_TOOL_NAME = Pattern.compile(
            "(?i)(^|_)(create|place|add|confirm|cancel|update|delete|remove|submit|pay|checkout|refund)(_|$)");

    private final ChatClient chatClient;
    private final ChatClient publicChatClient;
    private final ChatMemory chatMemory;
    private final String publicSystemPrompt;
    private final boolean demo;

    public AiChatService(ObjectProvider<ChatModel> chatModelProvider,
                         ObjectProvider<ToolCallbackProvider> toolCallbackProvider,
                         ChatMemory chatMemory,
                         AiAssistantProperties properties,
                         @Value("${spring.ai.openai.api-key:}") String apiKey) {
        this.chatMemory = chatMemory;
        this.publicSystemPrompt = properties.getPublicSystemPrompt();

        ChatModel model = chatModelProvider.getIfAvailable();
        ToolCallbackProvider tools = toolCallbackProvider.getIfAvailable();

        ChatClient client = null;
        ChatClient publicClient = null;
        if (model != null) {
            ChatClient.Builder builder = ChatClient.builder(model)
                    .defaultSystem(properties.getSystemPrompt())
                    .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory)
                            .scheduler(Schedulers.boundedElastic())
                            .build());
            if (tools != null) {
                builder.defaultToolCallbacks(tools);
            }
            client = builder.build();

            // Client riêng cho khách quét QR: chỉ expose allow-list tool (không đặt/huỷ đơn).
            ChatClient.Builder publicBuilder = ChatClient.builder(model)
                    .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory)
                            .scheduler(Schedulers.boundedElastic())
                            .build());
            if (tools != null) {
                publicBuilder.defaultToolCallbacks(filterTools(tools, properties.getPublicTools()));
            }
            publicClient = publicBuilder.build();
        }
        this.chatClient = client;
        this.publicChatClient = publicClient;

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
        return withTransientRetry(() -> chatClient.prompt()
                .user(message)
                .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, sessionId))
                .stream()
                .content())
                .onErrorResume(ex -> {
                    log.warn("Gọi LLM thất bại (session={}): {}", sessionId, ex.getMessage());
                    return Flux.just("\n[AI tạm thời không phản hồi: " + safeMessage(ex) + "]");
                });
    }

    /**
     * Stream câu trả lời cho khách quét QR tại bàn. Session dùng chung theo bàn
     * ({@code table:{tableId}}) và chỉ được dùng các tool trong allow-list.
     *
     * @deprecated dùng {@link #streamPublic(String, Long, String, String)} để hỗ trợ cả
     * khách vãng lai (chưa chọn bàn, {@code tableId == null}).
     */
    @Deprecated(forRemoval = false)
    public Flux<String> streamForTable(Long tableId, String tableNumber, String message) {
        return streamPublic("table:" + tableId, tableId, tableNumber, message);
    }

    /**
     * Stream câu trả lời công khai cho mọi khách trên website: khách đã quét QR
     * ({@code tableId != null}, hội thoại dùng chung theo bàn {@code table:{tableId}}) hoặc
     * khách vãng lai chưa quét QR ({@code tableId == null}, hội thoại riêng theo
     * {@code guest:{sessionId}} do trình duyệt giữ). Chỉ dùng allow-list tool đọc dữ liệu.
     */
    public Flux<String> streamPublic(String conversationId, Long tableId, String tableNumber, String message) {
        if (demo || publicChatClient == null) {
            return demoPublicStream(conversationId, tableId, tableNumber, message);
        }
        String system = publicSystemPrompt + "\n" + publicContext(tableId, tableNumber);
        return withTransientRetry(() -> publicChatClient.prompt()
                .system(system)
                .user(message)
                .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, conversationId))
                .stream()
                .content())
                .onErrorResume(ex -> {
                    log.warn("Gọi LLM thất bại (conversation={}): {}", conversationId, ex.getMessage());
                    return Flux.just("\n[AI tạm thời không phản hồi: " + safeMessage(ex) + "]");
                });
    }

    /** Ngữ cảnh theo bàn/khách vãng lai, gắn thêm vào public system prompt. */
    static String publicContext(Long tableId, String tableNumber) {
        if (tableId == null) {
            return "Ngữ cảnh: khách chưa quét QR/chưa chọn bàn (khách vãng lai trên website). "
                    + "Chỉ tư vấn thực đơn, món ăn và dị ứng; khách chưa có bàn hay đơn hàng cụ thể "
                    + "nên không nhắc tới tình trạng đơn của bàn nào. "
                    + "Nếu khách muốn gọi món, hướng dẫn khách quét QR trên bàn để chọn bàn rồi đặt món.";
        }
        return "Ngữ cảnh: khách đang ngồi ở bàn số " + displayTable(tableNumber, tableId)
                + " (tableId=" + tableId + "). Chỉ hỗ trợ các câu hỏi liên quan tới bàn này.";
    }

    /**
     * Retry lỗi mạng tạm thời (Cloudflare/ISP reset kết nối) khi CHƯA có token nào được
     * stream ra, tránh nhân đôi nội dung nếu lỗi xảy ra giữa stream.
     *
     * <p>Phải dùng {@link Flux#defer(Supplier)} để mỗi lần retry dựng lại ChatClient
     * request: advisor chain của Spring AI là one-shot, resubscribe lại sẽ ném
     * "No StreamAdvisors available to execute".
     */
    private static Flux<String> withTransientRetry(Supplier<Flux<String>> request) {
        AtomicBoolean emitted = new AtomicBoolean(false);
        return Flux.defer(() -> {
                    emitted.set(false);
                    return request.get();
                })
                .doOnNext(token -> emitted.set(true))
                .retryWhen(Retry.backoff(2, Duration.ofMillis(300))
                        .maxBackoff(Duration.ofSeconds(2))
                        .filter(ex -> !emitted.get() && isTransientNetworkError(ex)));
    }

    private static boolean isTransientNetworkError(Throwable ex) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof PrematureCloseException || t instanceof ConnectException) {
                return true;
            }
            if (t.getCause() == t) {
                break;
            }
        }
        return false;
    }

    private static String displayTable(String tableNumber, Long tableId) {
        return tableNumber == null || tableNumber.isBlank() ? String.valueOf(tableId) : tableNumber;
    }

    private static ToolCallback[] filterTools(ToolCallbackProvider tools, List<String> allowed) {
        if (tools == null) {
            return new ToolCallback[0];
        }
        return filterPublicTools(tools.getToolCallbacks(), allowed);
    }

    /**
     * Lọc tool cho khách công khai: chỉ giữ tool nằm trong allow-list VÀ không phải tool ghi.
     *
     * <p>Allow-list đã giới hạn quyền, nhưng lớp chặn tool ghi ở đây bảo đảm khách không thể
     * đặt/thêm/huỷ đơn qua AI ngay cả khi allow-list bị cấu hình sai trong tương lai.</p>
     */
    static ToolCallback[] filterPublicTools(ToolCallback[] callbacks, List<String> allowed) {
        if (callbacks == null || allowed == null || allowed.isEmpty()) {
            return new ToolCallback[0];
        }
        Set<String> allowSet = new HashSet<>(allowed);
        return Arrays.stream(callbacks)
                .filter(callback -> allowSet.contains(callback.getToolDefinition().name()))
                .filter(callback -> !isMutatingTool(callback.getToolDefinition().name()))
                .toArray(ToolCallback[]::new);
    }

    static boolean isMutatingTool(String name) {
        return name != null && MUTATING_TOOL_NAME.matcher(name).find();
    }

    private Flux<String> demoStream(String sessionId, String message) {
        return Flux.defer(() -> {
            String answer = demoAnswer(message);
            chatMemory.add(sessionId, List.of(new UserMessage(message), new AssistantMessage(answer)));
            return Flux.fromArray(answer.split("(?<=\\s)"))
                    .delayElements(Duration.ofMillis(10));
        });
    }

    private Flux<String> demoPublicStream(String sessionId, Long tableId, String tableNumber, String message) {
        return Flux.defer(() -> {
            String answer = demoPublicAnswer(tableId, tableNumber, message);
            chatMemory.add(sessionId, List.of(new UserMessage(message), new AssistantMessage(answer)));
            return Flux.fromArray(answer.split("(?<=\\s)"))
                    .delayElements(Duration.ofMillis(10));
        });
    }

    private String demoPublicAnswer(Long tableId, String tableNumber, String message) {
        String greeting = tableId == null
                ? "Xin chào! Mình là trợ lý tư vấn thực đơn. Bạn chưa chọn bàn nên mình chỉ tư vấn món và dị ứng; "
                        + "quét QR trên bàn để gọi món cho bàn của bạn nhé!"
                : "Xin chào! Mình là trợ lý gọi món cho bàn " + displayTable(tableNumber, tableId) + ".";
        return """
                %s

                Bạn vừa hỏi: "%s"

                Ở chế độ DEMO mình trả lời mẫu. Khi bật LLM thật (OPENAI_API_KEY + AI_MODE=openai),
                mình sẽ tự gọi công cụ để tìm món theo mô tả và lọc dị ứng (find_dish_rag),
                ví dụ "món chay không cay dưới 100k".

                Bạn cứ hỏi về thực đơn nhé!
                """.formatted(greeting, message == null ? "" : message.trim());
    }

    private String demoAnswer(String message) {
        return """
                Xin chào! Mình đang chạy ở chế độ DEMO vì chưa cấu hình OPENAI_API_KEY.

                Bạn vừa hỏi: "%s"

                Khi bật LLM thật (OPENAI_API_KEY + AI_MODE=openai), mình sẽ tự gọi các MCP tool:
                - find_dish_rag: tìm món theo mô tả, lọc dị ứng

                Bạn có thể xem tool đang kết nối tại GET /api/ai/mcp/tools.
                """.formatted(message == null ? "" : message.trim());
    }

    private static String safeMessage(Throwable ex) {
        String text = ex.getMessage();
        return text == null || text.isBlank() ? ex.getClass().getSimpleName() : text;
    }
}
