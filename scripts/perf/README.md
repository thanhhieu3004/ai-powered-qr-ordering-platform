# Performance & reliability tests (Phase 7.2 / 7.4)

Các bài test dưới đây chạy trên stack local đã khởi động:

```bash
docker compose up -d postgres redis kafka keycloak eureka
mvn -f backend/pom.xml clean install -DskipTests
docker compose up -d --build
```

Lấy token trước khi test:

```bash
TOKEN=$(curl -s -X POST http://localhost:8180/realms/restaurant-realm/protocol/openid-connect/token \
  -d grant_type=password -d client_id=api-gateway \
  -d username=customer -d password=customer | jq -r .access_token)
```

## 1. Rate limit (Redis Token Bucket)

Yêu cầu [k6](https://k6.io/):

```bash
k6 run -e TOKEN="$TOKEN" scripts/perf/rate-limit.js
```

Xem thêm `X-RateLimit-Remaining` / `X-RateLimit-Capacity`; khi vượt bucket phải trả **429**.
Nếu Redis chết, gateway **fail-open** (request vẫn đi tiếp).

## 2. gRPC check stock (< 5ms p99 mục tiêu)

Yêu cầu [ghz](https://github.com/bojand/ghz):

```bash
DISH_ID=$(curl -s http://localhost:8082/api/dishes | jq -r '.data[0].id')

ghz --insecure \
  --proto backend/shared/shared-proto/src/main/proto/menu.proto \
  --call com.booking.menu.MenuService/GetDishDetail \
  -d "{\"dish_id\":\"$DISH_ID\"}" \
  -n 10000 -c 100 \
  localhost:9082
```

Kỳ vọng p99 < 5ms khi máy đủ tài nguyên (số liệu tham khảo, phụ thuộc CPU).

## 3. Lua atomic promo stock (zero race)

`PromoStockService` dùng script Lua `DECR_PROMO_STOCK` trên key `promo:stock:{dishId}`.
Có thể kiểm tra atomic trực tiếp bằng `redis-benchmark` (2000 lệnh, 200 kết nối):

```bash
redis-cli SET promo:stock:stress 2000

redis-benchmark -n 2000 -c 200 -q \
  EVAL "local c=tonumber(redis.call('GET', KEYS[1]) or '0'); if c>=1 then return redis.call('DECRBY', KEYS[1], 1) else return -1 end" 1 promo:stock:stress 1

redis-cli GET promo:stock:stress   # phải là 0, không âm
```

## 4. SSE 500 kết nối đồng thời (KDS / AI)

Dùng [oha](https://github.com/hatoo/oha):

```bash
oha -c 500 -n 5000 --no-tui "http://localhost:8083/api/kds/stream?kitchenId=KITCHEN-1"
```

Theo dõi heap qua Grafana (`JVM heap used`) hoặc:

```bash
curl -s http://localhost:8083/actuator/metrics/jvm.memory.used | jq
```

## 5. Outbox reliability

Unit test mô phỏng crash/publish lỗi:

```bash
mvn -f backend/pom.xml -pl booking-order-service -Dtest=OutboxPublisherTest test
```

Kiểm thử thủ công:

1. Dừng Kafka (`docker compose stop kafka`).
2. Tạo booking qua gateway → event nằm trong `outbox_events` với `published_at IS NULL`.
3. Bật lại Kafka (`docker compose start kafka`).
4. Trong < 2s publisher `@Scheduled(1s)` đẩy event và set `published_at`.
