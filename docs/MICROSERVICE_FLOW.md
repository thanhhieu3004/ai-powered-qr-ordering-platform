# 📘 Hướng Dẫn Luồng Của Mỗi Microservice

Tài liệu này dạy bạn luồng xử lý (request flow) của từng microservice trong hệ thống **Gọi món tại bàn bằng QR**. Mục tiêu là giúp bạn hiểu rõ: một yêu cầu từ client đi qua những bước nào, đến service nào, dùng kỹ thuật gì, trước khi bắt tay vào đọc code hoặc debug.

> ⚠️ **Cập nhật lớn**: phần **đặt bàn (booking)** đã được **loại bỏ**; thay bằng mô hình **mỗi bàn có một mã QR** để khách quét và gọi món trực tiếp. Một số sơ đồ bên dưới vẫn còn nhắc "booking" mang tính lịch sử — hãy đối chiếu với code hiện tại (`TableService`, `TableController`, `OrderService`) và README.

> Ngôn ngữ: Java 21, Spring Boot 3.5, Spring Cloud 2025, Spring AI 1.1.8.
> Cơ sở hạ tầng: PostgreSQL, Redis, Kafka, Keycloak, Eureka.

---

## 1. Tổng quan kiến trúc

```
Client ──▶ API Gateway ──▶ booking-order-service ──(gRPC)──▶ menu-review-service
              (JWT,           (Booking, Order,                  (Menu, Stock,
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

### Luồng dữ liệu lớn (Big Picture)

Một khách hàng đặt món ăn và thanh toán trải qua 4 service chính theo thứ tự:

1. **API Gateway** – điểm vào duy nhất: xác thực JWT, giới hạn tốc độ (rate limit), định tuyến.
2. **booking-order-service** – đặt bàn, tạo đơn, gọi món, chuyển trạng thái qua State Machine, ghi sự kiện vào Outbox → Kafka.
3. **menu-review-service** – nhận `order.confirmed` từ Kafka → trừ tồn kho (DB + Redis Lua cho promo), phát sự kiện tồn kho thay đổi.
4. **payment-kitchen-service** – thanh toán (VNPay/MoMo), tạo đơn bếp (KDS), đẩy realtime qua SSE.
5. **mcp-server-service** + **ai-assistant-service** – trợ lý AI gọi các công cụ MCP để tìm món, kiểm tra bàn, đặt bàn, xem trạng thái đơn.

---

## 2. Bản đồ dịch vụ & cổng (Port)

| Dịch vụ | Port | Nhiệm vụ chính | CSDL chính |
|---------|------|----------------|------------|
| `eureka-server` | 8761 | Service discovery (đăng ký & tìm kiếm service) | — |
| `api-gateway` | 8087 | Entry point: JWT, Token Bucket rate limit, Circuit Breaker, routing | — |
| `booking-order-service` | 8081 | Đặt bàn, gọi món, State Machine, Redisson Lock, Outbox, gRPC client, SSE | PostgreSQL (`booking_order_db`) |
| `menu-review-service` | 8082 (REST), 9082 (gRPC) | Menu, tồn kho, khuyến mãi, gRPC server, Lua promo, pgvector RAG | PostgreSQL (`menu_review_db`) |
| `payment-kitchen-service` | 8083 | Thanh toán VNPay/MoMo, Kitchen Display System (KDS SSE) | PostgreSQL (`payment_kitchen_db`) |
| `mcp-server-service` | 8084 | MCP Server (Tools/Resources/Prompts, OAuth2) | — |
| `ai-assistant-service` | 8085 | AI Assistant (MCP client, Redis ChatMemory, SSE streaming) | Redis (chat memory) |

---

## 3. Các kỹ thuật cốt lõi dùng xuyên suốt

| Kỹ thuật | Dùng ở đâu | Mục đích |
|----------|------------|----------|
| **JWT / OAuth2 Resource Server** | API Gateway, MCP Server | Xác thực & phân quyền |
| **Token Bucket (Lua, Redis)** | API Gateway | Giới hạn tốc độ theo user hoặc IP, fail-open khi Redis lỗi |
| **Redisson Distributed Lock** | booking-order-service | Khoá bàn/đơn để tránh race condition |
| **State Machine** | booking-order-service | Quản lý trạng thái bàn & đơn (chỉ cho phép chuyển hợp lệ) |
| **Transactional Outbox** | booking-order-service | Ghi sự kiện cùng transaction nghiệp vụ, publisher nền đẩy sang Kafka (at-least-once) |
| **gRPC** | booking-order ↔ menu-review | Lấy giá/tên món, kiểm tra tồn kho trước khi xác nhận đơn |
| **Lua Script (Redis)** | menu-review-service | Trừ suất khuyến mãi atomic, không race condition |
| **pgvector + RAG** | menu-review-service | Tìm món theo mô tả tự nhiên (cosine similarity) |
| **Payment Strategy** | payment-kitchen-service | Hỗ trợ VNPay + MoMo theo mẫu Strategy |
| **Idempotency (Redis + DB)** | payment-kitchen-service, booking-order-service | Tránh xử lý trùng khi gửi lại yêu cầu |
| **SSE (Server-Sent Events)** | booking-order, payment-kitchen, ai-assistant | Thêm trạng thái realtime cho client |
| **MCP (streamable-http)** | mcp-server ↔ ai-assistant | AI gọi công cụ (tool) của hệ thống nhà hàng |
| **Kafka** | Tất cả service nghiệp vụ | Event bus kết nối các service một cách bất đồng bộ |

---

## 4. Kafka Topics (tổng quan)

Các topic do **booking-order-service** sản xuất:

| Topic | Ý nghĩa | Người tiêu thụ |
|-------|---------|----------------|
| `booking.created` | Đặt bàn thành công | menu-review (chuẩn bị promo) |
| `booking.checked_in` | Khách check-in | — |
| `booking.cancelled` | Hủy đặt bàn | — |
| `table.status.changed` | Trạng thái bàn đổi | — |
| `order.created` | Tạo đơn | — |
| `order.confirmed` | Xác nhận đơn | menu-review (trừ tồn kho), payment-kitchen (tạo đơn bếp) |
| `order.status.changed` | Đơn thay đổi trạng thái | — |
| `order.paid` | Đơn đã thanh toán | — |
| `order.cancelled` | Hủy đơn | — |

Các topic do **payment-kitchen-service** sản xuất:

| Topic | Ý nghĩa |
|-------|---------|
| `payment.success` | Thanh toán thành công |
| `payment.failed` | Thanh toán thất bại |
| `kitchen.order.created` | Đơn bếp mới tạo |
| `kitchen.food.ready` | Món đã sẵn sàng |

---

## 5. Danh mục trạng thái (State Machine)

**Bàn (`TableStatus`):** `EMPTY → RESERVED → OCCUPIED → ORDERING → PAID → EMPTY`, có nhánh `CANCELLED`.

**Đơn (`OrderStatus`):** `DRAFT → CONFIRMED → PREPARING → READY → SERVED → PAID`, có nhánh `CANCELLED`.

---

Tiếp theo: **Phần 2 – Luồng chi tiết API Gateway**.
# Phần 2 — Luồng chi tiết: API Gateway (`api-gateway`, port 8087)

API Gateway là **điểm vào duy nhất** của hệ thống. Tất cả yêu cầu từ client (web, mobile, AI assistant) đều đi qua gateway trước khi được định tuyến xuống service nội bộ.

---

## 2.1 Luồng xử lý một yêu cầu (Request Flow)

```
Client (có Access Token từ Keycloak)
        │
        ▼
┌─────────────────────────────────────────────────────────┐
│ 1. SecurityHeaderGlobalFilter (GlobalFilter, order cao) │
│    - Lấy Principal từ JWT (đã xác thực bởi OAuth2 RS)   │
│    - Trích sub → X-User-Id                              │
│    - Trích realm roles → X-User-Roles                   │
│    - Trích scopes → X-User-Scopes                       │
│    - LOẠI BỎ header X-User-*/X-User-Roles/X-User-Scopes│
│      do client gửi lên (tránh giả mạo danh tính)        │
│    - Set lại header mới từ JWT (nguồn chính đáng)       │
└─────────────────────────────────────────────────────────┘
        │
        ▼
┌─────────────────────────────────────────────────────────┐
│ 2. TokenBucketRateLimiterGatewayFilterFactory           │
│    - Giải quyết khoá (KeyResolver):                     │
│      Ưu tiên X-User-Id (đã xác thực) → "user:<id>"       │
│      Nếu không có → IP của client → "ip:<ip>"           │
│    - Chạy Lua script trên Redis (Token Bucket atomic)   │
│    - Nếu hết token → trả 429 Too Many Requests          │
│      kèm header X-RateLimit-Remaining / Capacity        │
│    - Nếu Redis lỗi → fail-open (cho request đi tiếp)    │
└─────────────────────────────────────────────────────────┘
        │
        ▼
┌─────────────────────────────────────────────────────────┐
│ 3. Circuit Breaker + Retry (Resilience4j)               │
│    - GET: retry 2 lần nếu 502/503/504                   │
│    - Nếu service đích l� liên tục → CB mở → fallback    │
│      trả 503 qua /fallback/{service}                    │
└─────────────────────────────────────────────────────────┘
        │
        ▼
┌─────────────────────────────────────────────────────────┐
│ 4. Route qua Spring Cloud LoadBalancer (Eureka)         │
│    - lb://booking-order-service, lb://menu-review-...   │
│    - Giải quyết instance trực tiếp từ Eureka            │
└─────────────────────────────────────────────────────────┘
        │
        ▼
   Service nội bộ xử lý và trả về phản hồi
```

---

## 2.2 Định tuyến (Route Config)

| Route | Path | Destination | Rate limit | Circuit Breaker |
|-------|------|-------------|------------|-----------------|
| booking-order-orders | `/api/orders/**` | lb://booking-order-service | `orders` | bookingOrderCB |
| booking-order-tables | `/api/tables/**` | lb://booking-order-service | `tables` | bookingOrderCB |
| menu-review-service | `/api/menu/**`, `/api/dishes/**`, `/api/categories/**`, `/api/combos/**` | lb://menu-review-service | `menu` | menuReviewCB |
| payment-kitchen-payment | `/api/payment/**` | lb://payment-kitchen-service | `payment` | paymentKitchenCB |
| payment-kitchen-kds | `/api/kds/**` | lb://payment-kitchen-service | `kds` | paymentKitchenCB |
| ai-assistant | `/api/ai/**` | lb://ai-assistant-service | `ai` | **Không** CB (SSE stream dài) |

> Đối với route `/api/ai/**`: tắt response-timeout toàn cục và **không bọc CircuitBreaker/TimeLimiter** để stream SSE dài không bị cắt.

---

## 2.3 Bảo mật (SecurityConfig)

- Gateway là **OAuth2 Resource Server**: xác thực JWT do Keycloak phát hành (JWKS).
- Endpoint công khai (permitAll): `/actuator/health/**`, `/actuator/info`, `/fallback/**`, `GET /api/menu/**`, `GET /api/dishes/**` (khách ẩn danh có thể xem menu, rate limit theo IP).
- Mọi yêu cầu khác phải `authenticated` (có JWT hợp lệ).
- CORS cho phép tất cả origin, expose header `X-RateLimit-Remaining` / `X-RateLimit-Capacity`.

---

## 2.4 Ví dụ thực tế

Lấy token từ Keycloak (password grant, client `api-gateway`):

```bash
curl -s -X POST http://localhost:8180/realms/restaurant-realm/protocol/openid-connect/token \
  -d grant_type=password -d client_id=api-gateway \
  -d username=customer -d password=customer | jq -r .access_token
```

Gọi qua gateway (kèm JWT):

```bash
curl -H "Authorization: Bearer $TOKEN" \
  http://localhost:8087/api/tables/available?startTime=2026-12-07T19:00:00Z&endTime=2026-12-07T21:00:00Z&partySize=2
```

Phản hồi kèm header rate limit:

```
X-RateLimit-Remaining: 9
X-RateLimit-Capacity: 10
```

Nếu vượt giới hạn:

```
HTTP/1.1 429 Too Many Requests
Retry-After: 1
Content-Type: application/json

{"success":false,"error":{"code":"RATE_LIMITED","message":"..."}}
```

---

Tiếp theo: **Phần 3 – Luồng chi tiết Booking-Order Service**.
# Phần 3 — Luồng chi tiết: Booking-Order Service (`booking-order-service`, port 8081)

Đây là **service nghiệp vụ cốt lõi** xử lý đặt bàn và gọi món. Sử dụng State Machine, Redisson Distributed Lock, Transactional Outbox, gRPC client, SSE.

---

## 3.1 Luồng đặt bàn (Create Booking)

```
Client ──POST /api/bookings──▶ BookingController ──▶ BookingService
                                (Idempotency-Key header bắt buộc)
        │
        ▼
┌─────────────────────────────────────────────────────────────────────┐
│ 1. Validate cửa sổ thời gian: endTime phải sau startTime            │
│ 2. Kiểm tra Idempotency-Key (bắt buộc, thiếu → 400)                │
│ 3. Redisson lock theo bàn: tableLock(tableId)                      │
│    └─ Trong lock, chạy TransactionTemplate (transaction)           │
│       a. Kiểm tra idempotency: cùng key đã dùng?                   │
│          - Có → trả lại booking cũ (idempotent)                    │
│          - Không → tiếp tục                                         │
│       b. Lấy thông tin bàn (requireTable), kiểm tra sức chứa      │
│       c. Kiểm tra trùng giờ: tồn booking CONFIRMED/CHECKED_IN      │
│          trùng khoảng thời gian trên cùng bàn? → 409 conflict      │
│       d. Tạo Booking mới (UUID), saveAndFlush                      │
│       e. Nếu bàn đang EMPTY → chuyển trạng thái qua TableEvent.RESERVE│
│          (TableStateMachine: EMPTY → RESERVED), ghi outbox         │
│       f. Ghi sự kiện vào Outbox (cùng transaction):                │
│          topic = booking.created, payload = BookingCreated         │
└─────────────────────────────────────────────────────────────────────┘
        │
        ▼
   Commit transaction (dữ liệu + outbox event ghi cùng lúc)
        │
        ▼
┌─────────────────────────────────────────────────────────────────────┐
│ 4. Sau transaction commit:                                          │
│    - Broadcast SSE đến client theo bookingId (trạng thái mới)       │
│    - Trả về BookingResponse                                         │
└─────────────────────────────────────────────────────────────────────┘
        │
        ▼
   OutboxPublisher (nền, @Scheduled mỗi 1s) đọc outbox chưa publish
        │
        ▼
   Gửi event booking.created lên Kafka topic "booking.created"
```

### State Machine của Bàn (TableStatus)
`EMPTY → RESERVED → OCCUPIED → ORDERING → PAID → EMPTY`, có nhánh `CANCELLED`.

Sự kiện quan trọng: `RESERVE` (đặt bàn), `CHECK_IN` (check-in), `START_ORDER` (bắt đầu gọi món), `PAY` (thanh toán), `CANCEL` (hủy).

---

## 3.2 Luồng check-in (Check In)

```
POST /api/bookings/{id}/checkin
        │
        ▼
BookingService.checkIn(bookingId)
        │
        ▼
┌─────────────────────────────────────────────────────────────────────┐
│ 1. Redisson lock theo đơn: "booking:" + bookingId                  │
│ 2. Transaction:                                                     │
│    - Lấy booking, kiểm tra status == CONFIRMED (không → 409)       │
│    - Đặt status = CHECKED_IN, lưu                                  │
│    - Chuyển bàn qua TableEvent.CHECK_IN (RESERVED → OCCUPIED)      │
│    - Ghi outbox: booking.checked_in                                │
└─────────────────────────────────────────────────────────────────────┘
        │
        ▼
   Broadcast SSE: "Khách đã check-in, bàn chuyển sang OCCUPIED"
   Trả về BookingResponse
```

---

## 3.3 Luồng hủy đặt bàn (Cancel Booking)

```
POST /api/bookings/{id}/cancel
        │
        ▼
BookingService.cancel(bookingId)
        │
        ▼
┌─────────────────────────────────────────────────────────────────────┐
│ 1. Redisson lock theo đơn: "booking:" + bookingId                  │
│ 2. Transaction:                                                     │
│    - Kiểm tra status CONFIRMED hoặc CHECKED_IN (không → 409)       │
│    - Đặt status = CANCELLED, lưu                                   │
│    - Nếu bàn có thể chuyển theo TableEvent.CANCEL → chuyển bàn     │
│    - Ghi outbox: booking.cancelled                                 │
└─────────────────────────────────────────────────────────────────────┘
        │
        ▼
   Broadcast SSE: "Đặt bàn đã hủy"
   Trả về BookingResponse
```

---

## 3.4 Luồng tạo đơn (Create Order)

```
POST /api/orders  (kèm bookingId, tableId)
        │
        ▼
OrderService.create(request)
        │
        ▼
┌─────────────────────────────────────────────────────────────────────┐
│ 1. Redisson lock theo bàn: tableLock(tableId)                      │
│ 2. Transaction:                                                     │
│    - Lấy bàn, kiểm tra status OCCUPIED hoặc ORDERING               │
│    - Nếu OCCUPIED → chuyển qua TableEvent.START_ORDER (→ ORDERING)  │
│    - Tạo CustomerOrder mới (UUID, status = DRAFT), lưu             │
│    - Ghi outbox: order.created                                     │
└─────────────────────────────────────────────────────────────────────┘
        │
        ▼
   Broadcast SSE: "Tạo đơn thành công"
   Trả về OrderResponse
```

---

## 3.5 Luồng thêm món (Add Item)

```
POST /api/orders/{id}/items  (kèm dishId, quantity, note)
        │
        ▼
OrderService.addItem(orderId, request)
        │
        ▼
┌─────────────────────────────────────────────────────────────────────┐
│ 1. Redisson lock theo đơn: orderLock(orderId)                      │
│ 2. Transaction:                                                     │
│    - Kiểm tra đơn status == DRAFT (không → 409)                    │
│    - Gọi gRPC menu-review-service: getDishDetail(dishId)          │
│      (lấy giá, tên, active status)                                 │
│    - Nếu món không active → 409                                    │
│    - Thêm OrderItem vào đơn, lưu                                   │
└─────────────────────────────────────────────────────────────────────┘
        │
        ▼
   Broadcast SSE: "Đã thêm món vào đơn"
   Trả về OrderResponse
```

> gRPC client `MenuGrpcClient` gọi `menu-review-service` ở cổng 9082. Nếu gRPC lỗi → ném `BusinessException` (SERVICE_UNAVAILABLE).

---

## 3.6 Luồng xác nhận đơn (Confirm Order)

```
POST /api/orders/{id}/confirm
        │
        ▼
OrderService.confirm(orderId)
        │
        ▼
┌─────────────────────────────────────────────────────────────────────┐
│ 1. Redisson lock theo đơn: orderLock(orderId)                      │
│ 2. Transaction:                                                     │
│    - Kiểm tra đơn có ít nhất 1 món (không → 409)                   │
│    - requireStockAvailable(order):                                 │
│      - Dùng gRPC batchCheck(items) lên menu-review-service          │
│      - Nếu bất kỳ món nào hết hàng → 409 conflict                  │
│    - OrderStateMachine.fire(DRAFT, CONFIRM) → CONFIRMED            │
│    - Đặt status = CONFIRMED, lưu                                   │
│    - Ghi outbox: order.confirmed (kèm danh sách món, số lượng)     │
└─────────────────────────────────────────────────────────────────────┘
        │
        ▼
   Broadcast SSE: "Đơn đã xác nhận, chuyển tới bếp"
   Trả về OrderResponse
   → Kafka topic "order.confirmed" được consume bởi:
      • menu-review-service (trừ tồn kho thực)
      • payment-kitchen-service (tạo đơn bếp KDS)
```

---

## 3.7 Luồng chuyển trạng thái đơn (Prepare / Ready / Serve / Pay / Cancel)

Các endpoint: `POST /api/orders/{id}/prepare|ready|serve|pay|cancel`

```
OrderService.transition(orderId, event, topic, message)
        │
        ▼
┌─────────────────────────────────────────────────────────────────────┐
│ 1. Redisson lock theo đơn: orderLock(orderId)                      │
│ 2. Transaction:                                                     │
│    - OrderStateMachine.fire(status, event) → next status           │
│    - Cập nhật status, lưu                                          │
│    - Nếu event = PAY:                                              │
│      • Chuyển bàn qua TableEvent.PAY (ORDERING → PAID)             │
│      • Ghi outbox: order.paid                                      │
│    - Nếu event khác PAY: ghi outbox order.status.changed           │
└─────────────────────────────────────────────────────────────────────┘
        │
        ▼
   Broadcast SSE (kèm bookingId nếu có)
   Trả về OrderResponse
```

### State Machine của Đơn (OrderStatus)
`DRAFT → CONFIRMED → PREPARING → READY → SERVED → PAID`, có nhánh `CANCELLED`.

---

## 3.8 SSE trạng thái đặt bàn / đơn

```
GET /api/bookings/{id}/status
        │
        ▼
BookingService.streamStatus(bookingId)
        │
        ▼
   BookingStatusStream.register(bookingId) → trả về SseEmitter
   Client lắng nghe event: session, token, done, error
```

Mỗi khi trạng thái thay đổi (booking hoặc order), `BookingStatusStream.publish(...)` đẩy `StatusUpdate` tới tất cả emitter đang lắng nghe bookingId đó.

---

## 3.9 Transactional Outbox (OutboxWriter + OutboxPublisher)

**OutboxWriter** (gọi trong transaction nghiệp vụ):
- Ghi bảng `outbox_event` cùng transaction với dữ liệu nghiệp vụ.
- Trường: `aggregate_type`, `aggregate_id`, `event_type` (topic), `payload` (JSON), `created_at`, `published_at` (null ban đầu).

**OutboxPublisher** (`@Scheduled` mỗi 1 giây):
- Đọc top 100 sự kiện chưa `published_at`, sắp xếp theo `created_at` ASC.
- Với mỗi sự kiện: gửi Kafka (`kafkaTemplate.send(topic, key, payload).get(5s)`).
- Nếu thành công → đánh dấu `published_at = now`.
- Nếu thất bại → dừng batch, thử lại lần sau (at-least-once, giữ thứ tự).

---

## 3.10 API chính của Booking-Order Service

| Endpoint | Method | Mô tả |
|----------|--------|-------|
| `/api/tables` | GET | Danh sách tất cả bàn |
| `/api/tables/available` | GET | Bàn trống theo startTime, endTime, partySize |
| `/api/bookings` | POST | Đặt bàn (cần Idempotency-Key) |
| `/api/bookings/{id}` | GET | Xem chi tiết đặt bàn |
| `/api/bookings/{id}/checkin` | POST | Check-in |
| `/api/bookings/{id}/cancel` | POST | Hủy đặt bàn |
| `/api/bookings/{id}/status` | GET | SSE trạng thái realtime |
| `/api/orders` | POST | Tạo đơn |
| `/api/orders/{id}` | GET | Xem chi tiết đơn |
| `/api/orders/{id}/items` | POST | Thêm món (gRPC lấy giá) |
| `/api/orders/{id}/confirm` | POST | Xác nhận đơn (gRPC check tồn kho) |
| `/api/orders/{id}/prepare` | POST | Bếp bắt đầu chế biến |
| `/api/orders/{id}/ready` | POST | Món sẵn sàng |
| `/api/orders/{id}/serve` | POST | Đã phục vụ |
| `/api/orders/{id}/pay` | POST | Thanh toán |
| `/api/orders/{id}/cancel` | POST | Hủy đơn |

---

Tiếp theo: **Phần 4 – Luồng chi tiết Menu-Review Service**.
# Phần 4 — Luồng chi tiết: Menu-Review Service (`menu-review-service`, port 8082 REST, 9082 gRPC)

Service quản lý **menu, tồn kho, khuyến mãi**. Là phía server của gRPC (được booking-order-service gọi) và là consumer của Kafka topic `order.confirmed`.

---

## 4.1 Kiến trúc nội bộ

```
Client gRPC (booking-order) ──▶ gRPC Server (MenuService, port 9082)
                              │
                              ▼
                          DishService (check giá, tồn kho, detail)

Client REST ──▶ REST Controllers (DishController, CategoryController,
              ComboController) ──▶ Services ──▶ PostgreSQL

Kafka Consumer ──▶ OrderEventConsumer ──▶ StockService (trừ tồn kho)
              (topic: order.confirmed)
```

---

## 4.2 Luồng gRPC: Check giá và tồn kho (được gọi bởi booking-order-service)

Khi `OrderService.confirm(orderId)` trong booking-order-service cần kiểm tra tồn kho trước khi xác nhận đơn:

```
booking-order-service (gRPC client)
        │ batchCheck([{dishId, quantity}, ...])
        ▼
menu-review-service (gRPC server, MenuService)
        │
        ▼
┌─────────────────────────────────────────────────────────────────────┐
│ DishService hoặc StockService nhận danh sách CheckRequest           │
│ Với mỗi món:                                                        │
│   - Lấy Dish từ DB                                                  │
│   - So sánh stock hiện có với quantity yêu cầu                      │
│   - Trả về CheckResponse {dishId, available, errorMessage}          │
└─────────────────────────────────────────────────────────────────────┘
        │
        ▼
   Nếu tất cả available == true → booking-order tiếp tục confirm
   Nếu có món available == false → ném BusinessException (hết hàng)
```

---

## 4.3 Luồng CRUD món (Dish)

```
POST /api/dishes  (Admin tạo món mới)
        │
        ▼
DishService.create(request)
        │
        ▼
┌─────────────────────────────────────────────────────────────────────┐
│ 1. Tạo đối tượng Dish (name, description, price, categoryId, ...)   │
│ 2. Lưu Dish vào PostgreSQL                                          │
│ 3. initializePromo(saved):                                          │
│    - Nếu promoStock > 0 → PromoStockService.setStock(dishId, qty)   │
│      (ghi vào Redis key "promo:stock:{dishId}")                     │
│ 4. dishEmbeddingService.embedDish(saved):                           │
│    - Tạo embedding vector cho món (nếu có OpenAI), lưu pgvector     │
└─────────────────────────────────────────────────────────────────────┘
```

`PUT /api/dishes/{id}` và `DELETE /api/dishes/{id}` tuân thủ tương tự (update/xóa DB, cập nhật promo stock, embed lại).

---

## 4.4 Luồng trừ suất khuyến mãi atomic (Promo Stock, Lua + Redis)

Khi muốn đặt món khuyến mãi, cần đảm bảo nhiều instance không cùng trừ quá số suất còn lại:

```
PromoStockService.tryDecrement(dishId, quantity)
        │
        ▼
┌─────────────────────────────────────────────────────────────────────┐
│ Chạy Lua script (scripts/promo_stock.lua) trên Redis:               │
│   - Đọc giá trị hiện tại của key "promo:stock:{dishId}"             │
│   - Nếu key chưa tồn tại → trả về -2                                │
│   - Nếu giá trị >= quantity → trừ và trả về số còn lại (>= 0)       │
│   - Nếu giá trị < quantity → trả về -1 (không đủ)                   │
│ Redis đảm bảo script chạy đơn luồng → không race condition          │
└─────────────────────────────────────────────────────────────────────┘
        │
        ▼
   Kết quả: số suất còn lại, hoặc -1 / -2
```

> Lưu ý: Suất khuyến mãi được trừ **trước** khi confirm đơn (qua gRPC check trong booking-order). Khi đơn đã confirm, `StockService.decrementPromoStock` trừ tồn kho thực trong DB và phát event `promo.stock.depleted` nếu hết suất.

---

## 4.5 Luồng trừ tồn kho khi đơn xác nhận (Kafka Consumer)

```
Kafka topic: order.confirmed  (do booking-order-service sản xuất)
        │
        ▼
OrderEventConsumer.onOrderConfirmed(payload)
        │
        ▼
┌─────────────────────────────────────────────────────────────────────┐
│ 1. Parse JSON payload, lấy danh sách items (dishId, quantity)       │
│ 2. Với mỗi món:                                                     │
│    - StockService.decrementStock(dishId, quantity)                  │
│      • DishRepository.decrementStock(dishId, quantity) (SQL update) │
│      • Nếu updated == 0 → log.warn (không đủ tồn kho)               │
│      • Nếu thành công → publish Kafka: dish.stock.changed           │
│    - Nếu món có promoStock → StockService.decrementPromoStock(...)  │
│      • Trừ promo stock trong DB                                     │
│      • Nếu promoStock <= 0 → publish: promo.stock.depleted          │
└─────────────────────────────────────────────────────────────────────┘
```

`OrderEventConsumer` cũng lắng nghe `booking.created` (chỉ log, demo chuẩn bị tồn kho).

---

## 4.6 Luồng RAG Search (tìm món theo mô tả tự nhiên)

```
GET /api/dishes/rag?query=...&allergies=...&limit=...
        │
        ▼
DishService.ragSearch(query, allergies, limit)
        │
        ▼
RagSearchService.search(query, allergies, limit)
        │
        ▼
┌─────────────────────────────────────────────────────────────────────┐
│ 1. EmbeddingService.embed(query) → vector (nếu có OpenAI)           │
│ 2. Nếu có vector:                                                   │
│    - dishVectorRepository.search(vector, candidateLimit)            │
│      (pgvector cosine similarity <=> )                              │
│ 3. Nếu không có embedding (chưa cấu hình OpenAI):                   │
│    - textSearch(query): tìm theo từ khóa trong name/description     │
│ 4. Lọc dị ứng: loại bỏ món chứa allergen mà khách bị dị ứng         │
│ 5. Giới hạn kết quả theo limit                                      │
└─────────────────────────────────────────────────────────────────────┘
```

Để bật RAG thật:
```bash
export OPENAI_API_KEY=sk-...
export SPRING_AI_EMBEDDING=openai
curl -X POST http://localhost:8082/api/dishes/sync-embedding
```

---

## 4.7 API chính của Menu-Review Service

| Endpoint | Method | Mô tả |
|----------|--------|-------|
| `/api/categories` | GET | Danh mục món |
| `/api/dishes` | GET/POST | CRUD món ăn |
| `/api/dishes/{id}` | GET/PUT/DELETE | Chi tiết / cập nhật / xóa món |
| `/api/dishes/rag` | GET | Tìm món theo mô tả tự nhiên (RAG) |
| `/api/dishes/sync-embedding` | POST | Nạp embedding cho tất cả món |
| `/api/combos` | GET | Danh sách combo |
| gRPC `:9082` | — | MenuService: check giá/tồn kho, batch check, dish detail, RAG |

---

## 4.8 Kafka topics do Menu-Review consume & produce

| Hành động | Topic | Hướng |
|-----------|-------|-------|
| Nhận `order.confirmed` | `order.confirmed` | Consume → trừ tồn kho |
| Phát tồn kho thay đổi | `dish.stock.changed` | Produce |
| Phát hết suất promo | `promo.stock.depleted` | Produce |
| Nhận `booking.created` (demo) | `booking.created` | Consume (chỉ log) |

---

Tiếp theo: **Phần 5 – Luồng chi tiết Payment-Kitchen Service**.
# Phần 5 — Luồng chi tiết: Payment-Kitchen Service (`payment-kitchen-service`, port 8083)

Service xử lý **thanh toán (VNPay, MoMo)** và **Kitchen Display System (KDS)**. Là consumer của Kafka topic `order.confirmed` (tạo đơn bếp) và producer các topic thanh toán / bếp.

---

## 5.1 Kiến trúc nội bộ

```
Kafka Consumer ──▶ OrderConfirmedConsumer ──▶ KitchenService
              (topic: order.confirmed)       │
                                             ▼
                                          Tạo KitchenOrder
                                             │
                                             ▼
                                          KdsSseRegistry (SSE broadcast)
                                             │
                                             ▼
                                          Kafka: kitchen.order.created

Client ──▶ PaymentController ──▶ PaymentService ──▶ PaymentStrategy (VNPay/MoMo)
                              │
                              ▼
                          IdempotencyService (Redis + DB)
                              │
                              ▼
                          PaymentTransaction + Invoice (PostgreSQL)

Callback/IPN ──▶ PaymentService.handleCallback ──▶ Kafka: payment.success/failed
```

---

## 5.2 Luồng tạo giao dịch thanh toán (Pay)

```
POST /api/payment/pay  (kèm Idempotency-Key header, bookingId, orderId, amount, method)
        │
        ▼
PaymentService.pay(request, idempotencyKey)
        │
        ▼
┌─────────────────────────────────────────────────────────────────────┐
│ 1. Kiểm tra Idempotency-Key (bắt buộc, thiếu → 400)                │
│ 2. Chọn PaymentStrategy theo method (VNPAY hoặc MOMO)               │
│ 3. Fast path: IdempotencyService.findResult(key)                    │
│    - Nếu có cache trong Redis → trả về kết quả cũ (reused = true)   │
│ 4. IdempotencyService.acquireLock(key) (Redis SET IF ABSENT 30s)   │
│ 5. Kiểm tra DB: transaction đã tồn tại theo idempotency key?        │
│    - Có → trả về phản hồi cũ, lưu cache, kết thúc                   │
│ 6. Tạo PaymentTransaction mới (PENDING), lưu DB                     │
│ 7. Gọi strategy.createPayment(request, transactionId):              │
│    - VNPAY: dựng URL thanh toán + gatewayRef (HMAC-SHA512)          │
│    - MOMO: dựng URL thanh toán + gatewayRef (HMAC-SHA256)           │
│ 8. Cập nhật payUrl, gatewayRef vào transaction, lưu                 │
│ 9. IdempotencyService.storeResult(key, response) (cache 24h)        │
│ 10. Trả về PayResponse {transactionId, payUrl, gatewayRef, ...}     │
└─────────────────────────────────────────────────────────────────────┘
```

### Payment Strategy Pattern

| Cổng | Strategy | Chữ ký |
|------|----------|--------|
| VNPay | `VnPayPaymentStrategy` | HMAC-SHA512 |
| MoMo | `MoMoPaymentStrategy` | HMAC-SHA256 |

Mỗi strategy thực hiện `createPayment()` (tạo URL) và `parseCallback()` (xác thực chữ ký callback).

---

## 5.3 Luồng xử lý Callback / IPN (từ cổng thanh toán)

```
VNPay:  GET  /api/payment/vnpay/return  (trang chủ VNPay quay lại)
        GET  /api/payment/vnpay/ipn     (server-to-server notification)
MoMo:   GET/POST /api/payment/momo/return
        GET/POST /api/payment/momo/ipn
        │
        ▼
PaymentService.handleCallback(method, params)
        │
        ▼
┌─────────────────────────────────────────────────────────────────────┐
│ 1. Lấy PaymentStrategy theo method                                  │
│ 2. strategy.parseCallback(params):                                  │
│    - Xác thực chữ ký (HMAC)                                         │
│    - Nếu chữ ký không hợp lệ → trả 97                               │
│    - Trả về CallbackData {valid, success, transactionId, ...}       │
│ 3. Tìm PaymentTransaction theo transactionId                        │
│ 4. Nếu transaction đã SUCCESS → trả 00 (đã xử lý trước đó)          │
│ 5. Cập nhật status: SUCCESS hoặc FAILED, lưu DB                     │
│ 6. Nếu thành công → tạo Invoice (nếu chưa có)                       │
│ 7. publishResult(transaction):                                      │
│    - Nếu SUCCESS → Kafka topic "payment.success"                    │
│    - Nếu FAILED → Kafka topic "payment.failed"                      │
│ 8. Trả về CallbackAck "00"                                          │
└─────────────────────────────────────────────────────────────────────┘
```

---

## 5.4 Idempotency cho thanh toán

```
IdempotencyService
│
├─ findResult(key): Đọc Redis key "idempotency:pay:{key}"
│                   → trả về PayResponse đã cache (TTL 24h)
│
├─ acquireLock(key): Redis SET IF ABSENT "idempotency:lock:pay:{key}" = "1", TTL 30s
│                    → trả về true/false (chống race condition)
│
└─ releaseLock(key): Xóa khoá lock trong Redis
```

Hai lớp bảo vệ:
- **Redis cache**: kết quả trả về nhanh, tránh gọi lại cổng thanh toán.
- **DB unique constraint**: ngay cả khi Redis mất cache, transaction đã tồn tại trong DB sẽ được phát hiện và trả kết quả cũ.

---

## 5.5 Luồng tạo đơn bếp (KDS) từ Kafka

```
Kafka topic: order.confirmed (do booking-order-service sản xuất)
        │
        ▼
OrderConfirmedConsumer.onOrderConfirmed(payload)
        │
        ▼
┌─────────────────────────────────────────────────────────────────────┐
│ 1. Parse JSON: orderId, tableId, items [{dishId, dishName, qty, note}] │
│ 2. KitchenService.createFromOrder(orderId, tableId, kitchenId, items) │
│    - Kiểm tra đã có KitchenOrder cho orderId này? → nếu có, trả lại  │
│    - Tạo KitchenOrder mới (status = NEW), lưu DB                    │
│    - Thêm KitchenOrderItem cho mỗi món                              │
│    - KdsSseRegistry.broadcast(kitchenId, event "ORDER_NEW")         │
│      → đẩy SSE đến tất cả màn hình bếp đang kết nối                 │
│    - Publish Kafka: kitchen.order.created                           │
└─────────────────────────────────────────────────────────────────────┘
```

---

## 5.6 Luồng đổi trạng thái đơn bếp (KDS)

```
POST /api/kds/orders/{id}/status?status=PREPARING|READY|SERVED
        │
        ▼
KitchenService.updateStatus(kitchenOrderId, status)
        │
        ▼
┌─────────────────────────────────────────────────────────────────────┐
│ 1. Tìm KitchenOrder, không tìm thấy → 404                          │
│ 2. Cập nhật status                                                  │
│    - Nếu PREPARING và startedAt == null → set startedAt = now       │
│    - Nếu READY → set completedAt = now                              │
│    - Cập nhật status của tất cả KitchenOrderItem                    │
│ 3. Lưu DB                                                           │
│ 4. KdsSseRegistry.broadcast(kitchenId, event "ORDER_STATUS")        │
│    → đẩy SSE realtime đến màn hình bếp                              │
│ 5. Nếu status == READY → publish Kafka: kitchen.food.ready         │
└─────────────────────────────────────────────────────────────────────┘
```

---

## 5.7 SSE KDS (màn hình bếp theo dõi realtime)

```
GET /api/kds/stream?kitchenId=KITCHEN-1
        │
        ▼
KdsController.stream(kitchenId)
        │
        ▼
   KdsSseRegistry.register(kitchenId) → trả về SseEmitter
   Gửi event "connected" ngay khi kết nối
```

Khi có đơn mới hoặc trạng thái đổi, `KdsSseRegistry.broadcast(kitchenId, payload)` đẩy event `"kds"` đến tất cả emitter đang kết nối với kitchenId đó.

---

## 5.8 API chính của Payment-Kitchen Service

| Endpoint | Method | Mô tả |
|----------|--------|-------|
| `/api/payment/pay` | POST | Tạo giao dịch thanh toán (cần Idempotency-Key) |
| `/api/payment/vnpay/return` | GET | Callback VNPay (trang quay lại) |
| `/api/payment/vnpay/ipn` | GET | IPN VNPay (server-to-server) |
| `/api/payment/momo/return` | GET | Callback MoMo |
| `/api/payment/momo/ipn` | GET/POST | IPN MoMo |
| `/api/payment/transactions/{id}` | GET | Xem trạng thái giao dịch |
| `/api/kds/stream?kitchenId=` | GET | SSE đơn bếp realtime |
| `/api/kds/orders?kitchenId=` | GET | Danh sách đơn bếp đang làm (NEW, PREPARING) |
| `/api/kds/orders/{id}/status?status=` | POST | Đổi trạng thái đơn bếp |

---

## 5.9 Kafka topics do Payment-Kitchen consume & produce

| Hành động | Topic | Hướng |
|-----------|-------|-------|
| Nhận đơn xác nhận | `order.confirmed` | Consume → tạo KitchenOrder |
| Thanh toán thành công | `payment.success` | Produce |
| Thanh toán thất bại | `payment.failed` | Produce |
| Đơn bếp mới tạo | `kitchen.order.created` | Produce |
| Món đã sẵn sàng | `kitchen.food.ready` | Produce |

---

Tiếp theo: **Phần 6 – Luồng chi tiết MCP Server + AI Assistant**.
# Phần 6 — Luồng chi tiết: MCP Server + AI Assistant

Hai service này cùng hoạt động trong **hệ thống AI** (MCP = Model Context Protocol): `mcp-server-service` (port 8084, vai trò MCP Server Level 3) và `ai-assistant-service` (port 8085, vai trò MCP Client Level 2).

---

## 6.1 MCP Server (`mcp-server-service`, port 8084)

MCP Server cung cấp các **công cụ (Tools)**, **nguồn dữ liệu (Resources)** và **mẫu prompt (Prompts)** để AI client gọi. Bảo mật bằng OAuth2 (Keycloak), yêu cầu scope `mcp:read` / `mcp:write`.

```
Client AI (Claude Desktop, Cursor, VS Code, hoặc ai-assistant-service)
        │ MCP streamable-http
        ▼
POST /mcp  (mcp-server-service)
        │
        ▼
┌─────────────────────────────────────────────────────────────────────┐
│ SecurityConfig:                                                     │
│   - Nếu MCP_SECURITY_ENABLED=true: yêu cầu JWT Keycloak             │
│     có scope SCOPE_mcp:read hoặc SCOPE_mcp:write                    │
│   - Nếu false (dev/test): cho phép tất cả                           │
└─────────────────────────────────────────────────────────────────────┘
        │
        ▼
   MCP Protocol: initialize → tools/list → resources/list → prompts/list
        │
        ▼
   Client gọi tool qua POST /mcp (một tool mỗi lần)
```

### 6.1.1 MCP Tools (3 công cụ)

| Tool | Mô tả | Gọi service nào |
|------|-------|-----------------|
| `find_dish_rag` | Tìm món theo mô tả tự nhiên, lọc dị ứng | menu-review-service (REST `/api/dishes/rag`) |
| `find_table_by_qr` | Tra cứu bàn theo mã QR | booking-order-service (REST `/api/tables/by-qr/{qrCode}`) |
| `get_order_status` | Xem trạng thái đơn | booking-order-service (REST `/api/orders/{id}`) |

**Luồng gọi một ví dụ** (AI muốn đặt bàn):

```
AI Client
        │
        ▼
   Gọi tool: check_table_availability
   {startTime, endTime, partySize}
        │
        ▼
   RestaurantMcpTools.checkTableAvailability(...)
        │
        ▼
   BookingOrderClient.findAvailable(startTime, endTime, partySize)
        │   REST GET http://localhost:8081/api/tables/available?...
        ▼
   booking-order-service trả về danh sách bàn trống
        │
        ▼
   AIClient nhận kết quả, hiển thị cho người dùng
        │
        ▼
   (Nếu người dùng chọn bàn) AI gọi tool: create_booking
   {customerPhone, customerName, tableId, startTime, endTime, partySize, note}
        │
        ▼
   RestaurantMcpTools.createBooking(...)
        │
        ▼
   BookingOrderClient.createBooking(...)
        │   REST POST http://localhost:8081/api/bookings
        │   Header: Idempotency-Key = UUID.randomUUID()
        ▼
   booking-order-service tạo đặt bàn (State Machine, Redisson Lock, Outbox)
        │
        ▼
   Trả về BookingDto cho AI, AI thông báo cho khách
```

### 6.1.2 MCP Resources (nguồn dữ liệu chỉ đọc)

| URI | Mô tả | Trả về |
|-----|-------|--------|
| `menu://today` | Menu hôm nay | Danh sách món đang phục vụ (JSON) |
| `policy://deposit` | Chính sách đặt cọc | Nội dung Markdown |

### 6.1.3 MCP Prompts (mẫu gợi ý)

| Prompt | Mô tả | Tham số |
|--------|-------|---------|
| `combo_recommendation` | Tư vấn combo cho khách | partySize, budget, preference |

---

## 6.2 AI Assistant (`ai-assistant-service`, port 8085)

AI Assistant là **MCP Client** kết nối tới `mcp-server-service`, cho phép người dùng chat bằng ngôn ngữ tự nhiên và AI tự động gọi các công cụ MCP.

```
Client (Web/App)
        │
        ▼
GET/POST /api/ai/chat/stream?sessionId=&message=  (SSE)
        │
        ▼
AiChatController.streamEvents(...)
        │
        ▼
┌─────────────────────────────────────────────────────────────────────┐
│ 1. Nếu sessionId trống → tạo session mới (UUID)                     │
│ 2. Gửi event "session" với conversationId                           │
│ 3. Gọi AiChatService.stream(sessionId, message)                     │
│    - Chế độ DEMO (không có OpenAI API key):                         │
│      • Trả lời mẫu, split từ, stream từng từ (delay 10ms)           │
│      • Lưu vào Redis ChatMemory                                     │
│    - Chế độ LLM thật (có OpenAI key):                               │
│      • ChatClient với ModelChatMemoryAdvisor (Redis chat memory)    │
│      • Đăng ký MCP ToolCallbackProvider (4 tool từ MCP server)      │
│      • LLM tự quyết định gọi tool hay không (tool-calling)          │
│      • Stream token-by-token qua Flux                               │
│ 4. Gửi event "token" cho mỗi đoạn văn                               │
│ 5. Gửi event "done" khi xong                                        │
└─────────────────────────────────────────────────────────────────────┘
```

### 6.2.1 Kết nối MCP Client (McpClientConfig)

```
McpClientConfig (tự cấu hình vì starter mặc định không hỗ trợ OAuth2 client credentials)
        │
        ▼
┌─────────────────────────────────────────────────────────────────────┐
│ 1. Tạo HttpClientStreamableHttpTransport tới mcp-server-service     │
│    (baseUrl + endpoint /mcp)                                        │
│ 2. Gắn header Authorization: Bearer <token> vào mọi request         │
│    - Token lấy từ KeycloakTokenProvider (OAuth2 client_credentials) │
│    - Client: mcp-client, secret: mcp-client-secret                  │
│    - Scope: mcp:read mcp:write                                      │
│    - Token được cache, tự refresh trước khi hết hạn 30s             │
│ 3. Xây dựng McpSyncClient                                           │
│ 4. Tạo ToolCallbackProvider (SyncMcpToolCallbackProvider)           │
│    → đăng ký 4 MCP tool làm ToolCallback cho Spring AI ChatClient   │
└─────────────────────────────────────────────────────────────────────┘
```

### 6.2.2 Redis Chat Memory

```
RedisChatMemoryRepository
│
├─ Key: "chat:memory:{sessionId}"
├─ Cửa sổ: 50 tin nhắn gần nhất
├─ TTL: 24 giờ
└─ Lịch sử được khôi phục sau khi service restart
```

Mỗi cuộc hội thoại lưu vào Redis dưới key `chat:memory:{sessionId}`, giúp AI nhớ ngữ cảnh các tin nhắn trước đó.

### 6.2.3 SSE Streaming sự kiện

```
Client nhận các sự kiện SSE (text/event-stream):
  event: session  → data: {conversationId}
  event: token    → data: {một đoạn văn của câu trả lời}
  event: done     → data: [DONE]
  event: error    → data: {thông báo lỗi (nếu có)}
```

Ví dụ test:
```bash
curl -N "http://localhost:8085/api/ai/chat/stream?sessionId=test&message=Xin%20chào"
```

---

## 6.3 API chính của AI Assistant Service

| Endpoint | Method | Mô tả |
|----------|--------|-------|
| `/api/ai/chat/stream?sessionId=&message=` | GET | Chat SSE (message ngắn) |
| `/api/ai/chat/stream` | POST | Chat SSE với body `{sessionId, message}` |
| `/api/ai/sessions` | GET/POST | Liệt kê / tạo session |
| `/api/ai/sessions/{id}/history` | GET | Lịch sử hội thoại |
| `/api/ai/sessions/{id}` | DELETE | Xoá memory |
| `/api/ai/status` | GET | Demo mode? tool-calling? |
| `/api/ai/mcp/tools` | GET | Danh sách MCP tool đang kết nối |
| `/api/ai/mcp/tools/{name}` | POST | Gọi trực tiếp 1 MCP tool (test không cần LLM) |

---

## 6.4 Luồng dữ liệu tổng thể AI

```
Người dùng gửi tin nhắn
        │
        ▼
ai-assistant-service (MCP Client)
        │
        ├─▶ LLM (OpenAI) quyết định gọi tool?
        │       │
        │       ├─ Có: gọi MCP tool qua streamable-http
        │       │       │
        │       │       ▼
        │       │   mcp-server-service (MCP Server)
        │       │       │
        │       │       ├─▶ find_dish_rag ──▶ menu-review-service (REST)
        │       │       ├─▶ check_table_availability ──▶ booking-order-service (REST)
        │       │       ├─▶ create_booking ──▶ booking-order-service (REST)
        │       │       └─▶ get_order_status ──▶ booking-order-service (REST)
        │       │
        │       └─ Không: trả lời trực tiếp từ LLM
        │
        └─▶ Stream token về client qua SSE
        │
        ▼
   Lưu lịch sử vào Redis ChatMemory (key: chat:memory:{sessionId})
```

---

## 6.5 Bật LLM thật

```bash
export OPENAI_API_KEY=sk-...
export SPRING_AI_CHAT=openai
export AI_MODE=openai   # hoặc auto
```

Nếu không cấu hình `OPENAI_API_KEY`, service tự chạy **chế độ DEMO**: vẫn stream tin nhắn mẫu và lưu memory, cho phép test pipeline mà không cần gọi LLM thật.

---

Tiếp theo: **Phần 7 – Eureka Server, Shared Module, và bảng tóm tắt luồng end-to-end**.
# Phần 7 — Eureka Server, Shared Module, và bảng tóm tắt luồng end-to-end

---

## 7.1 Eureka Server (`eureka-server`, port 8761)

Eureka là **Service Discovery**. Tất cả service nghiệp vụ khi khởi động sẽ tự đăng ký mình vào Eureka và gửi heartbeat định kỳ.

```
Service (booking-order, menu-review, ...)
        │
        ▼
   Đăng ký mình lên Eureka (instance ID, host, port, health check URL)
        │
        ▼
   Eureka lưu trong registry (in-memory)
        │
        ▼
   API Gateway (Spring Cloud LoadBalancer) tìm service:
   lb://booking-order-service → Eureka trả về danh sách instance
        │
        ▼
   Gateway chọn instance (round-robin) và forward request
```

Eureka không chứa nghiệp vụ, chỉ quản lý danh sách service đang sống để các service khác biết gọi ai.

---

## 7.2 Shared Module (`backend/shared`)

Chia thành 2 sub-module:

### shared-common
Mã dùng chung cho tất cả service:
- `GlobalExceptionHandler` – xử lý lỗi tập trung, trả về `ApiResponse` chuẩn.
- `BusinessException` – ném lỗi nghiệp vụ với `ErrorCode`.
- `ErrorCode` – mã lỗi chuẩn (BAD_REQUEST, CONFLICT, NOT_FOUND, SERVICE_UNAVAILABLE, ...).
- `ApiResponse<T>` – bao bọc phản hồi API (`success`, `data`, `error`).
- `PageResponse<T>` – phân trang.
- `Idempotent`, `RateLimited`, `AuditLog` – annotation đánh dấu phương thức cần idempotency / rate limit / audit.
- `JwtUtils`, `JsonUtils`, `IdempotencyUtils` – tiện ích xử lý JWT, JSON, idempotency.

### shared-proto
Chứa định nghĩa **Protocol Buffers (protobuf)** cho gRPC giữa `booking-order-service` và `menu-review-service`. Dùng để generate code gRPC client/server.

---

## 7.3 Bảng tóm tắt luồng end-to-end (E2E)

Dưới đây là luồng hoàn chỉnh từ khi khách hàng vào ứng dụng đến khi ăn xong và thanh toán:

### Bước 1: Xem danh sách bàn trống
```
Client ──▶ API Gateway (GET /api/tables/available)
           │ JWT + Rate Limit (IP hoặc User)
           ▼
   booking-order-service (TableService.findAvailable)
           │ PostgreSQL: tìm bàn trống theo giờ, số khách
           ▼
   Trả về danh sách bàn
```

### Bước 2: Đặt bàn
```
Client ──▶ API Gateway (POST /api/bookings, Idempotency-Key)
           │
           ▼
   booking-order-service (BookingService.create)
   │
   ├─ Redisson lock (tableLock)
   ├─ Kiểm tra idempotency, sức chứa bàn, trùng giờ
   ├─ Tạo Booking (status = CONFIRMED)
   ├─ TableService.transition(RESERVE): EMPTY → RESERVED
   ├─ Ghi Outbox: booking.created → Kafka
   └─ Broadcast SSE trạng thái
           │
           ▼
   OutboxPublisher (nền) ──▶ Kafka topic "booking.created"
```

### Bước 3: Check-in
```
Client ──▶ API Gateway (POST /api/bookings/{id}/checkin)
           ▼
   booking-order-service (BookingService.checkIn)
   │
   ├─ Redisson lock ("booking:" + id)
   ├─ Kiểm tra status == CONFIRMED
   ├─ Đặt status = CHECKED_IN
   ├─ TableService.transition(CHECK_IN): RESERVED → OCCUPIED
   ├─ Ghi Outbox: booking.checked_in → Kafka
   └─ Broadcast SSE
```

### Bước 4: Tạo đơn và gọi món
```
Client ──▶ API Gateway (POST /api/orders)
           ▼
   booking-order-service (OrderService.create)
   │
   ├─ Redisson lock (tableLock)
   ├─ Chuyển bàn OCCUPIED → ORDERING (START_ORDER)
   ├─ Tạo CustomerOrder (status = DRAFT)
   ├─ Ghi Outbox: order.created → Kafka
   └─ Broadcast SSE
```

Thêm món:
```
Client ──▶ API Gateway (POST /api/orders/{id}/items)
           ▼
   booking-order-service (OrderService.addItem)
   │
   ├─ Redisson lock (orderLock)
   ├─ gRPC → menu-review-service: getDishDetail(dishId) (giá, tên)
   ├─ Thêm OrderItem vào đơn
   └─ Lưu DB
```

### Bước 5: Xác nhận đơn (gửi bếp)
```
Client ──▶ API Gateway (POST /api/orders/{id}/confirm)
           ▼
   booking-order-service (OrderService.confirm)
   │
   ├─ Redisson lock (orderLock)
   ├─ gRPC → menu-review-service: batchCheck (kiểm tra tồn kho tất cả món)
   ├─ OrderStateMachine: DRAFT → CONFIRMED
   ├─ Ghi Outbox: order.confirmed (kèm items) → Kafka
   └─ Broadcast SSE
           │
           ▼
   Kafka "order.confirmed" được consume bởi:
   ├─ menu-review-service (OrderEventConsumer): trừ tồn kho thực + promo
   │       └─ Produce: dish.stock.changed / promo.stock.depleted
   └─ payment-kitchen-service (OrderConfirmedConsumer): tạo KitchenOrder
           └─ Produce: kitchen.order.created
           └─ SSE KDS: hiển thị đơn mới lên màn hình bếp
```

### Bước 6: Bếp chế biến và đánh dấu sẵn sàng
```
Nhân viên bếp ──▶ API Gateway (POST /api/kds/orders/{id}/status?status=PREPARING)
                  ▼
   payment-kitchen-service (KitchenService.updateStatus)
   │
   ├─ Đặt status = PREPARING, startedAt = now
   ├─ SSE KDS: broadcast "ORDER_STATUS"
   └─ Nếu status = READY: Produce Kafka "kitchen.food.ready"
```

### Bước 7: Thanh toán
```
Client ──▶ API Gateway (POST /api/payment/pay, Idempotency-Key)
           ▼
   payment-kitchen-service (PaymentService.pay)
   │
   ├─ Idempotency: cache Redis + DB unique
   ├─ Chọn Strategy (VNPAY/MOMO) → tạo payUrl
   ├─ Lưu PaymentTransaction (PENDING)
   └─ Trả về payUrl để client redirects đến cổng thanh toán
```

Callback từ cổng thanh toán:
```
VNPay/MoMo server ──▶ API Gateway (GET /api/payment/vnpay/ipn)
                      ▼
   payment-kitchen-service (PaymentService.handleCallback)
   │
   ├─ Xác thực chữ ký HMAC
   ├─ Cập nhật transaction: SUCCESS hoặc FAILED
   ├─ Tạo Invoice (nếu thành công)
   ├─ Produce Kafka: payment.success / payment.failed
   └─ Trả về CallbackAck "00"
```

### Bước 8: Đơn hoàn tất (Served / Paid)
```
Nhân viên ──▶ API Gateway (POST /api/orders/{id}/serve)
              ▼
   booking-order-service: OrderStateMachine SERVED → ...
              │
              ▼
   (Khi thanh toán xong) POST /api/orders/{id}/pay
              ▼
   booking-order-service: OrderStateMachine PAY → PAID
                          TableService.transition(PAY): ORDERING → PAID
                          Ghi Outbox: order.paid → Kafka
```

### Bước 9: Hỗ trợ qua AI Assistant (tùy chọn)
```
Khách chat ──▶ API Gateway (POST /api/ai/chat/stream)
               │
               ▼
   ai-assistant-service (MCP Client)
               │
   ├─ Nếu cần tìm món: gọi MCP tool find_dish_rag
   │      └─ mcp-server-service → menu-review-service (REST RAG)
   ├─ Nếu cần đặt bàn: gọi MCP tool create_booking
   │      └─ mcp-server-service → booking-order-service (REST)
   └─ Stream câu trả lời về client qua SSE
      └─ Lưu lịch sử vào Redis ChatMemory
```

---

## 7.4 Bản tóm tắt kỹ thuật theo service

| Service | Kỹ thuật chính | CSDL | Message broker | Real-time |
|---------|---------------|------|----------------|-----------|
| API Gateway | JWT, Token Bucket (Lua), Resilience4j CB/Retry | — | — | — |
| booking-order | State Machine, Redisson Lock, Outbox, gRPC client | PostgreSQL | Kafka (producer) | SSE (booking status) |
| menu-review | gRPC server, Lua (promo stock), pgvector RAG | PostgreSQL | Kafka (consumer+producer) | — |
| payment-kitchen | Payment Strategy, Idempotency, KDS | PostgreSQL | Kafka (consumer+producer) | SSE (KDS) |
| mcp-server | MCP (streamable-http), OAuth2 | — | — | — |
| ai-assistant | MCP client, Redis ChatMemory, Spring AI tool-calling | Redis (memory) | — | SSE (chat) |

---

## 7.5 Cách đọc code theo luồng

Nếu bạn muốn mở IDE và theo dõi code, hãy theo thứ tự này:

1. **Đầu vào:** `*Controller.java` (là REST controller nhận request HTTP).
2. **Xác thực:** `SecurityHeaderGlobalFilter` (gateway) hoặc `SecurityConfig` (mcp-server).
3. **Nghiệp vụ:** `*Service.java` (BookingService, OrderService, PaymentService, KitchenService, AiChatService, ...).
4. **Khóa phân tán:** `DistributedLockService` (booking-order), `IdempotencyService` (payment).
5. **Gọi service khác:** `MenuGrpcClient` (gRPC), `BookingOrderClient` / `MenuReviewClient` (REST), `KafkaTemplate` (Kafka).
6. **Sự kiện bất đồng bộ:** `OutboxWriter` + `OutboxPublisher` (booking-order), `OrderEventConsumer` (menu-review), `OrderConfirmedConsumer` (payment-kitchen).
7. **Real-time:** `BookingStatusStream` (SSE booking), `KdsSseRegistry` (SSE bếp), `AiChatService.stream` (SSE chat).

---

🎉 **Bạn đã nắm được luồng của tất cả microservice.** Bắt đầu bằng `api-gateway` (điểm vào), rồi `booking-order-service` (cốt lõi), sau đó đến các service liên kết qua Kafka và gRPC.
