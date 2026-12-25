# Triển khai Cloudflare Pages (FE) + Cloudflare Tunnel (API)

Kiến trúc:
- **Frontend (24/7 trên Cloudflare Pages):** `https://qnu-nckh.pages.dev`
- **Backend API (Tunnel từ máy local):** `https://api-nckh.socialdemo.dev` -> `http://localhost:5001`

## 1. Cấu hình Tunnel lần đầu (máy mới)
```bash
cloudflared tunnel login
cloudflared tunnel create qnu-nckh
cloudflared tunnel route dns -f qnu-nckh api-nckh.socialdemo.dev
```
Copy `infra/cloudflared/config.example.yml` thành `infra/cloudflared/config.yml` và điền `<TUNNEL_ID>`, `<YOUR_USER>`.
File `config.yml` đã được thêm vào `.gitignore`.

## 2. Đăng nhập & đẩy Frontend lên Cloudflare Pages (lần đầu hoặc khi sửa FE)
```bash
npx wrangler login
./start-server.sh --deploy-fe
```

## 3. Chạy hàng ngày (1 click)
```bash
./start-server.sh            # Khởi động Backend Docker + Cloudflare Tunnel API
./start-server.sh --local    # Chỉ chạy local (Backend Docker + FE http://localhost:4202)
./start-server.sh --stop     # Dừng các container Backend
```
