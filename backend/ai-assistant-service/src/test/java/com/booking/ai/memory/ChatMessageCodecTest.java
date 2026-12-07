package com.booking.ai.memory;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ChatMessageCodecTest {

    @Test
    void roundTripsRolesAndTextInOrder() {
        List<Message> original = List.of(
                new SystemMessage("Bạn là trợ lý nhà hàng"),
                new UserMessage("Đặt bàn 4 người lúc 19:00"),
                new AssistantMessage("Bạn cho mình xin số điện thoại nhé"));

        String json = ChatMessageCodec.encode(original);
        List<Message> decoded = ChatMessageCodec.decode(json);

        assertThat(decoded).hasSize(3);
        assertThat(decoded.get(0).getMessageType()).isEqualTo(MessageType.SYSTEM);
        assertThat(decoded.get(1).getMessageType()).isEqualTo(MessageType.USER);
        assertThat(decoded.get(2).getMessageType()).isEqualTo(MessageType.ASSISTANT);
        assertThat(decoded.get(1).getText()).isEqualTo("Đặt bàn 4 người lúc 19:00");
        assertThat(decoded.get(2).getText()).isEqualTo("Bạn cho mình xin số điện thoại nhé");
    }

    @Test
    void skipsBlankMessages() {
        String json = ChatMessageCodec.encode(List.of(
                new UserMessage("  "),
                new AssistantMessage(""),
                new UserMessage("món chay")));

        List<Message> decoded = ChatMessageCodec.decode(json);

        assertThat(decoded).hasSize(1);
        assertThat(decoded.getFirst().getText()).isEqualTo("món chay");
    }

    @Test
    void decodesNullAndEmptyAsEmptyList() {
        assertThat(ChatMessageCodec.decode(null)).isEmpty();
        assertThat(ChatMessageCodec.decode("")).isEmpty();
        assertThat(ChatMessageCodec.decode("[]")).isEmpty();
    }
}
