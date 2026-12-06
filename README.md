# booking-order-microservices

Hệ thống **Đặt bàn + Đặt món online** cho nhà hàng, xây dựng theo kiến trúc microservices với các kĩ thuật nâng cao:

- Redis **Token Bucket** Rate Limiting (API Gateway)
- **Redisson Distributed Lock** (khoá bàn khi đặt)
- **State Machine** cho trạng thái bàn & đơn
- **Transactional Outbox** (đồng bộ event qua Kafka, không mất event)
- **gRPC** giữa `booking-order-service` ↔ `menu-review-service`
- **Lua Script Redis** (trừ suất món khuyến mãi atomic)
- **pgvector + RAG** (tìm món theo mô tả tự nhiên)
- **MCP Server** (Level 3) + **AI Assistant / MCP Client** (Level 2) với SSE streaming

---

## Kiến trúc

```
Client ──▶ API Gateway ──▶ booking-order-service ──(gRPC)──▶ menu-review-service
             (JWT,           (Booking, Order,                  (Menu, Stock, Review,
              Rate Limit,      State Machine,                   gRPC Server, Lua,
              Routing)         Redisson Lock, Outbox)          pgvector RAG)
                                    │                                   │
                                    │ Kafka                             │ Kafka
                                    ▼                                   ▼
                          payment-kitchen-service            (promo stock, review events)
                          (Payment Strategy, Idempotency,
                           KDS SSE / WebSocket)
                                    ▲
                                    │
                          mcp-server-service (MCP Tools/Resources/Prompts, OAuth2)
                                    ▲
                                    │ MCP (streamable-http)
                          ai-assistant-service (ChatClient, Redis ChatMemory, SSE)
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
| `booking-order-service` | 8081 | Core booking + ordering |
| `menu-review-service` | 8082 | Menu, stock, review, gRPC |
| `payment-kitchen-service` | 8083 | Payment + KDS |
| `mcp-server-service` | 8084 | MCP server cho AI |
| `ai-assistant-service` | 8085 | Chat AI (MCP client) |

## Hạ tầng

| Thành phần | Port host | Ghi chú |
|---|---:|---|
| PostgreSQL | 5432 | 1 instance, nhiều DB: `booking_order_db`, `menu_review_db`, `payment_kitchen_db` |
| Redis | 6379 | Cache, lock, rate limit, chat memory |
| Kafka | 29092 | Event bus (advertised `localhost:29092`) |
| Keycloak | 8180 | Realm `restaurant-realm` |

---

## Chạy local

```bash
# 1. Tạo file env
cp .env.example .env      # rồi điền OPENAI_API_KEY, MCP_CLIENT_SECRET nếu cần

# 2. Khởi động hạ tầng
docker compose up -d postgres redis kafka keycloak

# 3. Build toàn bộ
mvn clean install -DskipTests

# 4. Chạy service discovery
docker compose up -d --build eureka
# hoặc: mvn -pl eureka-server spring-boot:run

# 5. (Các phase sau) chạy từng service nghiệp vụ
```

Endpoint kiểm tra:
- Eureka: http://localhost:8761
- Keycloak: http://localhost:8180 (admin / admin)

## Tài khoản demo (Keycloak)

| Role | User | Password |
|---|---|---|
| ADMIN | `admin` | `admin` |
| WAITER | `waiter` | `waiter` |
| CUSTOMER | `customer` | `customer` |

Client service-to-service: `mcp-client` (client_credentials, secret `mcp-client-secret`, role `MCP_CLIENT`).

## Trạng thái triển khai

- [x] **Phase 0** — Repo + Infra (docker-compose, Keycloak realm, Eureka)
- [x] **Phase 0.5** — Shared module (protobuf + common)
- [ ] Phase 1 — API Gateway (JWT, Token Bucket rate limit)
- [ ] Phase 2 — Booking-Order (State Machine, Redisson Lock, Outbox)
- [ ] Phase 3 — Menu-Review (gRPC, Lua, pgvector RAG, AI review job)
- [ ] Phase 4 — Payment-Kitchen (Strategy, Idempotency, KDS SSE)
- [ ] Phase 5 — MCP Server
- [ ] Phase 6 — AI Assistant (MCP client, chat memory, SSE)

Xem plan chi tiết tại `.opencode/plan/booking-order-microservices.md`.
