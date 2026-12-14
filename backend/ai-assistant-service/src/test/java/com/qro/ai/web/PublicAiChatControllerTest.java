package com.qro.ai.web;

import com.qro.ai.service.AiChatService;
import com.qro.ai.service.ChatSessionService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Khoá hội thoại công khai: theo bàn khi đã quét QR, theo sessionId riêng với khách vãng lai.
 */
class PublicAiChatControllerTest {

    @Test
    void tableCustomerUsesSharedTableConversation() {
        assertThat(PublicAiChatController.resolveConversationId(7L, null))
                .contains("table:7");
        // Bàn luôn được ưu tiên kể cả khi client gửi kèm sessionId.
        assertThat(PublicAiChatController.resolveConversationId(7L, UUID.randomUUID().toString()))
                .contains("table:7");
    }

    @Test
    void walkInCustomerUsesOwnGuestConversation() {
        String sessionId = UUID.randomUUID().toString();

        assertThat(PublicAiChatController.resolveConversationId(null, sessionId))
                .contains("guest:" + sessionId);
    }

    @Test
    void walkInCustomerWithoutTableCanStream() {
        AiChatService chatService = Mockito.mock(AiChatService.class);
        String sessionId = UUID.randomUUID().toString();
        when(chatService.streamPublic(eq("guest:" + sessionId), isNull(), isNull(), eq("Món chay?")))
                .thenReturn(Flux.just("ok"));
        PublicAiChatController controller =
                new PublicAiChatController(chatService, Mockito.mock(ChatSessionService.class));

        StepVerifier.create(controller.stream(
                        new PublicAiChatController.PublicChatRequest(null, null, sessionId, "Món chay?")))
                .assertNext(event -> {
                    assertThat(event.event()).isEqualTo("session");
                    assertThat(event.data()).isEqualTo("guest:" + sessionId);
                })
                .assertNext(event -> {
                    assertThat(event.event()).isEqualTo("token");
                    assertThat(event.data()).isEqualTo("ok");
                })
                .assertNext(event -> assertThat(event.event()).isEqualTo("done"))
                .verifyComplete();
        verify(chatService).streamPublic(eq("guest:" + sessionId), isNull(), isNull(), eq("Món chay?"));
    }

    @Test
    void tableCustomerStreamsUnderSharedTableConversation() {
        AiChatService chatService = Mockito.mock(AiChatService.class);
        when(chatService.streamPublic(eq("table:5"), eq(5L), eq("5"), eq("Hỏi bàn")))
                .thenReturn(Flux.just("ok"));
        PublicAiChatController controller =
                new PublicAiChatController(chatService, Mockito.mock(ChatSessionService.class));

        StepVerifier.create(controller.stream(
                        new PublicAiChatController.PublicChatRequest(5L, "5", null, "Hỏi bàn")))
                .assertNext(event -> assertThat(event.data()).isEqualTo("table:5"))
                .expectNextCount(2)
                .verifyComplete();
    }

    @Test
    void missingOrInvalidGuestSessionHasNoConversation() {
        assertThat(PublicAiChatController.resolveConversationId(null, null)).isEmpty();
        assertThat(PublicAiChatController.resolveConversationId(null, "  ")).isEmpty();
        assertThat(PublicAiChatController.resolveConversationId(null, "abc")).isEmpty();
        assertThat(PublicAiChatController.resolveConversationId(null, "../etc/passwd")).isEmpty();
        assertThat(PublicAiChatController.resolveConversationId(null, "a".repeat(65))).isEmpty();
    }
}
