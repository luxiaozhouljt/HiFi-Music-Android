#!/usr/bin/env bash
# ==============================================================================
# 星弦 (XingXian) — 云服务器 (Linux VPS) 一键转发部署脚本
# 架构：手机(星弦) -> 云服务器(frps [+ 可选 Caddy HTTPS]) -> 家里电脑(frpc + Navidrome)
# 适用：Ubuntu / Debian / CentOS / Rocky / AlmaLinux (x86_64 & arm64)
# ==============================================================================
set -euo pipefail

FRP_VERSION="0.72.1"
INSTALL_DIR="/opt/xingxian-frp"
FRP_PORT="7000"
MUSIC_PORT="4533"
DOMAIN=""
TOKEN=""
MIRROR=""

print_usage() {
  cat <<'EOF'
用法:
  sudo bash vps-oneclick.sh [选项]

可选参数:
  --domain <域名>        绑定域名并自动配置 Caddy HTTPS (如 music.example.com)
  --frp-port <端口>      FRP 隧道监听端口 (默认: 7000)
  --music-port <端口>    无域名模式对外暴露的音乐端口 (默认: 4533)
  --token <密钥>         自定义通信密钥 (留空则自动生成 32 位强随机密钥)
  --mirror <前缀>        GitHub 下载加速前缀 (国内服务器建议如 https://gh-proxy.com/)
EOF
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --domain) DOMAIN="${2:-}"; shift 2 ;;
    --frp-port) FRP_PORT="${2:-7000}"; shift 2 ;;
    --music-port) MUSIC_PORT="${2:-4533}"; shift 2 ;;
    --token) TOKEN="${2:-}"; shift 2 ;;
    --mirror) MIRROR="${2:-}"; shift 2 ;;
    -h|--help) print_usage; exit 0 ;;
    *) echo "未知参数: $1"; print_usage; exit 1 ;;
  esac
done

if [[ $EUID -ne 0 ]]; then
  echo "[错误] 请使用 root 或 sudo 运行此脚本。"
  exit 1
fi

ARCH="$(uname -m)"
case "$ARCH" in
  x86_64|amd64) FRP_ARCH="amd64" ;;
  aarch64|arm64) FRP_ARCH="arm64" ;;
  *) echo "[错误] 暂不支持架构: $ARCH"; exit 1 ;;
esac

if [[ -z "$TOKEN" ]]; then
  if command -v openssl >/dev/null 2>&1; then
    TOKEN="$(openssl rand -hex 16)"
  else
    TOKEN="$(tr -dc 'A-Za-z0-9' </dev/urandom | head -c 32)"
  fi
fi

# 兼容带或不带尾部斜杠的 mirror 前缀
if [[ -n "$MIRROR" && "${MIRROR: -1}" != "/" ]]; then
  MIRROR="${MIRROR}/"
fi

FRP_TAR="frp_${FRP_VERSION}_linux_${FRP_ARCH}.tar.gz"
DOWNLOAD_URL="${MIRROR}https://github.com/fatedier/frp/releases/download/v${FRP_VERSION}/${FRP_TAR}"

echo "============================================================"
echo "  星弦远程转发服务端 — 一键部署 (FRP v${FRP_VERSION})"
echo "============================================================"
echo "安装目录   : ${INSTALL_DIR}"
echo "FRP 端口   : ${FRP_PORT}"
if [[ -n "$DOMAIN" ]]; then
  echo "访问模式   : HTTPS 域名 (https://${DOMAIN}) -> 本地 127.0.0.1:${MUSIC_PORT}"
else
  echo "访问模式   : 直连公网 IP (http://<公网IP>:${MUSIC_PORT})"
fi
echo ""

mkdir -p "${INSTALL_DIR}"
TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT

echo "[1/4] 下载 frps (${FRP_ARCH})..."
curl -fL --retry 3 --connect-timeout 15 -o "${TMP_DIR}/${FRP_TAR}" "${DOWNLOAD_URL}"
tar -xzf "${TMP_DIR}/${FRP_TAR}" -C "${TMP_DIR}"
cp "${TMP_DIR}/frp_${FRP_VERSION}_linux_${FRP_ARCH}/frps" "${INSTALL_DIR}/frps"
chmod +x "${INSTALL_DIR}/frps"

echo "[2/4] 写入 ${INSTALL_DIR}/frps.toml..."
cat > "${INSTALL_DIR}/frps.toml" <<EOF
bindAddr = "0.0.0.0"
bindPort = ${FRP_PORT}

[auth]
method = "token"
token = "${TOKEN}"

[transport]
maxPoolCount = 16
heartbeatTimeout = 90
EOF

echo "[3/4] 配置 systemd 开机自启服务 (xingxian-frps)..."
cat > /etc/systemd/system/xingxian-frps.service <<EOF
[Unit]
Description=XingXian FRP Relay Server
After=network-online.target
Wants=network-online.target

[Service]
Type=simple
ExecStart=${INSTALL_DIR}/frps -c ${INSTALL_DIR}/frps.toml
Restart=always
RestartSec=3
LimitNOFILE=65536

[Install]
WantedBy=multi-user.target
EOF

systemctl daemon-reload
systemctl enable --now xingxian-frps.service

# 如指定域名则自动安装并配置 Caddy 自动申请 Let's Encrypt HTTPS 证书
if [[ -n "$DOMAIN" ]]; then
  echo "[3.5/4] 配置 Caddy 自动 HTTPS (${DOMAIN})..."
  if ! command -v caddy >/dev/null 2>&1; then
    if command -v apt-get >/dev/null 2>&1; then
      apt-get update -qq
      apt-get install -y -qq debian-keyring debian-archive-keyring apt-transport-https curl gnupg
      curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/gpg.key' | gpg --dearmor -o /usr/share/keyrings/caddy-stable-archive-keyring.gpg
      curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/debian.deb.txt' > /etc/apt/sources.list.d/caddy-stable.list
      apt-get update -qq && apt-get install -y -qq caddy
    elif command -v dnf >/dev/null 2>&1; then
      dnf install -y 'dnf-command(copr)' && dnf copr enable -y @caddy/caddy && dnf install -y caddy
    else
      echo "[警告] 未能自动识别包管理器安装 Caddy，请手动反代 ${DOMAIN} -> 127.0.0.1:${MUSIC_PORT}"
    fi
  fi

  if command -v caddy >/dev/null 2>&1; then
    cat > /etc/caddy/Caddyfile <<EOF
${DOMAIN} {
    reverse_proxy 127.0.0.1:${MUSIC_PORT}
}
EOF
    systemctl enable --now caddy
    systemctl reload caddy || systemctl restart caddy
  fi
fi

echo "[4/4] 放行系统防火墙端口..."
if command -v ufw >/dev/null 2>&1 && ufw status | grep -qi "active"; then
  ufw allow "${FRP_PORT}/tcp" >/dev/null 2>&1 || true
  if [[ -n "$DOMAIN" ]]; then
    ufw allow 80/tcp >/dev/null 2>&1 || true
    ufw allow 443/tcp >/dev/null 2>&1 || true
  else
    ufw allow "${MUSIC_PORT}/tcp" >/dev/null 2>&1 || true
  fi
elif command -v firewall-cmd >/dev/null 2>&1 && systemctl is-active --quiet firewalld; then
  firewall-cmd --permanent --add-port="${FRP_PORT}/tcp" >/dev/null 2>&1 || true
  if [[ -n "$DOMAIN" ]]; then
    firewall-cmd --permanent --add-service=http >/dev/null 2>&1 || true
    firewall-cmd --permanent --add-service=https >/dev/null 2>&1 || true
  else
    firewall-cmd --permanent --add-port="${MUSIC_PORT}/tcp" >/dev/null 2>&1 || true
  fi
  firewall-cmd --reload >/dev/null 2>&1 || true
fi

PUBLIC_IP="$(curl -4 -fsS --connect-timeout 5 https://api.ipify.org 2>/dev/null || curl -4 -fsS --connect-timeout 5 https://ifconfig.me 2>/dev/null || echo '<你的云服务器公网IP>')"

echo ""
echo "============================================================"
echo "  部署成功！请务必在云厂商控制台【安全组/防火墙】放行以下 TCP 端口："
if [[ -n "$DOMAIN" ]]; then
  echo "  - ${FRP_PORT} (FRP 隧道)"
  echo "  - 80 与 443 (HTTPS 自动证书与播放入口)"
  APP_URL="https://${DOMAIN}"
else
  echo "  - ${FRP_PORT} (FRP 隧道)"
  echo "  - ${MUSIC_PORT} (星弦 App 播放入口)"
  APP_URL="http://${PUBLIC_IP}:${MUSIC_PORT}"
fi
echo "============================================================"
echo "服务器公网 IP : ${PUBLIC_IP}"
echo "FRP 端口      : ${FRP_PORT}"
echo "通信 Token    : ${TOKEN}"
echo "星弦填入地址  : ${APP_URL}"
echo ""
echo "接下来，在存有本地音乐的 Windows 电脑上打开 PowerShell，直接复制运行下面这行命令："
echo ""
if [[ -n "$MIRROR" ]]; then
  echo "irm '${MIRROR}https://raw.githubusercontent.com/luxiaozhouljt/HiFi-Music-Android/main/deploy/pc-windows-oneclick.ps1' | iex; Install-XingXianPC -VpsHost '${PUBLIC_IP}' -Token '${TOKEN}' -VpsPort ${FRP_PORT} -RemoteMusicPort ${MUSIC_PORT} -MirrorPrefix '${MIRROR}'"
else
  echo "irm 'https://raw.githubusercontent.com/luxiaozhouljt/HiFi-Music-Android/main/deploy/pc-windows-oneclick.ps1' | iex; Install-XingXianPC -VpsHost '${PUBLIC_IP}' -Token '${TOKEN}' -VpsPort ${FRP_PORT} -RemoteMusicPort ${MUSIC_PORT}"
fi
echo ""
echo "查看服务端运行状态: systemctl status xingxian-frps"
echo "============================================================"
