package com.booking.ai;

import com.booking.ai.memory.RedisChatMemoryRepository;
import com.booking.ai.service.AiChatService;
import com.booking.ai.service.ChatSessionService;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Kiểm tra context khởi động được khi chưa có OpenAI key / Redis / MCP server thật
 * (các kết nối được tạo lazy, MCP client tắt trong test).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.ai.model.chat=none",
        "spring.ai.openai.api-key=demo-not-set",
        "ai.assistant.mcp.enabled=false",
        "ai.assistant.mode=auto",
        "eureka.client.enabled=false",
        "spring.cloud.discovery.enabled=false"
})
class AiAssistantContextTest {

    @Autowired
    private ChatMemory chatMemory;

    @Autowired
    private RedisChatMemoryRepository repository;

    @Autowired
    private ChatSessionService sessionService;

    @Autowired
    private AiChatService chatService;

    @Test
    void contextLoadsAndFallsBackToDemoModeWithoutLlm() {
        assertThat(chatMemory).isNotNull();
        assertThat(repository).isNotNull();
        assertThat(sessionService).isNotNull();
        assertThat(chatService.isDemo()).isTrue();
        assertThat(chatService.hasToolCalling()).isFalse();
    }
}
