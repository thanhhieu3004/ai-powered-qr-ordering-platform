#!/usr/bin/env bash
# ============================================================
# Deploy 1 tag image lên VPS (chạy TRÊN VPS, thường do GitHub Actions gọi).
#
#   ./deploy.sh <IMAGE_TAG>          # ví dụ: 2026-12-09-abc1234
#   ./deploy.sh <IMAGE_TAG> --no-prune
#
# Đặc điểm:
#  - pull trước, sau đó `up -d --wait` -> nếu service không healthy thì
#    tự rollback về tag trước đó.
#  - Giữ lại 2 tag gần nhất để rollback nhanh.
# ============================================================
set -euo pipefail

APP_DIR="${APP_DIR:-/opt/qro-platform}"
TAG="${1:-}"
PRUNE="${2:-}"

if [[ -z "$TAG" ]]; then
  echo "Usage: $0 <IMAGE_TAG> [--no-prune]" >&2
  exit 2
fi

cd "$APP_DIR"

COMPOSE=(docker compose --env-file .env -f docker-compose.prod.yml)

log() { printf '\n\033[1;36m==> %s\033[0m\n' "$*"; }
fail() { printf '\n\033[1;31m!! %s\033[0m\n' "$*" >&2; }

# Ghi trang thai de CI poll (xem .github/workflows/deploy.yml)
set_status() { printf '%s %s\n' "$1" "$TAG" > "$APP_DIR/.last_deploy_status"; }

set_status RUNNING

# ---------- Docker Hub login (nếu workflow truyền credentials) ----------
if [[ -n "${DOCKERHUB_USERNAME:-}" && -n "${DOCKERHUB_TOKEN:-}" ]]; then
  log "docker login as $DOCKERHUB_USERNAME"
  echo "$DOCKERHUB_TOKEN" | docker login -u "$DOCKERHUB_USERNAME" --password-stdin >/dev/null
fi

PREV_TAG="$(cat .current_tag 2>/dev/null || true)"

log "Deploy tag: $TAG (previous: ${PREV_TAG:-none})"

# Mọi lệnh compose đều cần IMAGE_TAG (compose file dùng :?IMAGE_TAG) -> export 1 lần.
export IMAGE_TAG="$TAG"

# ---------- Pull images ----------
log "Pulling images"
if ! "${COMPOSE[@]}" pull; then
  fail "Pull thất bại. Không thay đổi gì trên hệ thống."
  set_status FAILED_PULL
  exit 1
fi

# ---------- Up ----------
# Lần deploy đầu, Keycloak phải "augment" + tạo schema DB nên có thể mất 3-5 phút
# trên VPS 2 vCPU -> timeout phải rộng.
WAIT_TIMEOUT="${WAIT_TIMEOUT:-900}"
log "Starting stack (wait-timeout ${WAIT_TIMEOUT}s)"
set +e
IMAGE_TAG="$TAG" "${COMPOSE[@]}" up -d --remove-orphans --wait --wait-timeout "$WAIT_TIMEOUT"
UP_RC=$?
set -e

if [[ $UP_RC -ne 0 ]]; then
  fail "Stack không healthy sau khi up (rc=$UP_RC)."
  "${COMPOSE[@]}" ps || true
  "${COMPOSE[@]}" logs --tail=80 --no-color || true

  if [[ -n "$PREV_TAG" && "$PREV_TAG" != "$TAG" ]]; then
    fail "ROLLBACK về tag $PREV_TAG"
    IMAGE_TAG="$PREV_TAG" "${COMPOSE[@]}" up -d --remove-orphans --wait --wait-timeout "$WAIT_TIMEOUT" || true
    "${COMPOSE[@]}" ps || true
  fi
  set_status FAILED_UNHEALTHY
  exit 1
fi

# ---------- Ghi nhận tag ----------
echo "$TAG" > .current_tag

# ---------- Health check tổng ----------
log "Health check"
for url in http://127.0.0.1:8087/actuator/health http://127.0.0.1:3000/; do
  code="$(curl -s -o /dev/null -w '%{http_code}' --max-time 10 "$url" || echo 000)"
  echo "  $url -> $code"
done

# ---------- Dọn image cũ (giữ tag hiện tại + previous) ----------
if [[ "$PRUNE" != "--no-prune" ]]; then
  log "Prune images cũ"
  docker image prune -f --filter "until=168h" >/dev/null 2>&1 || true
fi

log "Deploy xong: $TAG"
"${COMPOSE[@]}" ps
set_status SUCCESS