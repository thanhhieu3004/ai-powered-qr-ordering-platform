# Frontend — Booking & Order

Giao diện web cho hệ thống đặt bàn + đặt món, xây dựng bằng **Next.js 15 (App Router) + TypeScript + Tailwind CSS**, gọi tập trung qua **API Gateway** (`http://localhost:8087`).

## Yêu cầu

- Node.js ≥ 18 (khuyến nghị 20+)
- Backend đang chạy (xem README gốc ở thư mục repo)

## Cài đặt & chạy

```bash
cd frontend
npm install
cp .env.example .env.local     # chỉnh nếu gateway/Keycloak khác mặc định
npm run dev                    # http://localhost:3000
```

Build production:

```bash
npm run build
npm run start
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
| Khách hàng | `customer` / `customer` | Menu, đặt bàn, gọi món, AI |
| Phục vụ | `waiter` / `waiter` | + Kitchen Display (KDS) |
| Quản trị | `admin` / `admin` | + Trang Quản trị |

Đăng nhập dùng **OAuth2 password grant** trực tiếp từ Keycloak, sau đó gửi `Authorization: Bearer <token>` tới gateway.

## Trang & chức năng

| Route | Chức năng | API chính |
|---|---|---|
| `/` | Trang chủ | — |
| `/login` | Đăng nhập | Keycloak token |
| `/menu` | Thực đơn + tìm món RAG | `GET /api/dishes`, `/api/dishes/rag`, `/api/categories`, `/api/combos` |
| `/menu/[id]` | Chi tiết món + review | `GET/POST /api/dishes/{id}/reviews` |
| `/booking` | Đặt bàn + SSE trạng thái | `GET /api/tables/available`, `POST /api/bookings`, `GET /api/bookings/{id}/status` (SSE) |
| `/orders` | Tạo/tra cứu đơn | `GET /api/tables`, `POST /api/orders` |
| `/orders/[id]` | Chi tiết đơn + món + thanh toán | `POST /api/orders/{id}/items`, `/confirm`, `/pay`, `POST /api/payment/pay` |
| `/payment/return` | Trang nhận callback VNPay/MoMo | — |
| `/kds` | Kitchen Display realtime | `GET /api/kds/stream` (SSE), `/api/kds/orders`, `POST /api/kds/orders/{id}/status` |
| `/admin` | Quản lý món/danh mục/combo | CRUD `/api/dishes`, `/api/categories`, `/api/combos` |
| `/ai` | Chat AI streaming + MCP tools | `POST /api/ai/chat/stream` (SSE), `/api/ai/sessions`, `/api/ai/mcp/tools` |

## Ghi chú kỹ thuật

- **SSE qua `fetch` + ReadableStream** (`src/lib/sse.ts`) thay vì `EventSource`, để gửi được header `Authorization` và hỗ trợ cả `POST` (AI chat).
- **Idempotency-Key** tự sinh cho `POST /api/bookings` và `POST /api/payment/pay`.
- **Xử lý 401** tự động xoá token và chuyển về `/login`; **token sắp hết hạn** được refresh tự động.
- **Envelope** `ApiResponse { success, data, error, timestamp }` được unwrap sẵn trong `src/lib/api.ts`.
- Cấu trúc: `src/app` (routes), `src/components`, `src/hooks` (React Query), `src/lib`, `src/types`.
