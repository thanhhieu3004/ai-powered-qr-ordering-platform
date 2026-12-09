#!/usr/bin/env bash
# ============================================================
# Bật HTTPS (Let's Encrypt) cho domain, chạy TRÊN VPS.
#
#   sudo DOMAIN=hieudagiacngo.codes EMAIL=you@example.com \
#        bash deploy/scripts/enable-https.sh
#
# Điều kiện:
#  - DNS A record của DOMAIN và www.DOMAIN đã trỏ về IP VPS.
#  - Nginx đang chạy với config HTTP (qro-platform.http.conf) và port 80 mở.
# ============================================================
set -euo pipefail

DOMAIN="${DOMAIN:-hieudagiacngo.codes}"
EMAIL="${EMAIL:?Cần EMAIL cho Let's Encrypt}"
APP_DIR="${APP_DIR:-/opt/qro-platform}"
NGINX_AVAIL=/etc/nginx/sites-available
NGINX_ENABLED=/etc/nginx/sites-enabled

log() { printf '\n\033[1;36m==> %s\033[0m\n' "$*"; }

if [[ "$(id -u)" -ne 0 ]]; then
  echo "Chạy bằng sudo." >&2
  exit 1
fi

log "Cài certbot"
export DEBIAN_FRONTEND=noninteractive
apt-get update -y >/dev/null
apt-get install -y certbot

log "Chuẩn bị webroot"
mkdir -p /var/www/certbot

log "Cấp chứng chỉ cho $DOMAIN (và www.$DOMAIN)"
certbot certonly --webroot -w /var/www/certbot \
  -d "$DOMAIN" -d "www.$DOMAIN" \
  --email "$EMAIL" --agree-tos --no-eff-email \
  --non-interactive --keep-until-expiring

log "Cài nginx config HTTPS"
install -m 0644 "$APP_DIR/deploy/nginx/qro-platform.https.conf" \
  "$NGINX_AVAIL/qro-platform.conf"
ln -sf "$NGINX_AVAIL/qro-platform.conf" "$NGINX_ENABLED/qro-platform.conf"
rm -f "$NGINX_ENABLED/default"

log "Kiểm tra & reload nginx"
nginx -t
systemctl reload nginx

log "Bật auto-renew (systemd timer)"
systemctl enable --now certbot.timer >/dev/null 2>&1 || true

# Hook reload nginx sau mỗi lần renew
mkdir -p /etc/letsencrypt/renewal-hooks/deploy
cat >/etc/letsencrypt/renewal-hooks/deploy/reload-nginx.sh <<'EOF'
#!/bin/sh
systemctl reload nginx
EOF
chmod +x /etc/letsencrypt/renewal-hooks/deploy/reload-nginx.sh

log "HTTPS đã bật: https://$DOMAIN"