#!/usr/bin/env bash
# StarChord VPS 一键配置脚本：自动 HTTPS (Caddy 反代 Navidrome) + 轻量级反馈接收服务
# 用法示例：
#   1) 已有域名（强烈推荐，自动签免费 Let's Encrypt HTTPS 证书）：
#      sudo bash vps-https-feedback-setup.sh --domain music.example.com --webhook "https://open.feishu.cn/..."
#   2) 暂未买域名（仅先部署反馈接口到 4534 端口，后续买域名后再补跑上面命令切 HTTPS）：
#      sudo bash vps-https-feedback-setup.sh --ip-only

set -euo pipefail

DOMAIN=""
WEBHOOK_URL=""
NAVIDROME_UPSTREAM="127.0.0.1:4533"
FEEDBACK_PORT="4534"
IP_ONLY="false"
RAW_REPO_BASE="https://raw.githubusercontent.com/luxiaozhouljt/StarChord/main"
MIRROR_PREFIX=""

while [[ $# -gt 0 ]]; do
  case "$1" in
    --domain) DOMAIN="${2:-}"; shift 2 ;;
    --webhook) WEBHOOK_URL="${2:-}"; shift 2 ;;
    --navidrome-upstream) NAVIDROME_UPSTREAM="${2:-127.0.0.1:4533}"; shift 2 ;;
    --feedback-port) FEEDBACK_PORT="${2:-4534}"; shift 2 ;;
    --mirror) MIRROR_PREFIX="${2:-}"; shift 2 ;;
    --ip-only) IP_ONLY="true"; shift ;;
    *) echo "Unknown arg: $1"; exit 1 ;;
  esac
done

if [[ "$IP_ONLY" != "true" && -z "$DOMAIN" ]]; then
  echo "请传入 --domain music.你的域名.com（或传入 --ip-only 暂先仅启动反馈服务）"
  exit 1
fi

if [[ $EUID -ne 0 ]]; then
  echo "请使用 root / sudo 运行此脚本"
  exit 1
fi

INSTALL_DIR="/opt/starchord-feedback"
DATA_DIR="/var/lib/starchord-feedback"
mkdir -p "$INSTALL_DIR" "$DATA_DIR"

echo "[1/4] 准备反馈服务脚本..."
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
if [[ -f "$SCRIPT_DIR/feedback-server/feedback_server.py" ]]; then
  cp "$SCRIPT_DIR/feedback-server/feedback_server.py" "$INSTALL_DIR/feedback_server.py"
else
  curl -fsSL "${MIRROR_PREFIX}${RAW_REPO_BASE}/deploy/feedback-server/feedback_server.py" -o "$INSTALL_DIR/feedback_server.py"
fi
chmod +x "$INSTALL_DIR/feedback_server.py"

ADMIN_TOKEN_FILE="$DATA_DIR/.admin_token"
if [[ -f "$ADMIN_TOKEN_FILE" ]]; then
  ADMIN_TOKEN="$(cat "$ADMIN_TOKEN_FILE")"
else
  ADMIN_TOKEN="$(head -c 24 /dev/urandom | od -An -tx1 | tr -d ' \n')"
  printf '%s' "$ADMIN_TOKEN" > "$ADMIN_TOKEN_FILE"
  chmod 600 "$ADMIN_TOKEN_FILE"
fi

BIND_ADDR="127.0.0.1"
if [[ "$IP_ONLY" == "true" ]]; then
  BIND_ADDR="0.0.0.0"
fi

echo "[2/4] 配置 systemd 后台服务 (starchord-feedback.service)..."
cat > /etc/systemd/system/starchord-feedback.service <<EOF
[Unit]
Description=StarChord Feedback & Missing-Song Wishlist Service
After=network-online.target
Wants=network-online.target

[Service]
Type=simple
ExecStart=/usr/bin/python3 ${INSTALL_DIR}/feedback_server.py
Environment=FEEDBACK_BIND=${BIND_ADDR}
Environment=FEEDBACK_PORT=${FEEDBACK_PORT}
Environment=FEEDBACK_DATA_DIR=${DATA_DIR}
Environment=ADMIN_TOKEN=${ADMIN_TOKEN}
Environment=WEBHOOK_URL=${WEBHOOK_URL}
Environment=RATE_LIMIT_MAX=5
Environment=RATE_LIMIT_WINDOW=600
Environment=LIBRARY_BASE_URL=
Environment=LIBRARY_NAME=星弦云曲库
Environment=NAVIDROME_INTERNAL_URL=http://${NAVIDROME_UPSTREAM}
Environment=NAVIDROME_ADMIN_USER=
Environment=NAVIDROME_ADMIN_PASS=
Environment=INVITE_CODE=
Restart=on-failure
RestartSec=3

[Install]
WantedBy=multi-user.target
EOF

systemctl daemon-reload
systemctl enable --now starchord-feedback.service

if [[ "$IP_ONLY" == "true" ]]; then
  echo "[3/4] 跳过 Caddy HTTPS（当前为 --ip-only 模式）"
  echo "[4/4] 完成！"
  echo "============================================================"
  echo " 反馈接口（App 设置 -> 反馈与建议 -> 接收接口）："
  echo "   http://<你的VPS公网IP>:${FEEDBACK_PORT}/api/feedback"
  echo " 管理后台查看反馈："
  echo "   http://<你的VPS公网IP>:${FEEDBACK_PORT}/admin/feedback?token=${ADMIN_TOKEN}"
  echo " 请记得在云防火墙放行 TCP ${FEEDBACK_PORT}（买域名切 HTTPS 后再关闭它）"
  echo "============================================================"
  exit 0
fi

echo "[3/4] 安装并配置 Caddy 自动 HTTPS 反代 ($DOMAIN)..."
if ! command -v caddy >/dev/null 2>&1; then
  apt-get update -y
  apt-get install -y debian-keyring debian-archive-keyring apt-transport-https curl
  curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/gpg.key' | gpg --dearmor -o /usr/share/keyrings/caddy-stable-archive-keyring.gpg
  curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/debian.deb.txt' | tee /etc/apt/sources.list.d/caddy-stable.list >/dev/null
  apt-get update -y
  apt-get install -y caddy
fi

cat > /etc/caddy/Caddyfile <<EOF
${DOMAIN} {
    encode zstd gzip

    header {
        Strict-Transport-Security "max-age=31536000; includeSubDomains"
        X-Content-Type-Options "nosniff"
        Referrer-Policy "no-referrer"
    }

    handle /api/feedback* {
        reverse_proxy 127.0.0.1:${FEEDBACK_PORT}
    }

    handle /api/client-config {
        reverse_proxy 127.0.0.1:${FEEDBACK_PORT}
    }

    handle /api/register {
        reverse_proxy 127.0.0.1:${FEEDBACK_PORT}
    }

    handle /api/app/* {
        reverse_proxy 127.0.0.1:${FEEDBACK_PORT}
    }

    handle /downloads/* {
        reverse_proxy 127.0.0.1:${FEEDBACK_PORT}
    }

    handle /admin/* {
        reverse_proxy 127.0.0.1:${FEEDBACK_PORT}
    }

    handle {
        reverse_proxy ${NAVIDROME_UPSTREAM}
    }
}
EOF

systemctl enable --now caddy
systemctl reload caddy || systemctl restart caddy

echo "[4/4] 全部部署完成！"
echo "============================================================"
echo " 1. StarChord 远程曲库 HTTPS 地址："
echo "    https://${DOMAIN}"
echo " 2. StarChord 反馈接口（自动推导，无需手动填）："
echo "    https://${DOMAIN}/api/feedback"
echo " 3. 管理员查看 Bug 与缺歌清单："
echo "    https://${DOMAIN}/admin/feedback?token=${ADMIN_TOKEN}"
echo " 4. 安全加固提醒："
echo "    - 请在云厂商防火墙放行 TCP 80 / 443（以及 frp 所需的 7000）"
echo "    - 可在云防火墙关闭公网 TCP 4533 与 4534，所有流量统一走 443 HTTPS！"
echo "============================================================"
