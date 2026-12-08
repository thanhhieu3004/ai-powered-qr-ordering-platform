# Frontend — AI-Powered QR Ordering Platform

Giao diện web cho hệ thống gọi món tại bàn bằng QR, xây dựng bằng **Next.js 15 (App Router) + TypeScript + Tailwind CSS**, gọi tập trung qua **API Gateway** (`http://localhost:8087`).

## Yêu cầu

- Docker Desktop
- Backend đang chạy (xem README gốc ở thư mục repo)

## Chạy

Frontend được build và chạy cùng toàn bộ stack bằng Docker Compose (xem mục **Chạy local** ở README gốc):

```bash
# Từ thư mục gốc repo
docker compose up -d --build
# → http://localhost:3000
```

## Biến môi trường

| Biến | Mặc định | Mô tả |
|---|---|---|
| `NEXT_PUBLIC_API_BASE_URL` | `http://localhost:8087` | Base URL của API Gateway |
| `NEXT_PUBLIC_KEYCLOAK_URL` | `http://localhost:8180` | Keycloak server |
| `NEXT_PUBLIC_KEYCLOAK_REALM` | `restaurant-realm` | Realm |
| `NEXT_PUBLIC_KEYCLOAK_CLIENT_ID` | `api-gateway` | Client public cho password grant |

## Đăng nhập (tài khoản demo)

| Vai trò | User / Pass | Quyền |
|---|---|---|
| Phục vụ | `waiter` / `waiter` | Menu, quét QR gọi món, AI, Kitchen Display (KDS) |
| Quản trị | `admin` / `admin` | + Trang Quản trị |

Khách quét QR tại bàn dùng luồng công khai, không cần đăng nhập.

Đăng nhập dùng **OAuth2 password grant** trực tiếp từ Keycloak, sau đó gửi `Authorization: Bearer <token>` tới gateway.

## Trang & chức năng

| Route | Chức năng | API chính |
|---|---|---|
| `/` | Trang chủ | — |
| `/login` | Đăng nhập | Keycloak token |
| `/menu` | Thực đơn + tìm món RAG | `GET /api/dishes`, `/api/dishes/rag`, `/api/categories`, `/api/combos` |
| `/menu/[id]` | Chi tiết món + review | `GET/POST /api/dishes/{id}/reviews` |
| `/t/[qrCode]` | **Gọi món tại bàn (public, quét QR)** | `GET /api/tables/by-qr/{qrCode}`, `POST /api/orders`, `/items`, `/confirm`, `GET /api/tables/{id}/status` (SSE) |
| `/orders` | Tạo/tra cứu đơn (nhân viên) | `GET /api/tables`, `POST /api/orders` |
| `/orders/[id]` | Chi tiết đơn + món + thanh toán | `POST /api/orders/{id}/items`, `/confirm`, `/pay`, `POST /api/payment/pay` |
| `/payment/return` | Trang nhận callback VNPay/MoMo | — |
| `/kds` | Kitchen Display realtime | `GET /api/kds/stream` (SSE), `/api/kds/orders`, `POST /api/kds/orders/{id}/status` |
| `/admin` | Quản lý món/danh mục/combo + bàn & mã QR | CRUD `/api/dishes`, `/api/categories`, `/api/combos`, `GET /api/tables` |
| `/ai` | Chat AI streaming + MCP tools | `POST /api/ai/chat/stream` (SSE), `/api/ai/sessions`, `/api/ai/mcp/tools` |

## Ghi chú kỹ thuật

- **SSE qua `fetch` + ReadableStream** (`src/lib/sse.ts`) thay vì `EventSource`, để gửi được header `Authorization` và hỗ trợ cả `POST` (AI chat).
- **Idempotency-Key** tự sinh cho `POST /api/payment/pay`.
- **Xử lý 401** tự động xoá token và chuyển về `/login`; **token sắp hết hạn** được refresh tự động.
- **Envelope** `ApiResponse { success, data, error, timestamp }` được unwrap sẵn trong `src/lib/api.ts`.
- Cấu trúc: `src/app` (routes), `src/components`, `src/hooks` (React Query), `src/lib`, `src/types`.
