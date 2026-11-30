#!/usr/bin/env bash
# One-time setup of the Garuda pilot VM (Ubuntu 24.04 LTS on Compute Engine). Run on the VM as your own user:
#
#   bash vm-setup.sh
#
# Installs Docker Engine with the Compose plugin, adds 4 GB of swap (the Java and npm image builds and ClamAV are
# memory hungry), lets your user run docker, and installs a daily database backup timer. Safe to run again.
set -euo pipefail

if ! command -v docker >/dev/null 2>&1; then
  sudo apt-get update -y
  sudo apt-get install -y ca-certificates curl gnupg
  sudo install -m 0755 -d /etc/apt/keyrings
  curl -fsSL https://download.docker.com/linux/ubuntu/gpg | sudo gpg --dearmor -o /etc/apt/keyrings/docker.gpg
  sudo chmod a+r /etc/apt/keyrings/docker.gpg
  echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.gpg] \
https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo "$VERSION_CODENAME") stable" \
    | sudo tee /etc/apt/sources.list.d/docker.list >/dev/null
  sudo apt-get update -y
  sudo apt-get install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin git
fi
sudo usermod -aG docker "$USER"

if ! swapon --show | grep -q /swapfile; then
  sudo fallocate -l 4G /swapfile
  sudo chmod 600 /swapfile
  sudo mkswap /swapfile
  sudo swapon /swapfile
  echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab >/dev/null
fi

# Daily database backup at 02:30 (VM time) with deploy/gcp/backup.sh, run from the checkout in $HOME/garuda.
REPO_DIR="${REPO_DIR:-$HOME/garuda}"
sudo tee /etc/systemd/system/garuda-backup.service >/dev/null <<EOF
[Unit]
Description=Garuda database backup
[Service]
Type=oneshot
User=$USER
WorkingDirectory=$REPO_DIR
ExecStart=/usr/bin/bash $REPO_DIR/deploy/gcp/backup.sh
EOF
sudo tee /etc/systemd/system/garuda-backup.timer >/dev/null <<'EOF'
[Unit]
Description=Daily Garuda database backup
[Timer]
OnCalendar=*-*-* 02:30:00
Persistent=true
[Install]
WantedBy=timers.target
EOF
sudo systemctl daemon-reload
sudo systemctl enable --now garuda-backup.timer

echo "Done. Log out and back in (so docker works without sudo), then continue with the README."
