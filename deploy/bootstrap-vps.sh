#!/usr/bin/env bash
# ============================================================
# Bootstrap VPS Ubuntu (22.04 / 24.04 / 26.04) cho QR Ordering Platform
# Idempotent: chạy lại nhiều lần không hỏng hệ thống.
#
#   ssh ubuntu@<vps> 'bash -s' < deploy/bootstrap-vps.sh
# ============================================================
set -euo pipefail

log() { printf '\n\033[1;36m==> %s\033[0m\n' "$*"; }

log "Cập nhật apt index"
export DEBIAN_FRONTEND=noninteractive
sudo apt-get update -y

log "Cài gói cơ bản"
sudo apt-get install -y --no-install-recommends \
  ca-certificates curl gnupg lsb-release ufw nginx unzip jq htop fail2ban

# ------------------------------------------------------------
# Docker Engine + Compose plugin (repo chính thức)
# ------------------------------------------------------------
if ! command -v docker >/dev/null 2>&1; then
  log "Cài Docker Engine"
  sudo install -m 0755 -d /etc/apt/keyrings
  curl -fsSL https://download.docker.com/linux/ubuntu/gpg \
    | sudo gpg --dearmor -o /etc/apt/keyrings/docker.gpg
  sudo chmod a+r /etc/apt/keyrings/docker.gpg
  echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.gpg] https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo "$VERSION_CODENAME") stable" \
    | sudo tee /etc/apt/sources.list.d/docker.list >/dev/null
  sudo apt-get update -y
  sudo apt-get install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
else
  log "Docker đã có: $(docker --version)"
fi

sudo systemctl enable --now docker
sudo usermod -aG docker "$USER" || true

# ------------------------------------------------------------
# Swap (RAM 8GB, JVM stack khá nặng -> thêm 4GB swap an toàn)
# ------------------------------------------------------------
if ! sudo swapon --show | grep -q '/swapfile'; then
  log "Tạo swap 4GB"
  sudo fallocate -l 4G /swapfile
  sudo chmod 600 /swapfile
  sudo mkswap /swapfile
  sudo swapon /swapfile
  grep -q '^/swapfile' /etc/fstab || echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
else
  log "Swap đã tồn tại"
fi
sudo sysctl -w vm.swappiness=10 >/dev/null || true
grep -q '^vm.swappiness' /etc/sysctl.conf || echo 'vm.swappiness=10' | sudo tee -a /etc/sysctl.conf >/dev/null

# ------------------------------------------------------------
# UFW firewall
# ------------------------------------------------------------
log "Cấu hình UFW (22, 80, 443)"
sudo ufw allow 22/tcp
sudo ufw allow 80/tcp
sudo ufw allow 443/tcp
sudo ufw --force enable
sudo ufw status

# ------------------------------------------------------------
# Thư mục ứng dụng
# ------------------------------------------------------------
log "Tạo thư mục /opt/qro-platform"
sudo mkdir -p /opt/qro-platform
sudo chown -R "$USER":"$USER" /opt/qro-platform

# ------------------------------------------------------------
# Docker daemon tuning: log rotation (tránh đầy disk 20GB)
# ------------------------------------------------------------
if [ ! -f /etc/docker/daemon.json ]; then
  log "Cấu hình log rotation cho Docker"
  sudo tee /etc/docker/daemon.json >/dev/null <<'EOF'
{
  "log-driver": "json-file",
  "log-opts": { "max-size": "20m", "max-file": "3" },
  "live-restore": true
}
EOF
  sudo systemctl restart docker
fi

# ------------------------------------------------------------
# Fail2ban cho SSH
# ------------------------------------------------------------
sudo systemctl enable --now fail2ban >/dev/null 2>&1 || true

log "HOÀN TẤT bootstrap"
echo "docker : $(docker --version)"
echo "compose: $(docker compose version --short)"
echo "nginx  : $(nginx -v 2>&1)"
echo "disk   :"; df -h / | tail -1
echo "mem    :"; free -h | head -2