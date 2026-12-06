# Booking-Order Microservices - Implementation Plan

## 🎯 Mục tiêu
Xây dựng hệ thống **Đặt bàn + Đặt món online** với 5 services core, áp dụng đầy đủ các kĩ thuật nâng cao:
- Redis Token Bucket Rate Limiting
- Redisson Distributed Lock
- State Machine (bàn + đơn)
- Transactional Outbox
- gRPC (Menu ↔ Booking-Order)
- Lua Script Redis (atomic promo stock)
- pgvector + RAG (AI search món)
- MCP Server (Level 3) + MCP Client AI Assistant (Level 2)

---

## 🏗️ Kiến trúc 5 Services

| Service | Port | Tech Stack Chính | Trách nhiệm |
|---------|------|------------------|-------------|
| **api-gateway** | 8087 | Spring Cloud Gateway, Resilience4j, Redis Rate Limiter, JWT Relay | Entry point, Auth, Rate Limit, Routing |
| **booking-order-service** | 8081 | Spring Boot 3.4, Redisson, Spring Statemachine, Kafka, Outbox Pattern, gRPC Client | Core business: Booking, Order, Voucher, Table/Order State Machine |
| **menu-review-service** | 8082 | Spring Boot 3.4, gRPC Server, Redis + Lua, pgvector, Kafka, Spring AI (embedding) | Menu, Stock, Promo, Review, RAG Search |
| **payment-kitchen-service** | 8083 | Spring Boot 3.4, Strategy Pattern, Idempotency, SSE/WebSocket, Kafka | Payment (VNPay/MoMo), KDS Realtime |
| **mcp-server-service** | 8084 | spring-ai-starter-mcp-server-webmvc, OAuth2 Resource Server | MCP Tools/Resources/Prompts for AI |
| **ai-assistant-service** | 8085 | spring-ai-starter-mcp-client, ChatClient, Redis ChatMemory, SSE Flux | AI Chat Assistant cho App/Web |

> **Infra chung**: PostgreSQL (1 DB/service), Redis, Kafka, Keycloak, Eureka HA (3 nodes)

---

## 📦 Phase 0: Khởi tạo Repo & Infra (Commit: `chore: init repo + infra`)

### 0.1 Cấu trúc Mono-repo (Multi-module Maven)
```
booking-order-microservices/
├── pom.xml (parent)
├── docker-compose.yml
├── docker-compose.override.yml.example
├── .gitignore
├── README.md
├── api-gateway/
├── booking-order-service/
├── menu-review-service/
├── payment-kitchen-service/
├── mcp-server-service/
├── ai-assistant-service/
└── shared/
    ├── shared-proto/          # Protobuf definitions
    └── shared-common/         # Common DTOs, exceptions, utils
```

### 0.2 Parent POM (versions đã chốt theo cache local)
- **Spring Boot 3.5.16**, **Spring Cloud 2025.0.3**, **Spring AI 1.1.8**, **Redisson 4.6.1**, Java 21 LTS
- Lý do: Spring AI 1.1.8 (đang cache) hỗ trợ Spring Boot 3.5.x, có đủ MCP starters; Spring Boot 4.x chưa có Spring AI tương thích
- Plugin: `maven-compiler-plugin` (release 21), `protobuf-maven-plugin`, `os-maven-plugin`

### 0.2 Parent POM
- Spring Boot 3.4.x, Spring Cloud 2024.x, Java 21
- Dependency Management: Redisson, gRPC, pgvector, Spring AI, MapStruct, Lombok
- Plugin: `maven-compiler-plugin`, `protobuf-maven-plugin`, `spotless-maven-plugin`

### 0.3 Docker Compose (Chỉ 5 services + Infra)
```yaml
services:
  # Infra
  postgres:     # 1 instance, multiple databases
  redis:
  kafka:        # KRaft mode (no Zookeeper)
  keycloak:
  eureka:       # Single node cho dev, HA cho prod

  # Business Services
  api-gateway:
  booking-order-service:
  menu-review-service:
  payment-kitchen-service:
  mcp-server-service:
  ai-assistant-service:
```

### 0.4 Keycloak Realm Setup (Import JSON)
- Realm: `restaurant-realm`
- Clients: `api-gateway`, `mcp-server-service`, `ai-assistant-service`, **`mcp-client` (confidential, service accounts enabled)**
- Roles: `ADMIN`, `WAITER`, `CUSTOMER`, **`mcp:read`, `mcp:write`**
- Users: `admin/admin`, `waiter/waiter`, `customer/customer`
- **Client `mcp-client`: Service Accounts ON, Client Authentication ON, Standard Flow OFF, Direct Access Grants OFF**

### 0.4 Keycloak Realm Setup (Import JSON)
- Realm: `restaurant-realm`
- Clients: `api-gateway`, `mcp-server-service`, `ai-assistant-service`
- Roles: `ADMIN`, `WAITER`, `CUSTOMER`
- Users: `admin/admin`, `waiter/waiter`, `customer/customer`

### 0.5 Git Init + First Commit
```bash
git init
git add .
git commit -m "chore: init repo + infra + docker-compose"
```

---

## 📦 Phase 0.5: Shared Module (Protobuf + Common) (Commit: `chore: shared protobuf + common`)

### 0.5.1 Protobuf Definitions
**shared/shared-proto/src/main/proto/**

**menu.proto** (Menu gRPC - used by booking-order-service)
```protobuf
syntax = "proto3";
package com.booking.menu;

option java_package = "com.booking.menu.grpc";
option java_multiple_files = true;

service MenuService {
  rpc CheckPriceAndStock(CheckRequest) returns (CheckResponse);
  rpc BatchCheckPriceAndStock(BatchCheckRequest) returns (BatchCheckResponse);
  rpc GetDishDetail(GetDishRequest) returns (DishDetail);
  rpc RagSearch(RagSearchRequest) returns (RagSearchResponse);
}

message CheckRequest {
  string dish_id = 1;
  int32 quantity = 2;
}

message CheckResponse {
  bool available = 1;
  int64 price = 2;
  int32 available_qty = 3;
  int32 promo_qty = 4;
  string error_message = 5;
}

message BatchCheckRequest {
  repeated CheckRequest items = 1;
}

message BatchCheckResponse {
  repeated CheckResponse results = 1;
}

message GetDishRequest { string dish_id = 1; }

message DishDetail { 
  string id = 1; 
  string name = 2; 
  int64 price = 3; 
  string description = 4; 
  repeated string allergens = 5; 
  int32 promo_stock = 6; 
}

message RagSearchRequest {
  string query = 1;
  repeated string allergies = 2;
  int32 limit = 3;
}

message RagSearchResponse {
  repeated DishDetail dishes = 1;
}
```

**common.proto** (Shared types)
```protobuf
syntax = "proto3";
package com.booking.common;

option java_package = "com.booking.common.grpc";
option java_multiple_files = true;

message Money {
  int64 amount = 1;  // minor units (VND)
  string currency = 2;  // "VND"
}

message PageRequest {
  int32 page = 1;
  int32 size = 2;
  repeated string sort = 3;
}

message PageResponse {
  int32 page = 1;
  int32 size = 2;
  int64 total_elements = 3;
  int32 total_pages = 4;
}
```

### 0.5.2 Common Library
**shared/shared-common/src/main/java/com/booking/common/**

```
dto/
  ApiResponse.java          # {success, data, error, timestamp}
  PageResponse.java         # Wrapper cho Page<T>
  ErrorCode.java            # Enum: VALIDATION_ERROR, NOT_FOUND, CONFLICT, IDEMPOTENCY_CONFLICT...
exception/
  BusinessException.java    # RuntimeException + ErrorCode
  GlobalExceptionHandler.java # @ControllerAdvice
util/
  JsonUtils.java            # ObjectMapper config
  JwtUtils.java             # Extract claims from token
  IdempotencyUtils.java     # Generate/validate idempotency keys
annotation/
  Idempotent.java           # @Idempotent(key = "#header['Idempotency-Key']")
  RateLimited.java          # @RateLimited(key = "#userId", limit = 10, window = "1s")
  AuditLog.java             # @AuditLog(action = "CREATE_BOOKING")
```

### 0.5.3 Build & Install
```bash
cd shared/shared-proto && ./mvnw clean install -DskipTests
cd shared/shared-common && ./mvnw clean install -DskipTests
# → Install vào local maven repo: com.booking:shared-proto:1.0.0-SNAPSHOT, com.booking:shared-common:1.0.0-SNAPSHOT
```

### 0.5.4 Dependency trong các service
```xml
<!-- booking-order-service, menu-review-service, mcp-server-service -->
<dependency>
  <groupId>com.booking</groupId>
  <artifactId>shared-proto</artifactId>
  <version>1.0.0-SNAPSHOT</version>
</dependency>
<dependency>
  <groupId>com.booking</groupId>
  <artifactId>shared-common</artifactId>
  <version>1.0.0-SNAPSHOT</version>
</dependency>
```

---

## 📦 Phase 1: API Gateway + Auth + Rate Limiting (Commit: `feat(gateway): auth + rate limit`)

### 1.1 Spring Cloud Gateway Setup
- `spring-cloud-starter-gateway-server-webflux`
- Eureka Client registration
- Dynamic routes từ Eureka (DynamicRouteConfig)

### 1.2 JWT Authentication (Resource Server)
- `spring-boot-starter-oauth2-resource-server`
- JWK Set URI từ Keycloak
- Custom `SecurityHeaderFilter`: extract `sub` → `X-User-Id`, roles → `X-User-Roles`

### 1.3 Redis Token Bucket Rate Limiter
- Dependency: `spring-boot-starter-data-redis`, `resilience4j-ratelimiter`
- Custom `RateLimiterGatewayFilterFactory` implements `TokenBucket` algorithm
- Config per route: `/api/bookings/**` (10 req/s), `/api/orders/**` (20 req/s)
- Key: `X-User-Id` (authenticated) hoặc IP (anonymous)

### 1.4 Circuit Breaker + Retry
- Resilience4j CircuitBreaker + TimeLimiter
- Fallback: Return 503 với message thân thiện

### 1.5 Test & Commit
```bash
# Test manual: curl -H "Authorization: Bearer <token>" http://localhost:8087/api/bookings
git add api-gateway/
git commit -m "feat(gateway): auth + rate limit + circuit breaker"
```

---

## 📦 Phase 2: Booking-Order Service - Core Domain (Commit: `feat(booking-order): core domain + state machine`)

### 2.1 Project Setup
- Module `booking-order-service`
- Dependencies: Web, JPA, Kafka, Redisson, Spring Statemachine, PostgreSQL, MapStruct, Lombok
- Protobuf dependency (shared proto)

### 2.2 Database Schema (Flyway/Liquibase)
```sql
-- Tables
CREATE TABLE tables (id, restaurant_id, floor_id, number, capacity, status, version);
CREATE TABLE bookings (id, table_id, customer_phone, customer_name, start_time, end_time, status, version, idempotency_key);
CREATE TABLE orders (id, booking_id, table_id, status, total_amount, version);
CREATE TABLE order_items (id, order_id, dish_id, dish_name, quantity, unit_price, note, status);
-- Outbox
CREATE TABLE outbox_events (id, aggregate_type, aggregate_id, event_type, payload, created_at, published_at);
-- Indexes cho performance
CREATE INDEX idx_bookings_table_time ON bookings(table_id, start_time, end_time);
CREATE INDEX idx_orders_booking ON orders(booking_id);
CREATE INDEX idx_outbox_unpublished ON outbox_events(published_at) WHERE published_at IS NULL;
```

### 2.3 State Machine: Table Status
```
EMPTY → RESERVED → OCCUPIED → ORDERING → PAID → EMPTY
  ↑                    ↓
  └──── CANCELLED ────┘
```
- Spring Statemachine hoặc Custom Enum + Validation Service
- Events: `RESERVE`, `CHECK_IN`, `START_ORDER`, `PAY`, `CANCEL`, `COMPLETE`

### 2.4 State Machine: Order Status
```
DRAFT → CONFIRMED → PREPARING → READY → SERVED → PAID
  ↑                          ↓
  └──────── CANCELLED ───────┘
```

### 2.5 Redisson Distributed Lock
```java
@Component
public class TableLockService {
    private final RedissonClient redisson;
    
    public boolean tryLockTable(Long tableId, Duration wait, Duration lease) {
        RLock lock = redisson.getLock("lock:table:" + tableId);
        return lock.tryLock(wait.toMillis(), lease.toMillis(), TimeUnit.MILLISECONDS);
    }
    
    public void unlockTable(Long tableId) {
        RLock lock = redisson.getLock("lock:table:" + tableId);
        if (lock.isHeldByCurrentThread()) lock.unlock();
    }
}
```
- TTL auto-release tránh deadlock
- Lock scope: `RESERVE`, `CHECK_IN`, `CREATE_ORDER`

### 2.6 Transactional Outbox Pattern
```java
@Entity
@Table(name = "outbox_events")
public class OutboxEvent {
    @Id UUID id;
    String aggregateType; // "BOOKING", "ORDER"
    String aggregateId;
    String eventType;     // "BookingCreated", "OrderConfirmed"
    String payload;       // JSON
    Instant createdAt;
    Instant publishedAt;  // null = chưa publish
}

@Repository
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {
    List<OutboxEvent> findTop100ByPublishedAtIsNullOrderByCreatedAtAsc();
}

@Component
@RequiredArgsConstructor
public class OutboxPublisher {
    private final OutboxEventRepository repo;
    private final KafkaTemplate<String, String> kafka;
    
    @Transactional
    @Scheduled(fixedDelay = 1000)
    public void publish() {
        repo.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc()
            .forEach(e -> {
                kafka.send(e.getEventType().toLowerCase(), e.getAggregateId(), e.getPayload());
                e.setPublishedAt(Instant.now());
                repo.save(e);
            });
    }
}
```
- Lưu event trong cùng transaction với business data
- Background publisher.poll Kafka

### 2.7 Core APIs
| Endpoint | Method | Mô tả |
|----------|--------|-------|
| `/api/tables/available` | GET | Tìm bàn trống theo thời gian, sức chứa |
| `/api/bookings` | POST | Đặt bàn (idempotency-key header) |
| `/api/bookings/{id}/checkin` | POST | Check-in bàn |
| `/api/bookings/{id}/cancel` | POST | Hủy đặt bàn |
| `/api/orders` | POST | Tạo đơn gọi món (gọi gRPC Menu check stock) |
| `/api/orders/{id}/items` | POST | Thêm món vào đơn |
| `/api/orders/{id}/confirm` | POST | Xác nhận đơn → publish Kafka |
| `/api/orders/{id}/pay` | POST | Thanh toán (gọi Payment service) |
| `/api/bookings/{id}/status` | GET | SSE stream trạng thái bàn/đơn realtime |

### 2.8 Kafka Events (Produce)
- `booking.created` / `booking.checked_in` / `booking.cancelled`
- `order.created` / `order.confirmed` / `order.paid` / `order.cancelled`
- `table.status.changed`

### 2.9 Test & Commit
```bash
git add booking-order-service/
git commit -m "feat(booking-order): core domain + state machine + redisson lock + outbox"
```

---

## 📦 Phase 3: Menu-Review Service + gRPC + Lua + pgvector (Commit: `feat(menu-review): grpc + lua + pgvector`)

### 3.1 Project Setup
- Module `menu-review-service`
- Dependencies: Web, JPA, Kafka, Redis, gRPC Server (Spring Boot gRPC), pgvector, Spring AI (Embedding), PostgreSQL

### 3.2 Database Schema
```sql
CREATE TABLE categories (id, name, description, display_order);
CREATE TABLE dishes (id, category_id, name, description, price, image_url, is_active, allergens[], embedding vector(1536), promo_stock INT);
CREATE TABLE dish_reviews (id, dish_id, customer_phone, rating, comment, sentiment, created_at);
CREATE TABLE combos (id, name, description, discount_percent, is_active);
CREATE TABLE combo_details (combo_id, dish_id, quantity);
-- pgvector extension
CREATE EXTENSION IF NOT EXISTS vector;
CREATE INDEX ON dishes USING ivfflat (embedding vector_cosine_ops) WITH (lists = 100);
```

### 3.3 gRPC Server (Protobuf First)
**shared/proto/menu.proto**
```protobuf
syntax = "proto3";
package com.booking.menu;

service MenuService {
  rpc CheckPriceAndStock(CheckRequest) returns (CheckResponse);
  rpc BatchCheckPriceAndStock(BatchCheckRequest) returns (BatchCheckResponse);
  rpc GetDishDetail(GetDishRequest) returns (DishDetail);
}

message CheckRequest {
  string dish_id = 1;
  int32 quantity = 2;
}

message CheckResponse {
  bool available = 1;
  int64 price = 2;
  int32 available_qty = 3;
  int32 promo_qty = 4;
  string error_message = 5;
}

message BatchCheckRequest {
  repeated CheckRequest items = 1;
}

message BatchCheckResponse {
  repeated CheckResponse results = 1;
}

message GetDishRequest { string dish_id = 1; }
message DishDetail { string id = 1; string name = 2; int64 price = 3; string description = 4; repeated string allergens = 5; int32 promo_stock = 6; }
```

- Spring Boot gRPC: `yidongnan:grpc-spring-boot-starter`
- Implementation: `MenuGrpcService` extends `MenuServiceGrpc.MenuServiceImplBase`

### 3.4 Lua Script: Atomic Promo Stock Decrement
**Redis Key**: `promo:stock:{dishId}`
```lua
-- DECR_PROMO_STOCK.lua
local key = KEYS[1]
local requested = tonumber(ARGV[1])
local current = tonumber(redis.call('GET', key) or '0')
if current >= requested then
  return redis.call('DECRBY', key, requested)
else
  return -1  -- không đủ stock
end
```
- Java: `DefaultRedisScript<Long>` execute atomically
- Khi tạo đơn có món promo → gọi Lua script trước khi confirm

### 3.5 pgvector + RAG Search (OpenAI Embedding)
- Dependency: `org.postgresql:postgresql` (hỗ trợ vector), `spring-ai-openai` (embedding: **text-embedding-3-small, 1536 dimensions**)
- Config:
```yaml
spring:
  ai:
    openai:
      api-key: ${OPENAI_API_KEY}
      embedding:
        model: text-embedding-3-small
        dimensions: 1536
```
- Sync embedding: `@EventListener` on `DishSavedEvent` → `embeddingClient.embed(description)` → update `dishes.embedding`
- RAG Query:
```sql
SELECT id, name, price, description, allergens, 
       1 - (embedding <=> $1) AS similarity
FROM dishes 
WHERE is_active = true 
  AND allergens && $2 = false  -- không chứa allergen
  AND 1 - (embedding <=> $1) > 0.7
ORDER BY embedding <=> $1
LIMIT 10;
```
- pgvector index: `CREATE INDEX ON dishes USING ivfflat (embedding vector_cosine_ops) WITH (lists = 100);`

### 3.6 Background AI Job: Phân tích Review (Spring Batch/Scheduled)
- `@Scheduled(cron = "0 0 2 * * *")` (2h sáng)
- Lấy review chưa có sentiment → gọi OpenAI/LOCAL LLM → update `sentiment` (POSITIVE/NEGATIVE/NEUTRAL) + `summary`

### 3.7 Kafka Events (Consume/Produce)
- Consume: `booking.created` (chuẩn bị stock), `order.confirmed` (trừ stock thực)
- Produce: `dish.stock.changed`, `promo.stock.depleted`

### 3.8 REST APIs (Admin/Internal)
- CRUD Category, Dish, Combo, Review
- `POST /api/dishes/sync-embedding` (manual trigger)

### 3.9 Test & Commit
```bash
git add menu-review-service/ shared/
git commit -m "feat(menu-review): grpc server + lua atomic promo + pgvector rag + ai review job"
```

---

## 📦 Phase 4: Payment-Kitchen Service (Commit: `feat(payment-kitchen): payment strategy + kds sse`)

### 4.1 Project Setup
- Module `payment-kitchen-service`
- Dependencies: Web, JPA, Kafka, WebFlux (SSE), WebSocket, VNPay/MoMo SDK

### 4.2 Payment: Strategy Pattern + Idempotency
```java
public interface PaymentStrategy {
    PaymentResponse createPayment(PaymentRequest request);
    PaymentResponse handleCallback(CallbackRequest request);
    void refund(RefundRequest request);
}

@Service @RequiredArgsConstructor
public class PaymentService {
    private final Map<String, PaymentStrategy> strategies; // key: "VNPAY", "MOMO"
    private final IdempotencyService idempotency;
    
    public PaymentResponse pay(PaymentRequest req) {
        return idempotency.execute(req.getIdempotencyKey(), () -> 
            strategies.get(req.getMethod()).createPayment(req)
        );
    }
}
```
- **Idempotency**: Redis `SETNX idempotency:{key} {requestHash} EX 86400` → nếu exist → return cached response

### 4.3 VNPay & MoMo Implementation
- Sandbox config từ `application.yml`
- Callback endpoints: `/api/payment/vnpay/return`, `/api/payment/vnpay/ipn`, `/api/payment/momo/return`, `/api/payment/momo/ipn`
- Verify signature, update DB, publish Kafka `payment.success` / `payment.failed`

### 4.4 Kitchen Display System (KDS) - SSE/WebSocket
```java
@RestController @RequiredArgsConstructor
public class KdsController {
    private final SseEmitterRegistry registry;
    
    @GetMapping(value = "/api/kds/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestParam String kitchenId) {
        return registry.register(kitchenId);
    }
}

@Component
public class KitchenEventConsumer {
    private final SseEmitterRegistry registry;
    
    @KafkaListener(topics = "order.confirmed")
    public void onOrderConfirmed(OrderConfirmedEvent event) {
        registry.broadcast(event.getKitchenId(), event);
    }
    
    @KafkaListener(topics = "kitchen.food.complete")
    public void onFoodComplete(FoodCompleteEvent event) {
        registry.broadcast(event.getKitchenId(), event);
    }
}
```
- FE connect SSE → nhận realtime: `ORDER_NEW`, `FOOD_READY`, `FOOD_SOLD_OUT`
- Fallback WebSocket nếu cần bidirectional

### 4.5 Database Schema
```sql
CREATE TABLE transactions (id, booking_id, order_id, amount, method, status, idempotency_key, gateway_ref, created_at);
CREATE TABLE invoices (id, transaction_id, customer_phone, items_json, total, tax, discount, status);
CREATE TABLE kitchen_orders (id, order_id, kitchen_id, status, started_at, completed_at);
CREATE TABLE kitchen_order_items (id, kitchen_order_id, dish_id, dish_name, quantity, status, note);
```

### 4.6 Kafka Events
- Consume: `order.confirmed` → tạo `KitchenOrder`
- Produce: `payment.success`, `payment.failed`, `kitchen.order.created`, `kitchen.food.ready`

### 4.7 Test & Commit
```bash
git add payment-kitchen-service/
git commit -m "feat(payment-kitchen): payment strategy + idempotency + kds sse"
```

---

## 📦 Phase 5: MCP Server Service (Level 3) (Commit: `feat(mcp-server): tools + resources + prompts`)

### 5.1 Project Setup
- Module `mcp-server-service`
- Dependencies: `spring-ai-starter-mcp-server-webmvc`, `spring-boot-starter-oauth2-resource-server`, Web, Kafka Client (để call booking-order), gRPC Client (để call menu-review)

### 5.2 OAuth2 Resource Server (Keycloak) - Client Credentials Flow
- `spring.security.oauth2.resourceserver.jwt.issuer-uri`
- Scope required: `mcp:read`, `mcp:write`
- **Keycloak Client `mcp-client`**: Confidential, Service Accounts Enabled, Client Authentication ON
- Token endpoint: `http://keycloak:8080/realms/restaurant-realm/protocol/openid-connect/token`
- Audience validation: `mcp-server-service`

### 5.3 MCP Tools (@McpTool)
```java
@Service @RequiredArgsConstructor
public class RestaurantMcpTools {
    private final BookingOrderClient bookingClient; // Feign/gRPC
    private final MenuReviewClient menuClient;      // gRPC
    
    @McpTool(name = "find_dish_rag", description = "Tìm món ăn theo mô tả tự nhiên, lọc dị ứng")
    public List<DishDto> findDishRag(
        @McpToolParam(description = "Mô tả món: ví dụ 'món chay không cay dưới 100k'") String query,
        @McpToolParam(description = "Danh sách dị ứng cần tránh") List<String> allergies
    ) { return menuClient.ragSearch(query, allergies); }
    
    @McpTool(name = "check_table_availability", description = "Kiểm tra bàn trống theo thời gian, số người")
    public List<TableDto> checkAvailability(
        @McpToolParam(description = "Thời gian bắt đầu (ISO)") String startTime,
        @McpToolParam(description = "Thời gian kết thúc (ISO)") String endTime,
        @McpToolParam(description = "Số khách") Integer partySize
    ) { return bookingClient.findAvailable(startTime, endTime, partySize); }
    
    @McpTool(name = "create_booking", description = "Đặt bàn cho khách")
    public BookingDto createBooking(
        @McpToolParam(description = "Số điện thoại khách") String phone,
        @McpToolParam(description = "Tên khách") String name,
        @McpToolParam(description = "ID bàn") Long tableId,
        @McpToolParam(description = "Thời gian bắt đầu") String startTime,
        @McpToolParam(description = "Thời gian kết thúc") String endTime,
        @McpToolParam(description = "Ghi chú") String note
    ) { return bookingClient.createBooking(phone, name, tableId, startTime, endTime, note); }
    
    @McpTool(name = "get_order_status", description = "Xem trạng thái đơn hàng")
    public OrderStatusDto getOrderStatus(
        @McpToolParam(description = "ID đơn hàng") String orderId
    ) { return bookingClient.getOrderStatus(orderId); }
}
```

### 5.4 MCP Resources (@McpResource)
```java
@McpResource(uri = "menu://today", name = "Menu hôm nay", mimeType = "application/json")
public List<DishDto> todayMenu() { return menuClient.getTodayMenu(); }

@McpResource(uri = "policy://deposit", name = "Chính sách đặt cọc", mimeType = "text/markdown")
public String depositPolicy() { return policyService.getDepositPolicy(); }
```

### 5.5 MCP Prompts (@McpPrompt)
```java
@McpPrompt(name = "combo_recommendation", description = "Mẫu tư vấn combo cho khách")
public PromptMessage comboRecommendation(
    @McpToolParam(description = "Số khách") Integer partySize,
    @McpToolParam(description = "Ngân sách ước tính") Long budget,
    @McpToolParam(description = "Thích ăn gì") String preference
) {
    String template = """
        Bạn là chuyên gia tư vấn ẩm thực. Khách có {partySize} người, ngân sách {budget} VND, thích {preference}.
        Hãy gợi ý 3 combo phù hợp từ menu hôm nay, kèm lý do và giá ước tính.
        """;
    return new PromptMessage(PromptMessage.Role.USER, template);
}
```

### 5.6 Streamable HTTP Transport
- Endpoint: `/mcp` (POST cho tool calls, GET cho resources)
- Spring AI MCP tự handle JSON-RPC 2.0 over HTTP

### 5.7 Test với Claude Desktop / Cursor
- Config: `mcpServers.booking.url = "http://localhost:8084/mcp"`
- Test tool calls từ AI client

### 5.8 Test & Commit
```bash
git add mcp-server-service/
git commit -m "feat(mcp-server): mcp tools/resources/prompts + oauth2"
```

---

## 📦 Phase 6: AI Assistant Service (Level 2) (Commit: `feat(ai-assistant): chat + memory + sse streaming`)

### 6.1 Project Setup
- Module `ai-assistant-service`
- Dependencies: `spring-ai-starter-mcp-client`, `spring-ai-openai` (hoặc local LLM), `spring-boot-starter-webflux`, `spring-boot-starter-data-redis`, WebFlux SSE

### 6.2 MCP Client Configuration (Client Credentials)
```yaml
spring:
  ai:
    mcp:
      client:
        servers:
          booking-mcp:
            url: http://mcp-server-service:8084/mcp
            transport: streamable-http
            auth:
              type: client_credentials
              client-id: mcp-client
              client-secret: ${MCP_CLIENT_SECRET}
              token-uri: http://keycloak:8080/realms/restaurant-realm/protocol/openid-connect/token
              scopes: mcp:read,mcp:write
```

### 6.3 Redis ChatMemory
```java
@Configuration
public class ChatMemoryConfig {
    @Bean
    public ChatMemory chatMemory(RedisConnectionFactory redis) {
        return RedisChatMemory.builder(redis)
            .ttl(Duration.ofHours(24))
            .maxMessages(50)
            .build();
    }
}
```
- Key: `chat:memory:{sessionId}`
- Tự động cleanup expired

### 6.4 ChatClient + Tool Calling + SSE Streaming
```java
@RestController @RequiredArgsConstructor
public class AiChatController {
    private final ChatClient chatClient;
    private final ChatMemory chatMemory;
    
    @GetMapping(value = "/api/ai/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> streamChat(
        @RequestParam String sessionId,
        @RequestParam String message
    ) {
        return chatClient.prompt()
            .user(message)
            .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, sessionId))
            .toolCallbacks(mcpToolCallbacks) // auto-register từ MCP client
            .stream()
            .content()
            .doOnNext(token -> chatMemory.add(sessionId, new AssistantMessage(token)));
    }
}
```
- `Flux<String>` token-by-token streaming
- Tích hợp `MessageChatMemoryAdvisor` tự động

### 6.5 Session Management
- `POST /api/ai/sessions` → tạo sessionId mới
- `GET /api/ai/sessions/{id}/history` → lấy lịch sử hội thoại
- `DELETE /api/ai/sessions/{id}` → xóa memory

### 6.6 FE Integration Guide
```javascript
// React/Vue example
const eventSource = new EventSource(`/api/ai/chat/stream?sessionId=${sid}&message=${encodeURIComponent(msg)}`);
eventSource.onmessage = (e) => { appendToken(e.data); };
eventSource.onerror = () => { eventSource.close(); };
```

### 6.7 Test & Commit
```bash
git add ai-assistant-service/
git commit -m "feat(ai-assistant): mcp client + redis chatmemory + sse streaming"
```

---

## 📦 Phase 7: Integration Testing & Polish (Commit: `test: integration + polish`)

### 7.1 End-to-End Flow Test
```
1. Customer → AI Assistant: "Tôi muốn đặt bàn 4 người lúc 7pm tối nay, gợi ý combo hải sản"
2. AI → MCP Tool: find_dish_rag("combo hải sản", []) → trả menu
3. AI → MCP Tool: check_table_availability("19:00", "21:00", 4) → trả bàn trống
4. AI → MCP Tool: create_booking(phone, name, tableId, ...) → confirm booking
5. Customer → App: Gọi món qua UI
6. App → Booking-Order: POST /orders + items (gRPC check stock + Lua promo)
7. Kitchen → KDS SSE: Nhận order realtime
8. Customer → Thanh toán VNPay/MoMo
9. Payment → Callback → Kafka payment.success
10. Booking-Order → Outbox → Kafka order.paid
```

### 7.2 Performance Test
- Rate Limiting: 1000 req/s vào Gateway → verify token bucket
- gRPC: 500 req/s check stock → < 5ms p99
- Redis Lua: 2000 concurrent promo decrement → zero race condition
- SSE: 500 concurrent KDS connections → memory stable

### 7.3 Observability
- Micrometer + Prometheus + Grafana dashboards
- Distributed tracing: Micrometer Tracing + Zipkin
- Log aggregation: Loki

### 7.4 Outbox Reliability Test (Phase 7)
- Simulate crash after DB commit, before Kafka publish
- Verify `@Scheduled` publisher picks up unpublished events on restart
- Measure max delay: < 2s (poll interval 1s + processing)

### 7.4 Documentation
- Update README với architecture diagram, API specs, MCP usage
- Postman collection cho tất cả APIs
- MCP config examples cho Claude Desktop, Cursor, VS Code

### 7.5 Final Commit
```bash
git add .
git commit -m "test: integration + polish + docs"
git tag v1.0.0
```

---

## 📋 Checklist Tổng Hợp

| Phase | Service | Commit Message | Key Deliverables |
|-------|---------|----------------|------------------|
| 0 | Infra | `chore: init repo + infra` | Mono-repo, docker-compose, Keycloak realm |
| **0.5** | **Shared** | `chore: shared protobuf + common` | **Protobuf (menu, common), Common DTOs/Exceptions/Utils** |
| 1 | api-gateway | `feat(gateway): auth + rate limit` | JWT Relay, **Redis Token Bucket**, Circuit Breaker |
| 2 | booking-order | `feat(booking-order): core domain` | **State Machine**, **Redisson Lock**, **Transactional Outbox (@Scheduled)**, APIs (no voucher) |
| 3 | menu-review | `feat(menu-review): grpc + lua + pgvector` | **gRPC Server**, **Lua Atomic Promo**, **pgvector RAG (OpenAI 1536d)**, AI Review Job |
| 4 | payment-kitchen | `feat(payment-kitchen): strategy + kds` | **Payment Strategy + Idempotency**, **KDS SSE/WebSocket** |
| 5 | mcp-server | `feat(mcp-server): tools + resources` | 4 `@McpTool`, 2 `@McpResource`, 1 `@McpPrompt`, **OAuth2 Client Credentials** |
| 6 | ai-assistant | `feat(ai-assistant): chat + memory + sse` | **MCP Client (Client Credentials)**, **Redis ChatMemory**, **SSE Streaming Flux** |
| 7 | All | `test: integration + polish` | E2E tests, perf, observability, docs, **Outbox reliability test** |

---

## 🚀 Quick Start (Sau khi clone)

```bash
# 1. Start infra
docker compose up -d postgres redis kafka keycloak eureka

# 2. Import Keycloak realm
# Keycloak Admin Console → Import realm/restaurant-realm.json
# Tạo client `mcp-client`: Confidential, Service Accounts ON, Client Auth ON

# 3. Build shared modules first
cd shared/shared-proto && ./mvnw clean install -DskipTests
cd ../shared-common && ./mvnw clean install -DskipTests

# 4. Build all services
cd ../../ && ./mvnw clean install -DskipTests

# 5. Run services (mỗi service 1 terminal, hoặc IDE)
cd api-gateway && ./mvnw spring-boot:run
cd booking-order-service && ./mvnw spring-boot:run
cd menu-review-service && ./mvnw spring-boot:run
cd payment-kitchen-service && ./mvnw spring-boot:run
cd mcp-server-service && ./mvnw spring-boot:run
cd ai-assistant-service && ./mvnw spring-boot:run

# 6. Test
# Gateway: http://localhost:8087
# Eureka: http://localhost:8761
# MCP Server: http://localhost:8084/mcp
# AI Chat: curl "http://localhost:8085/api/ai/chat/stream?sessionId=test&message=Xin chào"
```

---

## 📝 Ghi Chú Implementation

1. **Shared Module**: Chứa protobuf definitions, common DTOs, exception classes → build jar → install local → các service depend
2. **Database Migration**: Dùng Flyway (mặc định Spring Boot) - mỗi service có `src/main/resources/db/migration/V1__init.sql`
3. **Configuration**: `application.yml` per service + `application-docker.yml` override qua Spring Profile `docker`
4. **Testing**: Testcontainers cho integration test (PostgreSQL, Redis, Kafka)
5. **Code Quality**: Spotless (google-java-format), Checkstyle, ArchUnit (kiểm tra layer architecture)
6. **Java Version**: **21 LTS** (Spring Boot 3.4 baseline)
7. **Embedding**: **OpenAI text-embedding-3-small (1536 dimensions)** - cần `OPENAI_API_KEY` env var
8. **MCP Auth**: **Client Credentials Flow** - Keycloak client `mcp-client` với Service Accounts
9. **Outbox**: **@Scheduled poll 1s** - đơn giản, đủ demo; Phase 7 có thể nâng cấp Debezium CDC
10. **Voucher**: **Đã bỏ** - tập trung core booking + ordering

---

*Plan tạo ngày: 2026-12-06*
*Phiên bản: 1.0*