package com.qro.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

/**
 * Cấu hình cho AI assistant (model, bộ nhớ hội thoại, MCP client).
 */
@ConfigurationProperties(prefix = "ai.assistant")
public class AiAssistantProperties {

    /**
     * Chế độ trả lời: {@code auto} (dùng OpenAI nếu có API key), {@code openai} (luôn gọi model),
     * hoặc {@code demo} (không gọi model, trả lời mẫu để test pipeline SSE/MCP).
     */
    private String mode = "auto";

    private String systemPrompt = """
            Bạn là trợ lý gọi món của nhà hàng.
            Hãy dùng công cụ find_dish_rag để tìm món theo mô tả và lọc dị ứng.
            Luôn hỏi lại nếu thiếu thông tin cần thiết.
            Trả lời ngắn gọn, thân thiện, bằng ngôn ngữ của khách.
            """;

    /**
     * System prompt cho khách hàng: chỉ tư vấn/tra cứu, KHÔNG được đặt món hay ghi dữ liệu.
     */
    private String publicSystemPrompt = """
            Bạn là trợ lý tư vấn thực đơn thân thiện của nhà hàng, hỗ trợ mọi khách hàng trên website
            (cả khách vãng lai chưa chọn bàn lẫn khách đã quét QR tại bàn).
            Chỉ trả lời các câu hỏi về thực đơn, món ăn và dị ứng.
            Dùng công cụ find_dish_rag để tìm món phù hợp với mô tả và dị ứng của khách.
            Bạn KHÔNG có quyền đặt món: không được tạo, thêm, xác nhận, huỷ hay thanh toán đơn hàng,
            và không được gọi bất kỳ công cụ ghi dữ liệu nào.
            Nếu khách muốn đặt món, hướng dẫn khách quét QR trên bàn (nếu chưa chọn bàn) rồi tự bấm nút "Gọi món" trên giao diện.
            Không truy cập dữ liệu ngoài bàn của khách; khi khách chưa chọn bàn thì không nhắc tới bàn hay đơn hàng cụ thể.
            Trả lời ngắn gọn, thân thiện, bằng ngôn ngữ của khách.
            """;

    /**
     * Danh sách MCP tool được phép dùng cho khách quét QR (allow-list).
     *
     * <p>Chỉ giữ tool cần AI/reasoning. Tra cứu bàn theo QR và trạng thái đơn do
     * frontend gọi thẳng REST API nên không đưa vào allow-list.</p>
     */
    private List<String> publicTools = List.of("find_dish_rag");

    private Memory memory = new Memory();
    private Mcp mcp = new Mcp();

    public String getMode() {
        return mode;
    }

    public void setMode(String mode) {
        this.mode = mode;
    }

    public String getSystemPrompt() {
        return systemPrompt;
    }

    public void setSystemPrompt(String systemPrompt) {
        this.systemPrompt = systemPrompt;
    }

    public String getPublicSystemPrompt() {
        return publicSystemPrompt;
    }

    public void setPublicSystemPrompt(String publicSystemPrompt) {
        this.publicSystemPrompt = publicSystemPrompt;
    }

    public List<String> getPublicTools() {
        return publicTools;
    }

    public void setPublicTools(List<String> publicTools) {
        this.publicTools = publicTools;
    }

    public Memory getMemory() {
        return memory;
    }

    public void setMemory(Memory memory) {
        this.memory = memory;
    }

    public Mcp getMcp() {
        return mcp;
    }

    public void setMcp(Mcp mcp) {
        this.mcp = mcp;
    }

    public static class Memory {

        private int maxMessages = 50;
        private Duration ttl = Duration.ofHours(24);
        private String keyPrefix = "chat:memory:";
        /** Xoá hội thoại của bàn khi bàn về EMPTY (đã dọn). */
        private boolean resetOnTableCleared = true;

        public int getMaxMessages() {
            return maxMessages;
        }

        public void setMaxMessages(int maxMessages) {
            this.maxMessages = maxMessages;
        }

        public Duration getTtl() {
            return ttl;
        }

        public void setTtl(Duration ttl) {
            this.ttl = ttl;
        }

        public String getKeyPrefix() {
            return keyPrefix;
        }

        public void setKeyPrefix(String keyPrefix) {
            this.keyPrefix = keyPrefix;
        }

        public boolean isResetOnTableCleared() {
            return resetOnTableCleared;
        }

        public void setResetOnTableCleared(boolean resetOnTableCleared) {
            this.resetOnTableCleared = resetOnTableCleared;
        }
    }

    public static class Mcp {

        private boolean enabled = true;
        private String baseUrl = "http://localhost:8084";
        private String endpoint = "/mcp";
        private Duration requestTimeout = Duration.ofSeconds(30);
        private Duration connectTimeout = Duration.ofSeconds(5);
        private boolean initializeOnStartup = true;
        private Auth auth = new Auth();

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public String getEndpoint() {
            return endpoint;
        }

        public void setEndpoint(String endpoint) {
            this.endpoint = endpoint;
        }

        public Duration getRequestTimeout() {
            return requestTimeout;
        }

        public void setRequestTimeout(Duration requestTimeout) {
            this.requestTimeout = requestTimeout;
        }

        public Duration getConnectTimeout() {
            return connectTimeout;
        }

        public void setConnectTimeout(Duration connectTimeout) {
            this.connectTimeout = connectTimeout;
        }

        public boolean isInitializeOnStartup() {
            return initializeOnStartup;
        }

        public void setInitializeOnStartup(boolean initializeOnStartup) {
            this.initializeOnStartup = initializeOnStartup;
        }

        public Auth getAuth() {
            return auth;
        }

        public void setAuth(Auth auth) {
            this.auth = auth;
        }
    }

    public static class Auth {

        private boolean enabled = true;
        private String tokenUri =
                "http://localhost:8180/realms/restaurant-realm/protocol/openid-connect/token";
        private String clientId = "mcp-client";
        private String clientSecret = "mcp-client-secret";
        private String scope = "mcp:read mcp:write";

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getTokenUri() {
            return tokenUri;
        }

        public void setTokenUri(String tokenUri) {
            this.tokenUri = tokenUri;
        }

        public String getClientId() {
            return clientId;
        }

        public void setClientId(String clientId) {
            this.clientId = clientId;
        }

        public String getClientSecret() {
            return clientSecret;
        }

        public void setClientSecret(String clientSecret) {
            this.clientSecret = clientSecret;
        }

        public String getScope() {
            return scope;
        }

        public void setScope(String scope) {
            this.scope = scope;
        }
    }
}
