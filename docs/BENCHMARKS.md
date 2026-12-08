# Benchmark dẫn chứng: Redis Rate Limiter & Kafka Transactional Outbox

Tài liệu này ghi lại **số liệu before/after** của 2 kịch bản tối ưu, dùng làm dẫn chứng cho CV:

1. **Redis Token Bucket Rate Limiter (Lua)** vs **không giới hạn**.
2. **Transactional Outbox + Kafka** vs **gọi sync HTTP giữa services**.

Hai test nằm ở:

- `backend/api-gateway/src/test/java/com/booking/gateway/ratelimit/TokenBucketRateLimiterBenchmarkTest.java`
- `backend/booking-order-service/src/test/java/com/booking/booking/outbox/OutboxKafkaBenchmarkTest.java`

Cả hai gắn tag `benchmark` và tự ghi báo cáo Markdown vào `target/cv-evidence/` sau khi chạy.

## Cách chạy

```powershell
cd backend

# 1. Redis rate limiter (cần Docker - dùng Testcontainers redis:7-alpine)
mvn -pl api-gateway -am test -Dtest=TokenBucketRateLimiterBenchmarkTest -DfailIfNoTests=false

# 2. Kafka outbox (không cần Docker - Embedded KRaft broker trong JVM)
mvn -pl booking-order-service -am test -Dtest=OutboxKafkaBenchmarkTest -DfailIfNoTests=false '-Dsurefire.failIfNoSpecifiedTests=false'
```

Hoặc chạy tất cả:

```powershell
powershell -File scripts/benchmarks/run-cv-benchmarks.ps1
```

Báo cáo sinh ra tại:

- `backend/api-gateway/target/cv-evidence/redis-rate-limiter-before-after.md`
- `backend/booking-order-service/target/cv-evidence/kafka-outbox-before-after.md`

> Số liệu phụ thuộc máy chạy và dao động giữa các lần chạy; hãy chạy lại và dùng báo cáo mới nhất khi ghi CV.

---

## 1. Redis Token Bucket Rate Limiter (Lua) vs không giới hạn

**Kịch bản:** 300 request đồng thời (24 luồng) vào API; downstream mô phỏng **DB pool 8 connections, 5 ms/query**.

| Chỉ số | Before: không limiter | After: Redis + Lua token bucket | Delta |
|---|---:|---:|---:|
| Requests allowed | 300 | 30 | -90% |
| Requests rejected (429) | 0 | 270 | +270 |
| **Lượt chạm DB (DB hits)** | **300** | **30** | **-90%** |
| Tổng thời gian | 194.7 ms | 121.5 ms | ~1.6x nhanh hơn |
| Throughput | 1540.8 req/s | 2469.1 req/s | ~1.6x |
| P95 latency (tất cả request) | 20.02 ms | 16.19 ms | giảm |

**Kết luận:** limiter chặn 90% request ngay tại gateway (HTTP 429) trước khi chạm DB, nên tải DB giảm 90% và throughput tăng ~1.6 lần. Request bị chặn phản hồi tức thì thay vì chờ DB.

**Cơ chế:** toàn bộ token bucket (nạp token theo thời gian + tiêu thụ) chạy atomic trong 1 Lua script trên Redis → nhiều gateway instance dùng chung giới hạn mà không race condition.

### Caveat
- Downstream được mô phỏng (DB pool + 5 ms/query). Throughput phụ thuộc CPU/số core nên dao động giữa các lần chạy.
- Phần "P95 accepted" không phải điểm mạnh (Redis RTT cộng thêm ~0.x ms); giá trị của limiter nằm ở việc bảo vệ DB, không phải giảm latency từng request.

---

## 2. Kafka Transactional Outbox vs Sync HTTP

**Kịch bản:** 40 lượt đặt đơn; `menu-review-service` mô phỏng **40 ms/request** cho thao tác giữ tồn kho.

| Chỉ số | Before: sync HTTP | After: Outbox + Kafka | Delta |
|---|---:|---:|---:|
| Avg request latency | 43.75 ms | **0.91 ms** | **~48x nhanh hơn** |
| P95 request latency | 42.75 ms | 0.30 ms | giảm mạnh |
| Tổng thời gian 40 request | 1750.0 ms | 36.4 ms | ~48x |
| Throughput | 22.9 req/s | **1100.2 req/s** | ~48x |
| Đặt đơn thành công khi menu-service down | Không | **Có** | - |
| Kafka delivery (nền) | N/A | 40/40 event trong 86.4 ms | - |

**Kết luận:** request đặt đơn chỉ ghi 1 dòng outbox rồi trả về ngay (<1 ms); việc đẩy event sang Kafka diễn ra ở background. Vì vậy:
- latency đặt đơn giảm từ ~44 ms xuống <1 ms,
- throughput tăng ~48 lần,
- đặt đơn **vẫn thành công khi menu-review-service downtime** (at-least-once delivery).

### Caveat
- Latency đo trên đường ghi outbox (repository in-memory) + Kafka thật; môi trường production cộng thêm thời gian insert DB thật.
- Kafka chạy dạng **embedded KRaft broker trong JVM** (`EmbeddedKafkaKraftBroker`) nên test không cần Docker.
- Kafka delivery đo phần publish nền; trong hệ thống thật đây là `@Scheduled` poll mỗi giây.

---

## Bullet CV (tiếng Anh, copy-paste được)

- *Implemented a **Redis + Lua token-bucket rate limiter** for the API gateway: cut downstream DB load by **90%** (300 → 30 DB hits) and raised throughput **~1.6x** under a 300-request, 24-concurrent burst, rejecting excess traffic instantly with HTTP 429.*
- *Replaced synchronous inter-service HTTP calls with a **Transactional Outbox + Kafka** flow: booking latency dropped from **~44 ms to <1 ms (~48x)** and throughput rose from **22.9 to ~1100 req/s**, while bookings still succeed when the downstream service is down (at-least-once delivery, 40/40 events delivered).*

## Bullet CV (tiếng Việt)

- *Xây dựng **Redis Token Bucket rate limiter bằng Lua** cho API gateway: giảm **90% tải DB** (300 → 30 lượt chạm DB) và tăng throughput **~1,6 lần** với 300 request đồng thời, chặn request vượt ngưỡng ngay bằng HTTP 429.*
- *Thay gọi sync HTTP giữa services bằng **Transactional Outbox + Kafka**: latency đặt đơn giảm từ **~44 ms xuống <1 ms (~48 lần)**, throughput từ **22,9 lên ~1100 req/s**, đặt đơn vẫn thành công khi service downstream downtime.*

---

## Ghi chú kỹ thuật

| Thành phần | Công nghệ benchmark |
|---|---|
| Redis | Testcontainers `redis:7-alpine`, `TokenBucketRateLimiter` + `scripts/token_bucket.lua` |
| Kafka | `EmbeddedKafkaKraftBroker` (KRaft, in-JVM), `OutboxWriter` + `OutboxPublisher` |
| Đo lường | `System.nanoTime()`, busy-wait mô phỏng downstream, P95 nội bộ |
| Test tag | `@Tag("benchmark")` |
