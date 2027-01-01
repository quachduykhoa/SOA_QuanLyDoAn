#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
CLOUDFLARED_BIN="${CLOUDFLARED_BIN:-$(command -v cloudflared || echo "$HOME/.local/bin/cloudflared")}"
TUNNEL_CONFIG="$ROOT_DIR/infra/cloudflared/config.yml"

if [ -f "$ROOT_DIR/.env" ]; then
  set -a
  source "$ROOT_DIR/.env"
  set +a
fi

TUNNEL_NAME="${CLOUDFLARE_TUNNEL_NAME:-qnu-nckh}"
PAGES_PROJECT="${CLOUDFLARE_PAGES_PROJECT:-qnu-nckh}"
API_URL="${CLOUDFLARE_API_URL:-https://api-nckh.socialdemo.dev/api/v1}"
LOCAL_FE_PORT="${LOCAL_FE_PORT:-4202}"

if command -v docker >/dev/null 2>&1 && docker compose version >/dev/null 2>&1; then
  COMPOSE=(docker compose)
elif command -v podman-compose >/dev/null 2>&1; then
  COMPOSE=(podman-compose)
else
  echo "Lỗi: Không tìm thấy docker compose hoặc podman-compose." >&2
  exit 1
fi

MODE="tunnel"
for arg in "$@"; do
  case "$arg" in
    --local) MODE="local" ;;
    --deploy-fe) MODE="deploy-fe" ;;
    --stop) MODE="stop" ;;
    -h|--help)
      echo "Cách dùng: ./start-server.sh [--local | --deploy-fe | --stop]"
      echo "  (mặc định)   Chạy Docker Compose và Cloudflare Tunnel API"
      echo "  --local      Chạy Backend + Frontend cục bộ (http://localhost:${LOCAL_FE_PORT})"
      echo "  --deploy-fe  Build Flutter Web với ${API_URL} và đẩy lên Cloudflare Pages (${PAGES_PROJECT})"
      echo "  --stop       Dừng toàn bộ container của dự án"
      exit 0
      ;;
    *)
      echo "Tùy chọn không hợp lệ: $arg (xem --help)" >&2
      exit 1
      ;;
  esac
done

if [ "$MODE" = "stop" ]; then
  echo "Đang dừng toàn bộ container của dự án..."
  (cd "$ROOT_DIR" && "${COMPOSE[@]}" stop)
  exit 0
fi

if [ "$MODE" = "deploy-fe" ]; then
  echo "[1/2] Build Flutter Web với API_BASE_URL=${API_URL}..."
  (cd "$ROOT_DIR/frontend-flutter" && flutter build web --release --dart-define="API_BASE_URL=${API_URL}")
  echo "[2/2] Deploy lên Cloudflare Pages (${PAGES_PROJECT})..."
  (cd "$ROOT_DIR/frontend-flutter" && npx --yes wrangler pages deploy build/web --project-name="$PAGES_PROJECT")
  echo "Hoàn tất: https://${PAGES_PROJECT}.pages.dev"
  exit 0
fi

echo "Khởi động Flutter Web và các dịch vụ bằng Docker Compose..."
(cd "$ROOT_DIR" && "${COMPOSE[@]}" up -d)

echo "Đang chờ API Gateway (http://localhost:5001)..."
GW_READY=false
for _ in $(seq 1 90); do
  if curl -sf "http://localhost:5001/api/v1/auth/.well-known/jwks.json" >/dev/null 2>&1; then
    GW_READY=true
    break
  fi
  sleep 2
done
if [ "$GW_READY" = true ]; then
  echo "API Gateway đã sẵn sàng."
else
  echo "Cảnh báo: API Gateway chưa phản hồi sau 180s (có thể vẫn đang khởi động)." >&2
fi

if [ "$MODE" = "local" ]; then
  echo "Flutter Web chạy trong Docker tại http://localhost:${LOCAL_FE_PORT}"
  echo "Dùng './start-server.sh --stop' để dừng các container."
  exit 0
fi

if [ ! -x "$CLOUDFLARED_BIN" ] || [ ! -f "$TUNNEL_CONFIG" ]; then
  echo "Lỗi: Thiếu cloudflared ($CLOUDFLARED_BIN) hoặc $TUNNEL_CONFIG." >&2
  echo "Copy infra/cloudflared/config.example.yml thành config.yml hoặc chạy './start-server.sh --local'." >&2
  exit 1
fi

echo "Khởi động Cloudflare Tunnel (${TUNNEL_NAME})..."
echo ""
echo "=================================================="
echo " QNU NCKH đang chạy:"
echo "  - Frontend : https://${PAGES_PROJECT}.pages.dev"
echo "  - API GW   : ${API_URL}"
echo "  - Local GW : http://localhost:5001/api/v1"
echo " Nhấn Ctrl+C để tắt Tunnel (container vẫn chạy)."
echo "=================================================="
exec "$CLOUDFLARED_BIN" tunnel --config "$TUNNEL_CONFIG" run "$TUNNEL_NAME"
