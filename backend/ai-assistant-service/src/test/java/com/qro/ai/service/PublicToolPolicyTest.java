package com.qro.ai.service;

import com.qro.ai.AiAssistantProperties;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.DefaultToolDefinition;
import org.springframework.ai.tool.definition.ToolDefinition;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Bảo đảm khách chat AI công khai chỉ có tool đọc, không thể đặt/thêm/huỷ đơn.
 */
class PublicToolPolicyTest {

    @Test
    void defaultPublicToolsContainOnlyReadTools() {
        AiAssistantProperties properties = new AiAssistantProperties();

        assertThat(properties.getPublicTools())
                .containsExactly("find_dish_rag")
                .noneMatch(AiChatService::isMutatingTool);
    }

    @Test
    void filterRemovesMutatingToolsEvenWhenTheyAreAllowListed() {
        List<String> allowList = List.of(
                "find_dish_rag", "create_order", "add_item", "confirm_order",
                "cancel_order", "update_order", "get_order_status");
        ToolCallback[] callbacks = allowList.stream()
                .map(PublicToolPolicyTest::callback)
                .toArray(ToolCallback[]::new);

        ToolCallback[] filtered = AiChatService.filterPublicTools(callbacks, allowList);

        assertThat(Arrays.stream(filtered).map(c -> c.getToolDefinition().name()))
                .containsExactly("find_dish_rag", "get_order_status");
    }

    @Test
    void filterIgnoresMutatingToolsOutsideAllowList() {
        ToolCallback[] callbacks = {callback("find_dish_rag"), callback("delete_menu")};

        ToolCallback[] filtered = AiChatService.filterPublicTools(callbacks, List.of("find_dish_rag"));

        assertThat(filtered).hasSize(1);
        assertThat(filtered[0].getToolDefinition().name()).isEqualTo("find_dish_rag");
    }

    @Test
    void publicContextDiffersForTableAndGuest() {
        assertThat(AiChatService.publicContext(3L, "12"))
                .contains("bàn số 12")
                .contains("tableId=3");
        assertThat(AiChatService.publicContext(null, null))
                .contains("chưa quét QR")
                .contains("quét QR trên bàn");
    }

    private static ToolCallback callback(String name) {
        ToolCallback callback = mock(ToolCallback.class);
        ToolDefinition definition = new DefaultToolDefinition(name, "test tool", "{}");
        when(callback.getToolDefinition()).thenReturn(definition);
        return callback;
    }
}