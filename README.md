# Hệ thống Quản lý Đề tài Nghiên cứu khoa học — Trường Đại học Quy Nhơn (QNU)

Hệ thống web quản lý toàn bộ vòng đời đề tài Nghiên cứu khoa học (NCKH) cấp trường cho 12 Khoa thuộc Trường Đại học Quy Nhơn, xây dựng theo kiến trúc **SOA Microservices (Java 21 / Spring Boot 3.3.4)** và giao diện **Flutter Web MVVM**.

---

## 1. Phạm vi bài toán và dữ liệu thực tế

- Quản lý tập trung đề tài NCKH theo từng **Đợt NCKH** trên quy mô toàn trường (**12 Khoa QNU**).
- Hỗ trợ các nghiệp vụ chính: mở đợt NCKH theo mốc thời gian, đề xuất và kiểm tra trùng lặp đề tài, lập nhóm sinh viên (chủ nhiệm & thành viên), nộp hồ sơ theo biểu mẫu chuẩn QNU, thành lập hội đồng xét duyệt đề cương & hội đồng nghiệm thu, chấm điểm độc lập có kiểm tra xung đột lợi ích (COI), theo dõi tiến độ Kanban, trao đổi nhóm, thông báo, thống kê và kiểm toán thao tác.
- Dữ liệu khởi tạo trong `init.sql`: **12 khoa**, **601 giảng viên**, **697 đề tài**, **9 tài liệu đính kèm** và **5 biểu mẫu `.docx`/`.pdf`** lấy từ nguồn công khai của Trường ĐH Quy Nhơn (`qnu.edu.vn`, `csdlkh.qnu.edu.vn`, `pkhcn-dmst.qnu.edu.vn`); cùng **154 sinh viên mẫu** mô phỏng danh sách sinh viên đa khoa phục vụ kiểm thử nghiệp vụ (trùng họ tên, phân quyền, đăng ký đề tài).

---

## 2. Kiến trúc tổng thể

```text
                        +-----------------------------+
                        |   Flutter Web MVVM (:4202)  |
                        +--------------+--------------+
                                       | HTTP / WebSocket (STOMP)
                                       v
                        +-----------------------------+
                        |     API Gateway (:5001)     |
                        | Spring Security OAuth2 JWKS |
                        | Rate Limit | Single Session |
                        | Strip Header | HMAC-SHA256  |
                        +--------------+--------------+
                                       | X-Auth-* + X-Gateway-Signature
         +-----------------------------+-----------------------------+
         |                             |                             |
         v                             v                             v
  +--------------+            +----------------+            +----------------+
  | 11 Services  |<--Feign--->|   MySQL 8.0    |            |    Redis 7     |
  | (8081..8091) |            | (11 DB riêng)  |            | Session, Cache |
  +------+-------+            +----------------+            | RateLimit, WS  |
         |                                                  +----------------+
         | AMQP Event
         v
  +--------------+
  | RabbitMQ 3.13|  ---> notification-service
  +--------------+
```

Nguyên tắc thiết kế SOA áp dụng trong dự án:
- **Database-per-Service:** Mỗi microservice có database MySQL và tài khoản DB riêng trong `init.sql`, không truy vấn chéo bảng của service khác.
- **Giao tiếp đồng bộ:** Dùng **OpenFeign** kèm interceptor tự động ký HMAC nội bộ (`soa-security-common`) khi cần tra cứu dữ liệu liên dịch vụ.
- **Giao tiếp bất đồng bộ:** Dùng **RabbitMQ** để gửi sự kiện thông báo từ `detai-service` sang `notification-service` (có cơ chế dự phòng HTTP khi broker tạm gián đoạn).

---

## 3. Các thành phần trong hệ thống

### 3.1. Frontend và thư viện dùng chung

| Thành phần | Đường dẫn | Vai trò |
| :--- | :--- | :--- |
| **Flutter Web MVVM** | `frontend-flutter/` | Giao diện người dùng (port `4202`), tổ chức theo 4 lớp `models/`, `data/`, `viewmodels/`, `views/`. |
| **Shared Security & Utils** | `backend/soa-security-common/` | Thư viện chung cho các service Java: `GatewayTrustFilter` (kiểm tra HMAC nội bộ), `FeignHmacSignerAutoConfiguration` (ký Feign), `AuthHeaderUtils`, `TextNormalizer`. |
| **API Gateway** | `backend/api-gateway/` | Cổng vào duy nhất (port `5001`, nội bộ `8080`), định tuyến tới 11 service, xác thực JWT qua JWKS, phân quyền RBAC, giới hạn tần suất (Redis) và ký HMAC chuyển tiếp. |

### 3.2. Danh sách 11 Microservices nghiệp vụ

| Service | Port nội bộ | Database | Nhiệm vụ chính |
| :--- | :---: | :--- | :--- |
| `auth-service` | `8084` | `auth_db` | Đăng nhập, đăng ký, phát JWT RS256 & JWKS (`/.well-known/jwks.json`), Refresh Token Rotation, OTP quên mật khẩu, quản trị tài khoản. |
| `user-service` | `8081` | `user_db` | Quản lý danh mục 12 Khoa, Lớp, Sinh viên và Giảng viên. |
| `detai-service` | `8082` | `detai_db` | Quản lý Đợt NCKH, vòng đời Đề tài, đăng ký thành viên, kiểm tra trùng lặp đề tài, nhật ký kiểm toán SHA-256 (`audit_log`). |
| `council-service` | `8083` | `council_db` | Thành lập Hội đồng đề cương & Hội đồng nghiệm thu, phân công giảng viên và đề tài, kiểm tra xung đột lợi ích (COI). |
| `grading-service` | `8085` | `grading_db` | Nhập, sửa, xóa và tính điểm trung bình độc lập cho đề cương và nghiệm thu. |
| `analytics-service` | `8086` | `analytics_db` | Thống kê toàn trường / theo khoa (có Redis Cache), tính tỷ lệ hoàn thành, xuất báo cáo CSV. |
| `notification-service` | `8087` | `notification_db` | Nhận sự kiện từ RabbitMQ và quản lý thông báo của từng người dùng. |
| `storage-service` | `8088` | `storage_db` | Tải lên/tải xuống hồ sơ đề tài, kiểm tra định dạng file thật bằng Apache Tika, cung cấp 5 biểu mẫu chuẩn QNU. |
| `task-service` | `8089` | `task_db` | Quản lý đầu việc theo bảng Kanban và tổng hợp tiến độ theo từng thành viên. |
| `chat-service` | `8090` | `chat_db` | Phòng trao đổi nhóm theo đề tài, hỗ trợ WebSocket STOMP với vé kết nối dùng 1 lần trên Redis. |
| `ai-service` | `8091` | `ai_db` | Tìm kiếm tương đồng văn bản đề tài/tài liệu (tính cosine trên vector cục bộ; tùy chọn dùng Gemini Embedding nếu có key) và tóm tắt tin nhắn chưa đọc theo nhóm. |

### 3.3. Hạ tầng

| Dịch vụ | Container | Port host | Mục đích |
| :--- | :--- | :---: | :--- |
| MySQL 8.0 | `soa-mysql` | `127.0.0.1:3307` | Lưu trữ 11 cơ sở dữ liệu tách biệt. |
| Redis 7 | `soa-redis` | `127.0.0.1:6379` | Lưu phiên đăng nhập duy nhất, danh sách thu hồi token, rate limit, cache thống kê và vé WebSocket. |
| RabbitMQ 3.13 | `soa-rabbitmq` | `127.0.0.1:5672` / `15672` | Hàng đợi sự kiện bất đồng bộ và giao diện quản trị (`guest` / `guest`). |

---

## 4. Cơ chế bảo mật và kỹ thuật sử dụng

Các cơ chế bảo mật trong dự án sử dụng trực tiếp thư viện/framework chuẩn:

- **Xác thực RS256 + JWKS (mô hình SSO OAuth2/OIDC):**
  - `auth-service` dùng **Nimbus JOSE+JWT** (`spring-security-oauth2-jose`) để ký Access Token bằng khóa riêng RSA-2048 (`RS256`) và công bố khóa công khai tại `GET /api/v1/auth/.well-known/jwks.json`.
  - `api-gateway` dùng **Spring Security WebFlux + OAuth2 Resource Server** tải khóa từ `SSO_JWKS_URI`, xác minh chữ ký JWT và kiểm tra phân quyền theo vai trò (`ROLE_*`) trước khi chuyển tiếp request. Khi cần nối SSO của trường (Microsoft Entra ID / Keycloak), chỉ cần đổi biến môi trường `SSO_JWKS_URI`.
- **Quản lý phiên đăng nhập:**
  - Refresh Token được xoay vòng (rotation) và lưu trong `HttpOnly Cookie` (`SameSite=Strict`).
  - **Single Active Session:** Mỗi phiên đăng nhập gắn `sid` trong JWT và lưu trên Redis (`qnu:session:active:<user>`). Đăng nhập ở nơi khác sẽ thu hồi ngay phiên cũ (`401`).
  - Khóa tạm khi nhập sai mật khẩu nhiều lần; tài khoản do `ADMIN` cấp mặc định bật cờ `mustChangePassword` buộc đổi mật khẩu ở lần đăng nhập đầu tiên.
  - **Xác thực 2 lớp (2FA TOTP — RFC 6238):** Dùng thư viện `dev.samstevens.totp` tạo khóa bí mật và mã QR PNG để liên kết với Google / Microsoft Authenticator (`POST /api/v1/auth/2fa/setup`, `/enable`, `/disable`), hỗ trợ cho mọi tài khoản và khuyến nghị bật cho `ADMIN`, `QUAN_LY`. Tài khoản đã bật 2FA sau khi nhập đúng mật khẩu sẽ nhận `mfaToken` ngắn hạn trên Redis (TTL 3 phút) và chưa được cấp JWT cho đến khi xác minh mã 6 số tại `POST /api/v1/auth/verify-2fa`.
- **Bảo mật liên dịch vụ (Gateway -> Microservice):**
  - `GatewayContextFilter` xóa mọi header `X-Auth-*` / `X-Gateway-*` do client tự gửi lên, gắn lại thông tin người dùng từ JWT đã xác thực và ký **HMAC-SHA256** kèm timestamp.
  - `GatewayTrustFilter` trong `soa-security-common` kiểm tra chữ ký HMAC ở đầu mỗi microservice để chặn truy cập trực tiếp bỏ qua Gateway.
- **Kiểm tra dữ liệu, file và tính toàn vẹn:**
  - **Jakarta Bean Validation (`@Valid`)** kiểm tra dữ liệu đầu vào tại `auth-service` và `grading-service`.
  - **Apache Tika (`tika-core`)** kiểm tra nội dung nhị phân thật của file tải lên (chặn file giả đuôi `.pdf`/`.docx`).
  - **Apache Commons CSV** xuất bảng thống kê có xử lý chống Formula Injection (`=`, `+`, `-`, `@`).
  - **Redis One-Time Ticket (TTL 30 giây, `getAndDelete`)** cho bắt tay WebSocket STOMP tại `chat-service`, không truyền JWT lên URL.
  - **Audit Log SHA-256:** Bảng `audit_log` liên kết mã băm giữa bản ghi trước và sau, kiểm tra toàn vẹn qua `GET /api/v1/audit-log/verify`.
  - **HTTP Security Headers** tại Gateway: `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`, `HSTS`.

---

## 5. Phân quyền 4 vai trò và vòng đời đề tài NCKH

| Vai trò | Phạm vi quyền | Giới hạn |
| :--- | :--- | :--- |
| `ADMIN` | Quản trị tài khoản (cấp mới, reset mật khẩu tạm, khóa/mở, đổi vai trò), quản lý danh mục Khoa/Lớp/GV/SV, xem Audit Log, đồng bộ lại chỉ mục tìm kiếm văn bản. | Không đề xuất, không duyệt đề tài và không chấm điểm. |
| `QUAN_LY` | Phòng QLKH & HTQT quản lý toàn trường (12 Khoa): mở/đóng Đợt NCKH, thành lập Hội đồng, gán GV và đề tài vào Hội đồng, duyệt/nghiệm thu/gia hạn đề tài, xem thống kê và xuất CSV. | Không tự chấm điểm thay giảng viên hội đồng, không cấp/xóa tài khoản. |
| `GIANG_VIEN` | Đề xuất và hướng dẫn đề tài (tối đa 2 đề tài SV/đợt), duyệt sinh viên vào nhóm, chấm điểm hội đồng được phân công, theo dõi Kanban/Chat/Tài liệu. | Không được chấm đề tài do chính mình hướng dẫn (COI). |
| `SINH_VIEN` | Đề xuất đề tài hoặc đăng ký tham gia nhóm, nộp hồ sơ thuyết minh/báo cáo, cập nhật Kanban và trao đổi nhóm. | Không xem danh sách toàn bộ sinh viên, không duyệt đề tài, không chấm điểm. |

Vòng đời một đề tài NCKH trong hệ thống:
1. `QUAN_LY` mở **Đợt NCKH** với các mốc thời gian (đăng ký, nộp thuyết minh, chấm đề cương, thực hiện, nghiệm thu).
2. `SINH_VIEN` / `GIANG_VIEN` đề xuất đề tài (có kiểm tra trùng lặp) và lập nhóm sinh viên.
3. Nhóm nộp hồ sơ thuyết minh; `QUAN_LY` gán đề tài vào **Hội đồng đề cương**; `GIANG_VIEN` hội đồng chấm điểm và xét duyệt (`CHO_DUYET` -> `DA_DUYET` -> `DANG_THUC_HIEN`).
4. Trong quá trình thực hiện, nhóm quản lý công việc trên Kanban, trao đổi nhóm và nộp báo cáo tổng kết (`CHO_NGHIEM_THU`).
5. **Hội đồng nghiệm thu** chấm điểm bảo vệ; `QUAN_LY` xác nhận nghiệm thu (`DA_NGHIEM_THU`) và tổng hợp thống kê toàn trường.

---

## 6. Cấu trúc thư mục

```text
SOA_QuanLyDoAn/
├── backend/
│   ├── pom.xml                   # Maven parent cho 13 module con
│   ├── soa-security-common/      # Filter HMAC, ký Feign, tiện ích dùng chung
│   ├── api-gateway/              # Spring Cloud Gateway + Spring Security OAuth2
│   ├── auth-service/
│   ├── user-service/
│   ├── detai-service/
│   ├── council-service/
│   ├── grading-service/
│   ├── analytics-service/
│   ├── notification-service/
│   ├── storage-service/
│   ├── task-service/
│   ├── chat-service/
│   └── ai-service/
├── frontend-flutter/
│   ├── lib/
│   │   ├── models/               # Lớp dữ liệu JSON
│   │   ├── data/                 # ApiClient và các lớp gọi REST API
│   │   ├── viewmodels/           # AuthViewModel, DeTaiViewModel, NghiepVuViewModel
│   │   └── views/                # Giao diện theo từng phân hệ + widgets dùng chung
│   ├── assets/images/            # Logo và ảnh khuôn viên QNU
│   ├── web/                      # Cấu hình Flutter Web
│   └── test/                     # Unit test ViewModel
├── docker-compose.yml            # Cấu hình 15 container (12 Java + MySQL + Redis + RabbitMQ)
├── init.sql                      # Schema 11 DB và dữ liệu khởi tạo
├── .env.example                  # Mẫu biến môi trường
├── pom.xml                       # Root Maven descriptor
└── README.md
```

---

## 7. Cài đặt, khởi chạy và kiểm thử

### Yêu cầu môi trường
- Java 21 (JDK 21) và Maven 3.9+
- Docker Compose hoặc Podman Compose
- Flutter SDK (hỗ trợ Web) và Python 3 (phục vụ tĩnh `build/web`)

### Biến môi trường (`.env.example`)

| Biến | Mặc định | Ghi chú |
| :--- | :--- | :--- |
| `MYSQL_HOST_PORT` | `3307` | Cổng MySQL ánh xạ ra máy host. |
| `INTERNAL_GATEWAY_SECRET` | `QNU_NCKH_Internal_ZeroTrust_HMAC_2026` | Khóa chung ký HMAC giữa Gateway và 11 service. |
| `COOKIE_SECURE` | `false` | Đổi thành `true` khi chạy HTTPS. |
| `GEMINI_API_KEY` | *(trống)* | Tùy chọn cho `ai-service`; để trống sẽ dùng thuật toán vector cục bộ. |
| `SPRING_MAIL_*` | *(trống)* | Tùy chọn cấu hình SMTP gửi email OTP quên mật khẩu. |

### Các bước chạy hệ thống

```bash
# 1. Build và chạy toàn bộ 59 unit test Backend (14 module)
mvn -f backend/pom.xml -B package

# 2. Khởi chạy 15 container (MySQL, Redis, RabbitMQ, API Gateway và 11 Microservices)
docker compose up -d --build

# 3. Kiểm tra và build Flutter Web
cd frontend-flutter
flutter analyze
flutter test
flutter build web

# 4. Phục vụ giao diện Web tại cổng 4202
python3 -m http.server 4202 --directory build/web
```

### Chạy riêng bộ kiểm thử
- Backend (59 unit tests): `mvn -f backend/pom.xml -B test`
- Frontend Flutter: `cd frontend-flutter && flutter analyze && flutter test`

---

## 8. Địa chỉ truy cập và tài khoản mẫu

- **Giao diện Web (Flutter):** `http://localhost:4202`
- **API Gateway:** `http://localhost:5001`
- **JWKS Public Key:** `http://localhost:5001/api/v1/auth/.well-known/jwks.json`
- **RabbitMQ Management:** `http://localhost:15672` (`guest` / `guest`)

| Vai trò | Tên đăng nhập | Mật khẩu | Mã định danh |
| :--- | :--- | :--- | :--- |
| `ADMIN` | `admin` | `123456` | `ADMIN01` |
| `QUAN_LY` | `quanly` | `123456` | `QL01` |
| `GIANG_VIEN` | `gv_hung` | `123456` | `GV001` |
| `SINH_VIEN` | `sv_loc` | `123456` | `SV001` |
