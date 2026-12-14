package com.qro.ai.web;

import com.qro.ai.service.AiChatService;
import com.qro.ai.service.ChatSessionService;
import com.qro.common.dto.ApiResponse;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * API trợ lý AI công khai cho mọi khách trên website (không cần đăng nhập): khách vãng lai
 * chưa quét QR lẫn khách đã quét QR tại bàn.
 *
 * <p>Khác với {@code /api/ai/**} (dành cho nhân viên), endpoint này:</p>
 * <ul>
 *   <li>Khoá hội thoại theo bàn ({@code table:{tableId}}) khi đã quét QR — dùng chung cho cả bàn;
 *       khách vãng lai dùng hội thoại riêng theo {@code guest:{sessionId}} do trình duyệt giữ
 *       (không gửi {@code tableId} thì {@code sessionId} là tuỳ chọn, thiếu sẽ được cấp mới).</li>
 *   <li>Chỉ cho phép allow-list tool đọc dữ liệu (không đặt/huỷ đơn).</li>
 *   <li>Memory tự hết hạn sau 24h và bị xoá khi bàn được dọn (table.status.changed EMPTY).</li>
 * </ul>
 *
 * <pre>
 * POST   /api/ai/public/chat/stream                    {"tableId":1,"tableNumber":"1","message":"..."}
 * POST   /api/ai/public/chat/stream                    {"sessionId":"<uuid>","message":"..."}   (khách vãng lai)
 * GET    /api/ai/public/sessions/{tableId}/history     (khách đã quét QR)
 * GET    /api/ai/public/sessions/history?sessionId=... (khách vãng lai)
 * DELETE /api/ai/public/sessions/{tableId}             (khách đã quét QR)
 * DELETE /api/ai/public/sessions?sessionId=...         (khách vãng lai)
 * </pre>
 */
@RestController
@RequestMapping("/api/ai/public")
public class PublicAiChatController {

    /** Định dạng {@code sessionId} khách vãng lai được phép dùng làm khoá hội thoại. */
    static final Pattern GUEST_SESSION_ID = Pattern.compile("[A-Za-z0-9_-]{8,64}");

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

        String conversationId = resolveConversationId(request.tableId(), request.sessionId())
                .orElseGet(() -> "guest:" + UUID.randomUUID());
        return Flux.concat(
                        Flux.just(event("session", conversationId)),
                        chatService.streamPublic(conversationId, request.tableId(), request.tableNumber(),
                                        request.message())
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

    /** Lịch sử của khách vãng lai (hoặc theo bàn qua query param {@code tableId}). */
    @GetMapping("/sessions/history")
    public Mono<ApiResponse<List<ChatSessionService.MessageView>>> historyBySession(
            @RequestParam(required = false) Long tableId,
            @RequestParam(required = false) String sessionId) {
        return Mono.fromCallable(() -> ApiResponse.ok(resolveConversationId(tableId, sessionId)
                        .map(sessionService::history)
                        .orElse(List.of())))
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

    /** Xoá hội thoại của khách vãng lai (hoặc theo bàn qua query param {@code tableId}). */
    @DeleteMapping("/sessions")
    public Mono<ApiResponse<Void>> resetBySession(
            @RequestParam(required = false) Long tableId,
            @RequestParam(required = false) String sessionId) {
        return Mono.fromCallable(() -> {
                    resolveConversationId(tableId, sessionId).ifPresent(sessionService::delete);
                    return ApiResponse.<Void>ok();
                })
                .subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * Khoá hội thoại công khai: ưu tiên theo bàn khi đã quét QR, ngược lại theo
     * {@code sessionId} của khách vãng lai (chỉ chấp nhận định dạng an toàn).
     *
     * @return rỗng khi không có {@code tableId} và {@code sessionId} không hợp lệ/thiếu
     */
    static Optional<String> resolveConversationId(Long tableId, String sessionId) {
        if (tableId != null) {
            return Optional.of("table:" + tableId);
        }
        if (sessionId != null && GUEST_SESSION_ID.matcher(sessionId.trim()).matches()) {
            return Optional.of("guest:" + sessionId.trim());
        }
        return Optional.empty();
    }

    private static ServerSentEvent<String> event(String name, String data) {
        return ServerSentEvent.<String>builder(data).event(name).build();
    }

    /**
     * @param tableId số bàn khi khách đã quét QR, {@code null} với khách vãng lai
     * @param sessionId khoá hội thoại riêng của khách vãng lai (trình duyệt giữ), bỏ trống được
     * @param tableNumber số hiển thị của bàn (chỉ ngữ cảnh khi đã quét QR)
     */
    public record PublicChatRequest(Long tableId, String tableNumber, String sessionId, String message) {
    }
}
