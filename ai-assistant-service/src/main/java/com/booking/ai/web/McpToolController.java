package com.booking.ai.web;

import com.booking.common.dto.ApiResponse;
import com.booking.common.dto.ErrorCode;
import com.booking.common.exception.BusinessException;
import com.booking.common.util.JsonUtils;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Endpoint chẩn đoán/gọi trực tiếp các MCP tool mà AI assistant đang kết nối.
 *
 * <p>Hữu ích khi chưa cấu hình LLM: có thể kiểm chứng luồng OAuth2 + MCP end-to-end.</p>
 */
@RestController
@RequestMapping("/api/ai/mcp")
public class McpToolController {

    private final ObjectProvider<ToolCallbackProvider> toolProvider;

    public McpToolController(ObjectProvider<ToolCallbackProvider> toolProvider) {
        this.toolProvider = toolProvider;
    }

    @GetMapping("/tools")
    public Mono<ApiResponse<List<ToolInfo>>> tools() {
        return Mono.fromCallable(() -> ApiResponse.ok(callbacks().stream()
                        .map(callback -> new ToolInfo(
                                callback.getToolDefinition().name(),
                                callback.getToolDefinition().description()))
                        .toList()))
                .subscribeOn(Schedulers.boundedElastic());
    }

    @PostMapping("/tools/{name}")
    public Mono<ApiResponse<ToolResult>> call(@PathVariable String name,
                                              @RequestBody(required = false) Map<String, Object> arguments) {
        return Mono.fromCallable(() -> {
                    ToolCallback callback = callbacks().stream()
                            .filter(c -> c.getToolDefinition().name().equals(name))
                            .findFirst()
                            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND,
                                    "Không tìm thấy MCP tool: " + name));
                    String input = JsonUtils.toJson(arguments == null ? Map.of() : arguments);
                    return ApiResponse.ok(new ToolResult(name, callback.call(input)));
                })
                .subscribeOn(Schedulers.boundedElastic());
    }

    private List<ToolCallback> callbacks() {
        ToolCallbackProvider provider = toolProvider.getIfAvailable();
        if (provider == null) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE,
                    "MCP client chưa được cấu hình hoặc đang tắt");
        }
        try {
            return Arrays.asList(provider.getToolCallbacks());
        } catch (Exception ex) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE,
                    "Không kết nối được MCP server: " + ex.getMessage());
        }
    }

    public record ToolInfo(String name, String description) {
    }

    public record ToolResult(String name, String result) {
    }
}
