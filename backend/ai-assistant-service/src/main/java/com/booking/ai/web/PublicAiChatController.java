package com.booking.ai.web;

import com.booking.ai.service.AiChatService;
import com.booking.ai.service.ChatSessionService;
import com.booking.common.dto.ApiResponse;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.List;

/**
 * API trợ lý AI công khai cho khách quét QR tại bàn (không cần đăng nhập).
 *
 * <p>Khác với {@code /api/ai/**} (dành cho nhân viên), endpoint này:</p>
 * <ul>
 *   <li>Khoá hội thoại theo bàn ({@code table:{tableId}}) - dùng chung cho cả bàn.</li>
 *   <li>Chỉ cho phép allow-list tool đọc dữ liệu (không đặt/huỷ đơn).</li>
 *   <li>Memory tự hết hạn sau 24h và bị xoá khi bàn được dọn (table.status.changed EMPTY).</li>
 * </ul>
 *
 * <pre>
 * POST   /api/ai/public/chat/stream           {"tableId":1,"tableNumber":"1","message":"..."}
 * GET    /api/ai/public/sessions/{tableId}/history
 * DELETE /api/ai/public/sessions/{tableId}
 * </pre>
 */
@RestController
@RequestMapping("/api/ai/public")
public class PublicAiChatController {

    private final AiChatService chatService;
    private final ChatSessionService sessionService;

    public PublicAiChatController(AiChatService chatService, ChatSessionService sessionService) {
        this.chatService = chatService;
        this.sessionService = sessionService;
    }

    @PostMapping(value = "/chat/stream", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<String>> stream(@RequestBody PublicChatRequest request) {
        if (request.message() == null || request.message().isBlank()) {
            return Flux.just(event("error", "message không được để trống"));
        }
        if (request.tableId() == null) {
            return Flux.just(event("error", "Thiếu tableId"));
        }

        String conversationId = "table:" + request.tableId();
        return Flux.concat(
                        Flux.just(event("session", conversationId)),
                        chatService.streamForTable(request.tableId(), request.tableNumber(), request.message())
                                .map(token -> event("token", token)),
                        Flux.just(event("done", "[DONE]")))
                .onErrorResume(ex -> Flux.just(event("error",
                        ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage())));
    }

    @GetMapping("/sessions/{tableId}/history")
    public Mono<ApiResponse<List<ChatSessionService.MessageView>>> history(@PathVariable Long tableId) {
        return Mono.fromCallable(() -> ApiResponse.ok(sessionService.history("table:" + tableId)))
                .subscribeOn(Schedulers.boundedElastic());
    }

    /** Xoá hội thoại của bàn (đổi ca/dọn bàn hoặc thao tác thủ công). */
    @DeleteMapping("/sessions/{tableId}")
    public Mono<ApiResponse<Void>> reset(@PathVariable Long tableId) {
        return Mono.fromCallable(() -> {
                    sessionService.delete("table:" + tableId);
                    return ApiResponse.<Void>ok();
                })
                .subscribeOn(Schedulers.boundedElastic());
    }

    private static ServerSentEvent<String> event(String name, String data) {
        return ServerSentEvent.<String>builder(data).event(name).build();
    }

    public record PublicChatRequest(Long tableId, String tableNumber, String message) {
    }
}
