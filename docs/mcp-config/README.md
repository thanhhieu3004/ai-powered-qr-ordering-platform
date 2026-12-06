# Kết nối MCP server từ AI client

MCP server chạy tại `http://localhost:8084/mcp` (streamable HTTP + JSON-RPC 2.0).

## 1. Lấy access token (client credentials)

MCP server yêu cầu scope `mcp:read` / `mcp:write` (client `mcp-client` trong realm
`restaurant-realm`). Lấy token:

```bash
curl -s -X POST http://localhost:8180/realms/restaurant-realm/protocol/openid-connect/token \
  -d grant_type=client_credentials \
  -d client_id=mcp-client \
  -d client_secret=mcp-client-secret \
  -d scope="mcp:read mcp:write" | jq -r .access_token
```

Hoặc dùng script:

```powershell
pwsh ./scripts/keycloak-token.ps1
```

## 2. Claude Desktop

Copy `claude-desktop.json` vào:

- Windows: `%APPDATA%\Claude\claude_desktop_config.json`
- macOS: `~/Library/Application Support/Claude/claude_desktop_config.json`

Thay `<MCP_ACCESS_TOKEN>` bằng token ở bước 1.

## 3. Cursor

`~/.cursor/mcp.json` (hoặc `.cursor/mcp.json` trong project) — dùng `cursor.json`.

## 4. VS Code (Copilot agent mode)

Copy `vscode.mcp.json` thành `.vscode/mcp.json`; VS Code sẽ hỏi token khi khởi động server.

## 5. Test nhanh khi tắt security

Khi dev local có thể đặt `MCP_SECURITY_ENABLED=false` cho `mcp-server-service` và bỏ header
`Authorization` trong các config trên.

```bash
# initialize
curl -s -X POST http://localhost:8084/mcp \
  -H "Content-Type: application/json" \
  -H "Accept: application/json, text/event-stream" \
  -d '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-03-26","capabilities":{},"clientInfo":{"name":"curl","version":"1"}}}'

# tools/list (dùng Mcp-Session-Id trả về ở header initialize)
curl -s -X POST http://localhost:8084/mcp \
  -H "Content-Type: application/json" \
  -H "Accept: application/json, text/event-stream" \
  -H "Mcp-Session-Id: <session-id>" \
  -d '{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}'
```

## Tools/Resources/Prompts

| Loại | Tên | Mô tả |
|---|---|---|
| Tool | `find_dish_rag` | Tìm món theo mô tả + lọc dị ứng |
| Tool | `check_table_availability` | Bàn trống theo giờ/số khách |
| Tool | `create_booking` | Đặt bàn |
| Tool | `get_order_status` | Trạng thái đơn |
| Resource | `menu://today` | Menu hôm nay (JSON) |
| Resource | `policy://deposit` | Chính sách đặt cọc (Markdown) |
| Prompt | `combo_recommendation` | Mẫu tư vấn combo |
