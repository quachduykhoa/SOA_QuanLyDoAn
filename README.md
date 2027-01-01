# Hệ thống Quản lý Đề tài Nghiên cứu khoa học — Trường Đại học Quy Nhơn (QNU)

Hệ thống web quản lý toàn bộ vòng đời đề tài Nghiên cứu khoa học (NCKH) cấp trường cho 12 Khoa thuộc Trường Đại học Quy Nhơn, xây dựng theo kiến trúc **SOA Microservices (Java 21 / Spring Boot 3.3.4)** và giao diện **Flutter Web MVVM**.

---

## 1. Phạm vi bài toán

- Quản lý tập trung đề tài NCKH theo từng **Đợt NCKH** trên quy mô toàn trường (nhiều khoa).
- Hỗ trợ các nghiệp vụ chính: mở đợt NCKH theo thời gian bắt đầu – kết thúc, đề xuất và kiểm tra trùng lặp đề tài, lập nhóm sinh viên (chủ nhiệm & thành viên), nộp hồ sơ theo biểu mẫu, thành lập hội đồng xét duyệt đề cương & hội đồng nghiệm thu, chấm điểm độc lập có kiểm tra xung đột lợi ích (COI), theo dõi tiến độ Kanban, trao đổi nhóm realtime (WebSocket), thông báo và thống kê.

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
                        | Rate Limit | Token Revoke   |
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
| **Shared Security & Utils** | `backend/soa-security-common/` | Thư viện chung cho các service Java: `GatewayTrustFilter`, `FeignHmacSignerAutoConfiguration`, `ApiResponse`, `GlobalExceptionHandler`, `FeignGlobalExceptionHandler`, `TopicAuthUtils`, `AuthHeaderUtils`, `TextNormalizer`. |
| **API Gateway** | `backend/api-gateway/` | Cổng vào duy nhất (port `5001`, nội bộ `8080`), định tuyến tới 11 service, xác thực JWT qua JWKS, phân quyền RBAC, giới hạn tần suất (Redis) và ký HMAC chuyển tiếp. |

### 3.2. Danh sách 11 Microservices nghiệp vụ

| Service | Port nội bộ | Database | Nhiệm vụ chính |
| :--- | :---: | :--- | :--- |
| `auth-service` | `8084` | `auth_db` | Đăng nhập, đăng ký, phát JWT RS256 & JWKS (`/.well-known/jwks.json`), Refresh Token Rotation, OTP quên mật khẩu, quản trị tài khoản. |
| `user-service` | `8081` | `user_db` | Quản lý danh mục 12 Khoa, Lớp, Sinh viên và Giảng viên. |
| `detai-service` | `8082` | `detai_db` | Quản lý Đợt NCKH, vòng đời Đề tài, đăng ký thành viên và kiểm tra trùng lặp đề tài. |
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
| Redis 7 | `soa-redis` | `127.0.0.1:6379` | Lưu danh sách thu hồi token (blacklist), phiên MFA 2FA, rate limit, cache thống kê và vé WebSocket. |
| RabbitMQ 3.13 | `soa-rabbitmq` | `127.0.0.1:5672` / `15672` | Hàng đợi sự kiện bất đồng bộ và giao diện quản trị (`guest` / `guest`). |
| Prometheus 2.54 | `soa-prometheus` | `127.0.0.1:9092` | Thu thập metrics `/actuator/prometheus` từ 12 microservice và plugin Prometheus của RabbitMQ mỗi 10 giây. |
| Grafana 11.2 | `soa-grafana` | `127.0.0.1:3002` | Dashboard giám sát trạng thái 12 service, lưu lượng & độ trễ từng API, CPU/JVM Heap, RabbitMQ và 3 luật cảnh báo tự động (Service DOWN, lỗi 5xx, Heap > 85%). |

---

## 4. Cơ chế bảo mật và kỹ thuật sử dụng

Các cơ chế bảo mật trong dự án sử dụng trực tiếp thư viện/framework chuẩn:

- **Xác thực RS256 + JWKS (mô hình SSO OAuth2/OIDC):**
  - `auth-service` dùng **Nimbus JOSE+JWT** (`spring-security-oauth2-jose`) để ký Access Token bằng khóa riêng RSA-2048 (`RS256`) và công bố khóa công khai tại `GET /api/v1/auth/.well-known/jwks.json`.
  - `api-gateway` dùng **Spring Security WebFlux + OAuth2 Resource Server** tải khóa từ `SSO_JWKS_URI`, xác minh chữ ký JWT và kiểm tra phân quyền theo vai trò (`ROLE_*`) trước khi chuyển tiếp request. Khi cần nối SSO của trường (Microsoft Entra ID / Keycloak), chỉ cần đổi biến môi trường `SSO_JWKS_URI`.
- **Quản lý phiên đăng nhập:**
  - Refresh Token được xoay vòng (rotation) và lưu trong `HttpOnly Cookie` (`SameSite=None; Secure` trên HTTPS, `Lax` trên local). Flutter tự động gọi `POST /api/v1/auth/refresh` khi access token hết hạn.
  - **Thu hồi token qua Redis:** Khi người dùng đăng xuất, đổi mật khẩu hoặc bị khóa tài khoản, `auth-service` ghi cờ thu hồi lên Redis (`qnu:revoked:user:<user>`) để `api-gateway` từ chối ngay các token cũ (`401`).
  - Khóa tạm khi nhập sai mật khẩu nhiều lần; tài khoản do `ADMIN` cấp mặc định bật cờ `mustChangePassword` buộc đổi mật khẩu ở lần đăng nhập đầu tiên.
  - **Quên mật khẩu qua OTP Gmail:** `POST /api/v1/auth/quen-mat-khau` sinh mã OTP 6 số (hiệu lực 5 phút, lưu băm SHA-256, giới hạn tối đa 5 lần nhập sai) và gửi qua SMTP.
  - **Xác thực 2 lớp (2FA TOTP — RFC 6238):** Dùng thư viện `dev.samstevens.totp` tạo khóa bí mật và mã QR PNG để liên kết với Google / Microsoft Authenticator (`POST /api/v1/auth/2fa/setup`, `/enable`, `/disable`), hỗ trợ cho mọi tài khoản và khuyến nghị bật cho `ADMIN`, `QUAN_LY`. Tài khoản đã bật 2FA sau khi nhập đúng mật khẩu sẽ nhận `mfaToken` ngắn hạn trên Redis (TTL 3 phút) và chưa được cấp JWT cho đến khi xác minh mã 6 số tại `POST /api/v1/auth/verify-2fa`.
- **Bảo mật liên dịch vụ (Gateway -> Microservice):**
  - `GatewayContextFilter` xóa mọi header `X-Auth-*` / `X-Gateway-*` do client tự gửi lên, gắn lại thông tin người dùng từ JWT đã xác thực và ký **HMAC-SHA256** kèm timestamp.
  - `GatewayTrustFilter` trong `soa-security-common` kiểm tra chữ ký HMAC ở đầu mỗi microservice để chặn truy cập trực tiếp bỏ qua Gateway.
- **Kiểm tra dữ liệu, file và tính toàn vẹn:**
  - **Jakarta Bean Validation (`@Valid`)** kiểm tra dữ liệu đầu vào tại `auth-service` và `grading-service`.
  - **Apache Tika (`tika-core`)** kiểm tra nội dung nhị phân thật của file tải lên (chặn file giả đuôi `.pdf`/`.docx`).
  - **Apache Commons CSV** xuất bảng thống kê có xử lý chống Formula Injection (`=`, `+`, `-`, `@`).
  - **Redis One-Time Ticket (TTL 30 giây, `getAndDelete`)** cho bắt tay WebSocket STOMP tại `chat-service`, không truyền JWT lên URL.

---

## 5. Phân quyền 4 vai trò và vòng đời đề tài NCKH

| Vai trò | Phạm vi quyền | Giới hạn |
| :--- | :--- | :--- |
| `ADMIN` | Quản trị tài khoản (cấp mới, reset mật khẩu tạm, khóa/mở, đổi vai trò), quản lý danh mục Khoa/Lớp/GV/SV, đồng bộ lại chỉ mục tìm kiếm văn bản. | Không đề xuất, không duyệt đề tài và không chấm điểm. |
| `QUAN_LY` | Phòng QLKH & HTQT quản lý toàn trường (12 Khoa): mở/đóng Đợt NCKH, thành lập Hội đồng, gán GV và đề tài vào Hội đồng, duyệt/nghiệm thu/gia hạn đề tài, xem thống kê và xuất CSV. | Không tự chấm điểm thay giảng viên hội đồng, không cấp/xóa tài khoản. |
| `GIANG_VIEN` | Đề xuất và hướng dẫn đề tài (tối đa 2 đề tài SV/đợt), duyệt sinh viên vào nhóm, chấm điểm hội đồng được phân công, theo dõi Kanban/Chat/Tài liệu. | Không được chấm đề tài do chính mình hướng dẫn (COI). |
| `SINH_VIEN` | Đề xuất đề tài hoặc đăng ký tham gia nhóm, nộp hồ sơ thuyết minh/báo cáo, cập nhật Kanban và trao đổi nhóm. | Không xem danh sách toàn bộ sinh viên, không duyệt đề tài, không chấm điểm. |

**Phân công hội đồng.** Mỗi giảng viên nhận tối đa **4 mã đề tài khác nhau trong một đợt**, tính chung tất cả hội đồng. Một mã ở cả vòng đề cương và nghiệm thu chỉ tính một lần. Hệ thống kiểm tra hạn mức khi thêm giảng viên và khi gán đề tài. Nếu dữ liệu cũ vượt hạn mức, mục **Hội đồng tham gia** ưu tiên hiển thị 4 mã từ các hội đồng có ngày họp mới nhất. Mục **Điểm** vẫn giữ đủ danh sách cần chấm và lịch sử.

Vòng đời một đề tài NCKH trong hệ thống:
1. `QUAN_LY` mở **Đợt NCKH** với ngày bắt đầu và ngày kết thúc.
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
├── infra/monitoring/             # Cấu hình Prometheus, Dashboard & Alerting Grafana
├── docker-compose.yml            # 18 container (Flutter Web, 12 Java, MySQL, Redis, RabbitMQ, Prometheus, Grafana)
├── init.sql                      # Schema 11 DB và dữ liệu khởi tạo
├── .env.example                  # Mẫu biến môi trường
├── pom.xml                       # Root Maven descriptor
└── README.md
```

---

## 7. Cài đặt, khởi chạy và kiểm thử

### Chạy bằng Docker Desktop

Mở Docker Desktop ở chế độ Linux containers. Tại thư mục chứa `docker-compose.yml`, chạy lệnh sau lần đầu hoặc sau khi thay đổi mã nguồn.

```bash
docker compose up -d --build
```

Mở [http://localhost:4202](http://localhost:4202). Lần đầu cần Internet để Docker tải Flutter SDK, Maven và các thư viện. Compose tự biên dịch Flutter Web và 12 dịch vụ Java. Máy chạy ứng dụng chỉ cần Docker Compose có BuildKit.

Các container dùng `restart: always`. Sau lần thiết lập đầu tiên, chỉ cần mở Docker Desktop là toàn bộ ứng dụng tự chạy. Dùng `docker compose ps` để xem trạng thái. Lệnh `docker compose stop` dừng ứng dụng đến lần khởi động Docker tiếp theo. Để tắt tự khởi động và vẫn giữ các volume dữ liệu, chạy `docker compose down`. Khi cần dùng lại, chạy `docker compose up -d`.

Nginx trong container `frontend-flutter` phục vụ giao diện và chuyển tiếp `/api/` cùng `/ws/chat` đến `api-gateway:8080`. Gateway vẫn truy cập trực tiếp được qua cổng `5001`.

**Giám sát hệ thống (Prometheus & Grafana):** Truy cập trực tiếp Dashboard tại [http://localhost:3002](http://localhost:3002) (hoặc bấm nút **Giám sát hệ thống** trong tab *Tài khoản* của `ADMIN`). Chế độ Viewer cho phép xem biểu đồ trực tiếp không cần đăng nhập; đăng nhập `admin` / `admin` khi cần chỉnh sửa Dashboard hoặc quy tắc cảnh báo.

### Biến môi trường (`.env.example`)

| Biến | Mặc định | Ghi chú |
| :--- | :--- | :--- |
| `LOCAL_FE_PORT` | `4202` | Cổng Flutter Web trên máy. |
| `MYSQL_HOST_PORT` | `3307` | Cổng MySQL ánh xạ ra máy host. |
| `INTERNAL_GATEWAY_SECRET` | `QNU_NCKH_Internal_ZeroTrust_HMAC_2026` | Khóa chung ký HMAC giữa Gateway và 11 service. |
| `COOKIE_SECURE` | `false` | Đổi thành `true` khi chạy HTTPS. |
| `JWT_PRIVATE_KEY_PEM` / `JWT_PUBLIC_KEY_PEM` | *(trống)* | Cặp khóa RSA-2048 cố định (để trống sẽ tự sinh khóa động khi khởi động). |
| `GEMINI_API_KEY` | *(trống)* | Tùy chọn cho `ai-service`; để trống sẽ dùng thuật toán vector cục bộ. |
| `SPRING_MAIL_*` | *(trống)* | Tùy chọn cấu hình SMTP gửi email OTP quên mật khẩu. |

### Chạy riêng bộ kiểm thử
- Backend với JDK 21 và Maven 3.9+ chạy `mvn -f backend/pom.xml -B test`.
- Frontend Flutter: `cd frontend-flutter && flutter analyze && flutter test`
