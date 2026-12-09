# Deploy & CI/CD

Tài liệu ngắn gọn cho pipeline deploy production lên VPS AWS EC2.

## Kiến trúc

```
GitHub (push main)
   │
   ▼
GitHub Actions ── test ──▶ build 8 images ──push──▶ Docker Hub
                                            (thanhhieu3004/qro-platform:<svc>-<sha>)
   │
   ▼ ssh
VPS /opt/qro-platform
   ├─ docker compose -f docker-compose.prod.yml  (chỉ pull, không build)
   ├─ Nginx (host, 80/443)  ──┬─ /       → frontend:3000
   │                          ├─ /api/   → api-gateway:8087
   │                          └─ /auth/  → keycloak:8180
   └─ /.env  (secrets, KHÔNG commit)
```

## Cấu trúc thư mục local

| File | Mô tả |
|------|-------|
| `docker-compose.prod.yml` | Stack production, pull image, mem_limit, healthcheck |
| `deploy/bootstrap-vps.sh` | Cài Docker, Nginx, UFW, swap, log rotation (chạy 1 lần) |
| `deploy/scripts/deploy.sh` | Pull + up + health check + rollback (chạy trên VPS) |
| `deploy/scripts/enable-https.sh` | Xin Let's Encrypt + bật config HTTPS |
| `deploy/nginx/*.conf` | Reverse proxy (bản HTTP ban đầu, bản HTTPS sau) |
| `deploy/.env.prod.example` | Mẫu biến môi trường production |
| `.github/workflows/ci.yml` | Test backend + frontend trên PR/push |
| `.github/workflows/deploy.yml` | Build/push image → deploy VPS → smoke test |

## GitHub Secrets cần khai báo

`Settings → Secrets and variables → Actions`:

| Secret | Giá trị |
|--------|---------|
| `DOCKERHUB_USERNAME` | `thanhhieu3004` |
| `DOCKERHUB_TOKEN` | Access token Docker Hub (Read & Write) |
| `VPS_HOST` | `13.55.234.243` (hoặc domain) |
| `VPS_USER` | `ubuntu` |
| `VPS_PORT` | `22` |
| `VPS_SSH_KEY` | Nội dung file `j2ee.pem` (dán cả dòng BEGIN/END) |

## Vận hành

```bash
# Deploy thủ công 1 tag (chạy trên VPS)
cd /opt/qro-platform
IMAGE_TAG=<tag> bash deploy/scripts/deploy.sh <tag>

# Xem trạng thái
docker compose --env-file .env -f docker-compose.prod.yml ps
docker compose --env-file .env -f docker-compose.prod.yml logs -f api-gateway

# Rollback nhanh về tag trước
IMAGE_TAG=<tag-cu> docker compose --env-file .env -f docker-compose.prod.yml up -d --wait
```

## Bật HTTPS

```bash
sudo DOMAIN=hieudagiacngo.codes EMAIL=thanhhieunguyen3004@gmail.com \
  bash /opt/qro-platform/deploy/scripts/enable-https.sh
```

Điều kiện: DNS `A @` và `A www` đã trỏ về IP VPS, port 80 mở.

## Ghi chú tài nguyên (m7i-flex.large: 2 vCPU / 8GB)

- Tổng `mem_limit` ~7.4GB + swap 4GB → chạy ổn nhưng không dư.
- Observability (Prometheus/Loki/Grafana/Zipkin) **tắt mặc định**. Bật khi cần:
  `docker compose --profile observability ... up -d`
- `TRACING_SAMPLING_PROBABILITY=0.1` để giảm tải Zipkin.
- Nên nâng EBS từ 28GB → 50GB nếu build/pull nhiều image.