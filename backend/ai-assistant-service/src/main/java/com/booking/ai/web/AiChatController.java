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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.List;

/**
 * API chat AI: SSE streaming + quản lý session/lịch sử.
 *
 * <pre>
 * GET  /api/ai/chat/stream?sessionId=...&amp;message=...
 * POST /api/ai/chat/stream   {"sessionId":"...", "message":"..."}
 * GET  /api/ai/sessions
 * POST /api/ai/sessions
 * GET  /api/ai/sessions/{id}/history
 * DELETE /api/ai/sessions/{id}
 * </pre>
 */
@RestController
@RequestMapping("/api/ai")
public class AiChatController {

    private final AiChatService chatService;
    private final ChatSessionService sessionService;

    public AiChatController(AiChatService chatService, ChatSessionService sessionService) {
        this.chatService = chatService;
        this.sessionService = sessionService;
    }

    @GetMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<String>> stream(@RequestParam(required = false) String sessionId,
                                                @RequestParam String message) {
        return streamEvents(sessionId, message);
    }

    @PostMapping(value = "/chat/stream", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<String>> stream(@RequestBody ChatRequest request) {
        return streamEvents(request.sessionId(), request.message());
    }

    @PostMapping("/sessions")
    public Mono<ApiResponse<SessionResponse>> createSession() {
        return Mono.fromCallable(() -> ApiResponse.ok(new SessionResponse(sessionService.create())))
                .subscribeOn(Schedulers.boundedElastic());
    }

    @GetMapping("/sessions")
    public Mono<ApiResponse<List<String>>> listSessions() {
        return Mono.fromCallable(() -> ApiResponse.ok(sessionService.list()))
                .subscribeOn(Schedulers.boundedElastic());
    }

    @GetMapping("/sessions/{id}/history")
    public Mono<ApiResponse<List<ChatSessionService.MessageView>>> history(@PathVariable String id) {
        return Mono.fromCallable(() -> ApiResponse.ok(sessionService.history(id)))
                .subscribeOn(Schedulers.boundedElastic());
    }

    @DeleteMapping("/sessions/{id}")
    public Mono<ApiResponse<Void>> deleteSession(@PathVariable String id) {
        return Mono.fromCallable(() -> {
                    sessionService.delete(id);
                    return ApiResponse.<Void>ok();
                })
                .subscribeOn(Schedulers.boundedElastic());
    }

    @GetMapping("/status")
    public ApiResponse<StatusResponse> status() {
        return ApiResponse.ok(new StatusResponse(chatService.isDemo(), chatService.hasToolCalling()));
    }

    private Flux<ServerSentEvent<String>> streamEvents(String sessionId, String message) {
        if (message == null || message.isBlank()) {
            return Flux.just(event("error", "message không được để trống"));
        }
        String conversationId = (sessionId == null || sessionId.isBlank())
                ? sessionService.create()
                : sessionId;

        return Flux.concat(
                        Flux.just(event("session", conversationId)),
                        chatService.stream(conversationId, message)
                                .map(token -> event("token", token)),
                        Flux.just(event("done", "[DONE]")))
                .onErrorResume(ex -> Flux.just(event("error",
                        ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage())));
    }

    private static ServerSentEvent<String> event(String name, String data) {
        return ServerSentEvent.<String>builder(data).event(name).build();
    }

    public record ChatRequest(String sessionId, String message) {
    }

    public record SessionResponse(String sessionId) {
    }

    public record StatusResponse(boolean demo, boolean toolCalling) {
    }
}
