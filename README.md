# ai-powered-qr-ordering-platform

Hệ thống **gọi món tại bàn bằng QR** cho nhà hàng, xây dựng theo kiến trúc microservices với các kĩ thuật nâng cao:

- Redis **Token Bucket** Rate Limiting (API Gateway)
- **Redisson Distributed Lock** (khoá bàn khi gọi món)
- **State Machine** cho trạng thái bàn & đơn
- **Transactional Outbox** (đồng bộ event qua Kafka, không mất event)
- **gRPC** giữa `order-service` ↔ `menu-review-service`
- **Lua Script Redis** (trừ suất món khuyến mãi atomic)
- **pgvector + RAG** (tìm món theo mô tả tự nhiên)
- **MCP Server** (Level 3) + **AI Assistant / MCP Client** (Level 2) với SSE streaming

---

## Kiến trúc

```
Client ──▶ API Gateway ──▶ order-service ──(gRPC)──▶ menu-review-service
             (JWT,           (Table + QR, Order,               (Menu, Stock,
              Rate Limit,      State Machine,                   gRPC Server, Lua,
              Routing)         Redisson Lock, Outbox)          pgvector RAG)
                                    │                                   │
                                    │ Kafka                             │ Kafka
                                    ▼                                   ▼
                          payment-kitchen-service            (promo stock events)
                          (Payment Strategy, Idempotency,
                           KDS SSE / WebSocket)
                                    ▲
                                    │
                          mcp-server-service (MCP Tools/Resources/Prompts, OAuth2)
                                    ▲
                                    │ MCP (streamable-http)
                          ai-assistant-service (ChatClient, Redis ChatMemory, SSE)
```

## Cấu trúc repository

```
ai-powered-qr-ordering-platform/
├── backend/     # Maven multi-module: api-gateway, order-service, menu-review,
│                # payment-kitchen, mcp-server, ai-assistant, eureka-server, shared
├── frontend/    # Next.js 15 + TypeScript + Tailwind (xem frontend/README.md)
├── infra/       # Keycloak realm, PostgreSQL init, observability
├── scripts/     # e2e smoke test, perf
├── docs/        # plan, Postman collection, MCP config
└── docker-compose.yml
```

## Tech stack

| Thành phần | Version |
|---|---|
| Java | 21 LTS |
| Spring Boot | 3.5.16 |
| Spring Cloud | 2025.0.3 |
| Spring AI | 1.1.8 |
| Redisson | 4.6.1 |
| PostgreSQL + pgvector | pg16 |
| Kafka | 3.9 (KRaft) |
| Redis | 7 |
| Keycloak | 26.0 |

## Service & Port

| Service | Port | Ghi chú |
|---|---:|---|
| `eureka-server` | 8761 | Service discovery |
| `api-gateway` | 8087 | Entry point, JWT, rate limit |
| `order-service` | 8081 | Core bàn + QR + ordering |
| `menu-review-service` | 8082 | Menu, stock, gRPC |
| `payment-kitchen-service` | 8083 | Payment + KDS |
| `mcp-server-service` | 8084 | MCP server cho AI |
| `ai-assistant-service` | 8085 | Chat AI (MCP client) |

## Hạ tầng

| Thành phần | Port host | Ghi chú |
|---|---:|---|
| PostgreSQL | 5432 | 1 instance, nhiều DB: `order_db`, `menu_review_db`, `payment_kitchen_db` |
| Redis | 6379 | Cache, lock, rate limit, chat memory |
| Kafka | 29092 | Event bus (advertised `localhost:29092`) |
| Keycloak | 8180 | Realm `restaurant-realm` |

---

## Chạy local

Cách duy nhất: build và chạy toàn bộ stack bằng Docker. Maven/JDK/Node chạy **bên trong** container nên máy host **không cần cài** gì thêm.

```bash
# 1. Tạo file env
cp .env.example .env      # rồi điền OPENAI_API_KEY, MCP_CLIENT_SECRET nếu cần

# 2. Build + chạy toàn bộ (lần đầu có thể mất vài phút)
docker compose up -d --build

# 3. (tuỳ chọn) Bật observability: Prometheus + Grafana + Zipkin + Loki
docker compose --profile observability up -d --build
```

Sau khi sửa code, chạy lại đúng lệnh trên — Docker tự build lại image của service thay đổi rồi khởi động lại:

```bash
docker compose up -d --build                        # build lại tất cả
docker compose up -d --build order-service  # hoặc chỉ build lại service vừa sửa
```

Endpoint kiểm tra:
- Ứng dụng (web): http://localhost:3000
- API Gateway: http://localhost:8087
- Eureka: http://localhost:8761
- Keycloak: http://localhost:8180 (admin / admin)

## Tài khoản demo (Keycloak)

| Role | User | Password |
|---|---|---|
| ADMIN | `admin` | `admin` |
| WAITER | `waiter` | `waiter` |

Client service-to-service: `mcp-client` (client_credentials, secret `mcp-client-secret`, role `MCP_CLIENT`).

## API Gateway (Phase 1)

Điểm vào duy nhất: http://localhost:8087

- **Xác thực**: OAuth2 Resource Server dùng JWKS của Keycloak (`restaurant-realm`). Gửi kèm `Authorization: Bearer <access_token>`.
- **Relay danh tính**: gateway trích `sub` → `X-User-Id`, realm roles → `X-User-Roles`, scopes → `X-User-Scopes` rồi chuyển tiếp xuống service nội bộ. Header do client gửi lên luôn bị loại bỏ để tránh giả mạo.
- **Rate limit**: Redis **Token Bucket** (Lua script atomic) theo từng route; key là user id (đã xác thực) hoặc IP (ẩn danh). Response kèm `X-RateLimit-Remaining` / `X-RateLimit-Capacity`; vượt hạn mức trả **429**. Cấu hình tại `gateway.rate-limit.limits.*`.
- **Kháng lỗi**: Circuit Breaker + Retry (Resilience4j); khi service đích lỗi trả **503** qua `/fallback/{service}`. Nếu Redis gặp sự cố, rate limiter **fail-open**.

Lấy token để test:

```bash
curl -s -X POST http://localhost:8180/realms/restaurant-realm/protocol/openid-connect/token \
  -d grant_type=password -d client_id=api-gateway \
  -d username=waiter -d password=waiter | jq -r .access_token
```

Gọi thử qua gateway:

```bash
curl -H "Authorization: Bearer $TOKEN" http://localhost:8087/api/tables
```

## Order Service (Phase 2)

Core nghiệp vụ **bàn + QR gọi món** (`:8081`).

**Kỹ thuật chính**
- **QR ordering**: mỗi bàn có `qrCode` (UUID) + ảnh QR; khách quét QR → trang công khai `/t/{qrCode}` → gọi món trực tiếp.
- **State machine** cho bàn (`EMPTY → ORDERING → PAID → EMPTY`, nhánh `CANCELLED`) và đơn (`DRAFT → CONFIRMED → PREPARING → READY → SERVED → PAID`).
- **Redisson distributed lock** theo bàn/đơn; khoá bao ngoài transaction, có lease time chống deadlock.
- **Transactional Outbox**: event ghi cùng transaction nghiệp vụ, publisher nền (`@Scheduled` 1s) đẩy sang Kafka theo topic = `eventType` (at-least-once).
- **gRPC client** gọi `menu-review-service` để lấy giá/tên món và check tồn kho trước khi xác nhận đơn.
- **SSE** `GET /api/tables/{id}/status` đẩy trạng thái realtime theo bàn.

**API chính**

| Endpoint | Method | Mô tả |
|---|---|---|
| `/api/tables` | GET | Danh sách bàn kèm mã QR |
| `/api/tables/by-qr/{qrCode}` | GET | Tra cứu bàn theo QR (public) |
| `/api/tables/{id}/qr` | GET | Ảnh QR dạng PNG để in |
| `/api/tables/{id}/status` | GET | SSE trạng thái bàn/đơn |
| `/api/orders` | POST | Tạo đơn cho bàn |
| `/api/orders/{id}/items` | POST | Thêm món (lấy giá qua gRPC) |
| `/api/orders/{id}/confirm` | POST | Xác nhận (check tồn kho qua gRPC) |
| `/api/orders/{id}/prepare\|ready\|serve\|pay\|cancel` | POST | Chuyển trạng thái đơn |

**Kafka topics**: `table.status.changed`, `order.created`, `order.confirmed`, `order.status.changed`, `order.paid`, `order.cancelled`.

## Menu-Review Service (Phase 3)

Menu, tồn kho, khuyến mãi (`:8082` REST, `:9082` gRPC).

**Kỹ thuật chính**
- **gRPC server** (`MenuService`): check giá + tồn kho, batch check, dish detail và RAG search cho order-service.
- **Lua script Redis** trừ suất khuyến mãi atomic (`promo:stock:{dishId}`) — không race condition.
- **pgvector + RAG**: cột `embedding vector(1536)`, tìm món theo mô tả tự nhiên bằng cosine `<=>`. Chưa cấu hình OpenAI sẽ fallback tìm theo từ khoá.
- **Kafka**: consume `order.confirmed` → trừ tồn kho và phát `dish.stock.changed` / `promo.stock.depleted`.

**Bật RAG bằng OpenAI** (mặc định tắt để chạy không cần key):

```bash
export OPENAI_API_KEY=sk-...
export SPRING_AI_EMBEDDING=openai
export SPRING_AI_CHAT=openai
# rồi nạp embedding cho món:
curl -X POST http://localhost:8082/api/dishes/sync-embedding
```

**API chính**: `/api/categories`, `/api/dishes` (CRUD), `/api/dishes/rag`, `/api/dishes/sync-embedding`, `/api/combos`.

## Payment-Kitchen Service (Phase 4)

Thanh toán + Kitchen Display System (`:8083`).

**Kỹ thuật chính**
- **Payment Strategy Pattern**: `PaymentStrategy` với 2 cài đặt `VNPAY` (HMAC-SHA512) và `MOMO` (HMAC-SHA256); chọn theo `method`.
- **Idempotency**: header `Idempotency-Key` bắt buộc; cache response trong Redis (TTL 24h) + ràng buộc unique ở DB, trả lại kết quả cũ khi gọi lại.
- **Callback/IPN**: xác thực chữ ký, cập nhật giao dịch, tạo hoá đơn, phát Kafka `payment.success` / `payment.failed`.
- **KDS (SSE)**: consume `order.confirmed` → tạo đơn bếp → đẩy realtime qua `/api/kds/stream`; phát `kitchen.order.created` / `kitchen.food.ready`.

**API chính**

| Endpoint | Method | Mô tả |
|---|---|---|
| `/api/payment/pay` | POST | Tạo giao dịch (cần `Idempotency-Key`) |
| `/api/payment/vnpay/{return,ipn}` | GET | Callback/IPN VNPay |
| `/api/payment/momo/{return,ipn}` | GET/POST | Callback/IPN MoMo |
| `/api/payment/transactions/{id}` | GET | Trạng thái giao dịch |
| `/api/kds/stream?kitchenId=` | GET | SSE đơn bếp realtime |
| `/api/kds/orders?kitchenId=` | GET | Danh sách đơn bếp đang làm |
| `/api/kds/orders/{id}/status?status=` | POST | Đổi trạng thái (PREPARING/READY/SERVED) |

**Kafka topics**: consume `order.confirmed`; produce `payment.success`, `payment.failed`, `kitchen.order.created`, `kitchen.food.ready`.

## MCP Server (Phase 5)

MCP server Level 3 cho AI client, endpoint streamable HTTP `/mcp` (`:8084`).

**Tools (1)**: `find_dish_rag` — tìm món theo mô tả tự nhiên + lọc dị ứng (cần AI/RAG).
Tra cứu bàn theo QR và trạng thái đơn là thao tác read-only theo khoá xác định nên frontend gọi thẳng REST API, không qua MCP.
**Resources**: `menu://today`. **Prompt**: `combo_recommendation`.

**Bảo mật**: OAuth2 Resource Server (Keycloak), yêu cầu scope `mcp:read`/`mcp:write` cấp cho client `mcp-client` (xem `infra/keycloak/restaurant-realm.json`). Tắt cục bộ khi test bằng `MCP_SECURITY_ENABLED=false`.

**Cấu hình MCP client** (Claude Desktop / Cursor / VS Code):

```json
{
  "mcpServers": {
    "restaurant": { "url": "http://localhost:8084/mcp", "transport": "streamable-http" }
  }
}
```

**Kiểm tra nhanh** (khi tắt security): gửi `initialize` → nhận `Mcp-Session-Id` → gửi `tools/list`, `resources/list`, `prompts/list` tới `POST /mcp` với header `Accept: application/json, text/event-stream`.

Xem cấu hình sẵn cho Claude Desktop / Cursor / VS Code tại [`docs/mcp-config/`](docs/mcp-config/README.md).

## AI Assistant Service (Phase 6)

Chat AI cho App/Web (`:8085`), đóng vai **MCP client** (Level 2).

**Kỹ thuật chính**
- **MCP client** streamable-http tới `mcp-server-service`, xác thực **OAuth2 client-credentials** (Keycloak client `mcp-client`, scope `mcp:read mcp:write`); token được cache và tự refresh.
- Tool calling tự động: 4 MCP tool được đăng ký làm `ToolCallback` cho `ChatClient` (Spring AI 1.1.8).
- **Redis ChatMemory**: key `chat:memory:{sessionId}`, cửa sổ 50 message, TTL 24h; lịch sử khôi phục sau restart.
- **SSE streaming** (`Flux` / `text/event-stream`): event `session`, `token`, `done`, `error`.
- Khi chưa có `OPENAI_API_KEY`, service tự chạy **chế độ demo** (vẫn stream + lưu memory) để test pipeline mà không cần gọi LLM.

**API chính**

| Endpoint | Method | Mô tả |
|---|---|---|
| `/api/ai/chat/stream?sessionId=&message=` | GET | Chat SSE (message ngắn) |
| `/api/ai/chat/stream` | POST | Chat SSE với body `{sessionId, message}` |
| `/api/ai/sessions` | GET/POST | Liệt kê / tạo session |
| `/api/ai/sessions/{id}/history` | GET | Lịch sử hội thoại |
| `/api/ai/sessions/{id}` | DELETE | Xoá memory |
| `/api/ai/status` | GET | Demo mode? tool-calling? |
| `/api/ai/mcp/tools` | GET | Danh sách MCP tool đang kết nối |
| `/api/ai/mcp/tools/{name}` | POST | Gọi trực tiếp 1 MCP tool (test không cần LLM) |

**Bật LLM thật**:

```bash
export OPENAI_API_KEY=sk-...
export SPRING_AI_CHAT=openai
export AI_MODE=auto          # hoặc openai
```

**Test SSE**:

```bash
curl -N "http://localhost:8085/api/ai/chat/stream?sessionId=test&message=Xin%20chào"
```

Endpoint AI cũng được route qua gateway (`/api/ai/**`, rate limit `ai`) để FE chỉ cần gọi `http://localhost:8087`.

## Observability & Test (Phase 7)

**Metrics + tracing + dashboard** (bật profile `observability`):

```bash
docker compose --profile observability up -d zipkin prometheus loki promtail grafana
```

| Thành phần | URL | Ghi chú |
|---|---|---|
| Prometheus | http://localhost:9090 | Scrape `/actuator/prometheus` của 6 service + eureka |
| Grafana | http://localhost:3000 | `admin/admin`, dashboard **AI-Powered QR Ordering - Service Overview** |
| Zipkin | http://localhost:9411 | Trace liên service (Micrometer Tracing + Brave) |
| Loki | http://localhost:3100 | Log aggregation; Promtail gom log container qua Docker socket |
| Promtail | — | Chỉ chạy nội bộ, tự phát hiện container của compose project `ai-powered-qr-ordering-platform` |

Xem log theo service trong Grafana → **Explore** → datasource **Loki** → query
`{service="order-service"}` (label `service` lấy từ tên service compose).

**E2E smoke test** (health → JWT → bàn/QR → order → gRPC confirm → KDS → payment → AI/MCP/SSE):

```powershell
pwsh ./scripts/e2e-smoke.ps1
```

**Performance / reliability**:

- `scripts/perf/rate-limit.js` (k6): burst 1000 req/s vào gateway, kiểm tra 429 + header bucket.
- `scripts/perf/README.md`: gRPC (`ghz`), Lua promo atomic (`redis-benchmark`), SSE 500 kết nối (`oha`).
- `mvn -f backend/pom.xml -pl order-service -Dtest=OutboxPublisherTest test`: mô phỏng Kafka lỗi, event không mất và được publish lại khi Kafka sống.

**Bộ sưu tập Postman**: [`docs/postman/ai-powered-qr-ordering-platform.postman_collection.json`](docs/postman/ai-powered-qr-ordering-platform.postman_collection.json) — có sẵn test script tự lưu `token`, `tableId`, `qrCode`, `orderId`, `dishId`, `sessionId`.

## Frontend (Web UI)

Giao diện Next.js trong `frontend/`, gọi tập trung qua API Gateway (`http://localhost:8087`).

Frontend được build và chạy cùng toàn bộ stack (xem mục **Chạy local**):

```bash
docker compose up -d --build
# → http://localhost:3000
```

- **Khách hàng**: quét QR trên bàn → thực đơn + tìm món RAG → gọi món (SSE trạng thái), thanh toán VNPay/MoMo.
- **Nhân viên**: Kitchen Display realtime (SSE).
- **Quản trị**: CRUD món / danh mục / combo, quản lý bàn & mã QR, sync embedding.
- **Trợ lý AI**: chat streaming (SSE) + gọi trực tiếp MCP tool.

Đăng nhập bằng tài khoản demo (`waiter/waiter`, `admin/admin`). Chi tiết ở [`frontend/README.md`](frontend/README.md).

## Trạng thái triển khai

- [x] **Phase 0** — Repo + Infra (docker-compose, Keycloak realm, Eureka)
- [x] **Phase 0.5** — Shared module (protobuf + common)
- [x] Phase 1 — API Gateway (JWT, Token Bucket rate limit, Circuit Breaker)
- [x] Phase 2 — Order Service (State Machine, Redisson Lock, Outbox, gRPC client, SSE)
- [x] Phase 3 — Menu-Review (gRPC server, Lua promo, pgvector RAG)
- [x] Phase 4 — Payment-Kitchen (Strategy, Idempotency, KDS SSE)
- [x] Phase 5 — MCP Server (Tools/Resources/Prompts, OAuth2)
- [x] Phase 6 — AI Assistant (MCP client, Redis ChatMemory, SSE streaming)
- [x] Phase 7 — Integration test, observability (Prometheus/Grafana/Zipkin/Loki), Postman, docs
- [x] **Phase 8** — Frontend (Next.js + TypeScript + Tailwind): menu/RAG, order (SSE), payment, KDS (SSE), admin, AI chat (SSE)

Xem plan chi tiết tại [`docs/PLAN.md`](docs/PLAN.md).
