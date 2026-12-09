#!/usr/bin/env bash
# ============================================================
# Dọn đĩa định kỳ cho VPS nhỏ (28GB).
# - Đĩa >= 80%  -> prune image/build cache cũ hơn 24h (mạnh tay)
# - Đĩa <  80%  -> prune image/build cache cũ hơn 7 ngày (nhẹ nhàng)
# - KHÔNG đụng docker volumes (tránh mất dữ liệu DB).
#
# Cài: cp vào /usr/local/bin + systemd timer (xem README).
# ============================================================
set -euo pipefail

LOG=/var/log/qro-disk-cleanup.log
exec >>"$LOG" 2>&1

echo "==== $(date -Is) ===="

USED=$(df --output=pcent / | tail -n 1 | tr -dc '0-9')
echo "disk used before: ${USED}%"

if [ "$USED" -ge 80 ]; then
  AGE=24h
  echo "!! Đĩa >= 80% -> prune mạnh (24h)"
else
  AGE=168h
  echo "Đĩa bình thường -> prune nhẹ (7 ngày)"
fi

# Image không container nào dùng + build cache
docker image prune -af --filter "until=$AGE" || true
docker builder prune -af --filter "until=$AGE" || true

# Container đã dừng > 48h (không ảnh hưởng container đang chạy)
docker container prune -f --filter "until=48h" || true

# Log hệ thống
apt-get clean || true
journalctl --vacuum-time=7d || true
find /var/log -type f -name "*.log" -size +100M -exec truncate -s 20M {} \; 2>/dev/null || true

echo "disk after:"
df -h /
docker system df || true
echo