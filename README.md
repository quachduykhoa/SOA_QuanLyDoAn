# Hệ Thống Quản Lý Đồ Án Tốt Nghiệp (Microservices - SOA)

Hệ thống quản lý đồ án tốt nghiệp xây dựng theo kiến trúc Microservices gồm **09 services Backend** (Java 21 / Spring Boot 3) và **Frontend** (Angular 17 Standalone Components), áp dụng mô hình Monorepo.

---

## 1. Kiến Trúc Tổng Quan

```mermaid
flowchart TD
    FE["Frontend (Angular 17 Standalone)\nPort: 4200"]
    GW["API Gateway (Spring Cloud Gateway)\nPort: 8080"]

    FE -->|REST API + Bearer JWT| GW

    GW -->|/api/v1/auth/**| AUTH["auth-service :8084\n(auth_db)"]
    GW -->|/api/v1/sinh-vien/**\n/api/v1/giang-vien/**| USER["user-service :8081\n(user_db)"]
    GW -->|/api/v1/de-tai/**| DETAI["detai-service :8082\n(detai_db)"]
    GW -->|/api/v1/hoi-dong/**| COUNCIL["council-service :8083\n(council_db)"]
    GW -->|/api/v1/diem/**| GRADING["grading-service :8085\n(grading_db)"]
    GW -->|/api/v1/thong-ke/**| ANALYTICS["analytics-service :8086\n(analytics_db)"]
    GW -->|/api/v1/thong-bao/**| NOTIF["notification-service :8087\n(notification_db)"]
    GW -->|/api/v1/tai-lieu/**| STORAGE["storage-service :8088\n(storage_db)"]

    DETAI -.->|OpenFeign| USER
```

* **Mô hình Database-per-Service:** Mỗi service sở hữu 1 database riêng trên MySQL 8.0 (tổng cộng 8 DB).
* **Giao tiếp ngoại vi:** Toàn bộ request từ Frontend chỉ đi qua API Gateway cổng `8080`.
* **Giao tiếp nội bộ:** `detai-service` gọi `user-service` qua OpenFeign để kiểm tra thông tin sinh viên khi đăng ký đề tài.

---

## 2. Cấu Trúc Thư Mục

```text
SOA/
├── backend/
│   ├── api-gateway/          # Port 8080 - Cổng định tuyến API, xử lý CORS
│   ├── auth-service/         # Port 8084 - Đăng nhập, cấp và kiểm tra JWT
│   ├── user-service/         # Port 8081 - Quản lý Sinh viên, Giảng viên, Khoa, Lớp
│   ├── detai-service/        # Port 8082 - Quản lý và đăng ký đề tài (có Cache)
│   ├── council-service/      # Port 8083 - Quản lý Hội đồng bảo vệ, phân công đề tài
│   ├── grading-service/      # Port 8085 - Quản lý điểm, tính ĐTB, xếp loại
│   ├── analytics-service/    # Port 8086 - Thống kê số liệu, xuất file CSV (có Cache)
│   ├── notification-service/ # Port 8087 - Gửi và quản lý thông báo
│   ├── storage-service/      # Port 8088 - Upload và tải file tài liệu, đồ án
│   └── pom.xml               # Parent POM quản lý dependency tập trung
├── frontend/                 # Client Angular 17 Standalone
│   ├── src/
│   │   ├── app/
│   │   │   ├── core/         # Interceptors (gắn JWT token), Guards, Services toàn cục
│   │   │   ├── features/     # Module theo chức năng (auth, de-tai, user, hoi-dong, cham-diem, thong-ke, tai-lieu)
│   │   │   ├── shared/       # Components và Models dùng chung
│   │   │   ├── app.ts        # Root Component (standalone: true)
│   │   │   └── app.routes.ts # Cấu hình Routing
│   │   ├── environments/     # Cấu hình API URL (trỏ về Gateway 8080)
│   │   └── main.ts           # Entry point (bootstrapApplication)
├── docker-compose.yml        # Chạy toàn bộ 9 services + MySQL 8.0
├── init.sql                  # Tạo 8 database và nạp dữ liệu mẫu
└── pom.xml                   # Root POM
```

---

## 3. Danh Sách 09 Microservices Backend

Tất cả service viết bằng **Java thuần (không dùng Lombok)**, cấu trúc chuẩn:  
`Controller -> service/interfaces/I<Name>Service -> service/<Name>Service (bỏ chữ Impl) -> Repository -> DTO -> ApiResponse<T>`.

| Service | Port | Database | Chức Năng Chính |
| :--- | :---: | :--- | :--- |
| **api-gateway** | 8080 | — | Cổng định tuyến API tập trung, xử lý CORS |
| **auth-service** | 8084 | auth_db | Đăng nhập, cấp và xác thực token JWT, mã hóa mật khẩu BCrypt |
| **user-service** | 8081 | user_db | Quản lý sinh viên, giảng viên, khoa, lớp |
| **detai-service** | 8082 | detai_db | Quản lý đề tài, sinh viên đăng ký đề tài (có Cache) |
| **council-service** | 8083 | council_db | Lập hội đồng bảo vệ, phân công đề tài cho hội đồng |
| **grading-service** | 8085 | grading_db | Nhập điểm, tính điểm trung bình, xếp loại |
| **analytics-service** | 8086 | analytics_db | Thống kê số lượng đề tài, tỷ lệ đạt, xuất CSV (có Cache) |
| **notification-service** | 8087 | notification_db | Gửi thông báo phê duyệt, nhắc hạn |
| **storage-service** | 8088 | storage_db | Upload và tải file tài liệu đồ án (.pdf, .docx, .zip) |

---

## 4. Cấu Trúc Frontend (Angular 17 Standalone)

Xây dựng theo chuẩn Angular 17 không dùng `NgModule`:
* **Standalone Component:** Toàn bộ component đều dùng `standalone: true`.
* **Khởi động (`main.ts`):** Dùng `bootstrapApplication(AppComponent, { providers: [ provideHttpClient(withInterceptors([authInterceptor])), provideRouter(routes) ] })`.
* **Cấu trúc thư mục:**
  * `core/`: Chứa `auth.interceptor.ts` (tự động gắn token vào header request và chuyển về `/login` nếu nhận mã 401), guards, services dùng chung toàn app.
  * `features/`: Chia theo từng nghiệp vụ độc lập (`auth`, `de-tai`, `user`, `hoi-dong`, `cham-diem`, `thong-ke`, `tai-lieu`), mỗi feature có component và service gọi API riêng.
  * `shared/`: Chứa model và UI component tái sử dụng (navbar, dialog, toast).
  * `environments/`: File `environment.ts` chứa `apiUrl: 'http://localhost:8080/api/v1'`.

---

## 5. Hướng Dẫn Chạy Dự Án

### Yêu Cầu Môi Trường:
* Docker & Docker Compose (hoặc JDK 21 + Maven cho Backend, Node.js 18+ cho Frontend).

### 5.1. Khởi chạy toàn bộ hệ thống bằng Docker Compose
```bash
# 1. Đóng gói mã nguồn Backend thành các file JAR
mvn clean package -DskipTests

# 2. Khởi chạy toàn bộ 10 containers (MySQL + Gateway + 8 Microservices)
docker compose up -d

# 3. Kiểm tra trạng thái các container
docker compose ps
```
- **API Gateway:** `http://localhost:8080`
- **Database MySQL:** `localhost:3307` (user: `root`, pass: `root`)

### 5.2. Khởi chạy Frontend (Angular)
```bash
cd frontend
npm install
npm start
```
- **Cổng thông tin NCKH Frontend:** `http://localhost:4200`

---

## 6. Danh Sách Tài Khoản Mẫu (Mật khẩu mặc định: `123456`)

| Vai trò | Tên đăng nhập | Email liên kết | Mã định danh | Mô tả |
| :--- | :--- | :--- | :--- | :--- |
| **Quản trị viên** | `admin` | `admin@qnu.edu.vn` | `ADMIN01` | Toàn quyền quản trị hệ thống |
| **Cán bộ Quản lý** | `quanly` | `qlkh@qnu.edu.vn` | `QL01` | Quản lý đề tài cấp khoa/trường, thành lập hội đồng |
| **Giảng viên** | `gv_hung` | `nvhung@qnu.edu.vn` | `GV001` | Hướng dẫn đề tài, ủy viên/chủ tịch hội đồng |
| **Giảng viên** | `gv_lan` | `ttlan@qnu.edu.vn` | `GV002` | Hướng dẫn đề tài, phản biện hội đồng |
| **Sinh viên** | `sv_loc` | `vodailoc@gmail.com` | `SV001` | Đăng ký đề tài, nộp báo cáo |
| **Sinh viên** | `sv_khoa` | `khoa@gmail.com` | `SV002` | Đăng ký đề tài nhóm |

---

## 7. Các API Endpoints Chính (Qua Gateway :8080)

| Chức Năng | Method | Endpoint | Service Xử Lý |
| :--- | :---: | :--- | :---: |
| Đăng nhập | `POST` | `/api/v1/auth/login` | `auth-service:8084` |
| Danh sách sinh viên | `GET` | `/api/v1/sinh-vien` | `user-service:8081` |
| Danh sách giảng viên | `GET` | `/api/v1/giang-vien` | `user-service:8081` |
| Danh sách đề tài (có Cache) | `GET` | `/api/v1/de-tai` | `detai-service:8082` |
| Tạo đề tài (xóa Cache) | `POST` | `/api/v1/de-tai` | `detai-service:8082` |
| Đăng ký đề tài | `POST` | `/api/v1/de-tai/dang-ky` | `detai-service:8082` |
| Duyệt đề tài | `PUT` | `/api/v1/de-tai/{id}/duyet` | `detai-service:8082` |
| Tạo hội đồng | `POST` | `/api/v1/hoi-dong` | `council-service:8083` |
| Phân công hội đồng | `POST` | `/api/v1/hoi-dong/phan-cong` | `council-service:8083` |
| Nhập điểm | `POST` | `/api/v1/diem` | `grading-service:8085` |
| Xem ĐTB & Xếp loại | `GET` | `/api/v1/diem/trung-binh/{maDeTai}` | `grading-service:8085` |
| Báo cáo thống kê (có Cache) | `GET` | `/api/v1/thong-ke/detai` | `analytics-service:8086` |
| Xuất thống kê CSV | `GET` | `/api/v1/thong-ke/xuat?dinhDang=excel` | `analytics-service:8086` |
| Upload tài liệu | `POST` | `/api/v1/tai-lieu/upload` | `storage-service:8088` |
| Tải tài liệu | `GET` | `/api/v1/tai-lieu/{id}/tai-ve` | `storage-service:8088` |


---

# Phiên Bản 2.0 (v2.0) — Nâng Cấp Kiến Trúc, Service Mới & Tính Năng Mới

Phiên bản **v2.0** mở rộng từ **09 services (8 DB)** lên **12 Microservices Backend (11 DB độc lập)** cùng các luồng nghiệp vụ khép kín cho quy trình **Quản lý Đề tài NCKH & Đồ án** từ lúc mở đợt đăng ký đến nghiệm thu, cộng tác nhóm realtime và hỗ trợ AI.

---

## 8. Các Microservices & Database Bổ Sung Mới (v2.0)

| Service Mới | Port | Database Mới | Bảng Chính | Chức Năng Mới |
| :--- | :---: | :--- | :--- | :--- |
| **task-service** | 8089 | `task_db` | `cong_viec`, `binh_luan_cong_viec` | Quản lý tiến độ công việc nhóm (trạng thái, người phụ trách, hạn chót, bình luận trao đổi) cho đề tài đã duyệt triển khai |
| **chat-service** | 8090 | `chat_db` | `tin_nhan`, `chat_da_doc` | Nhắn tin nhóm realtime qua WebSocket STOMP (`/ws/chat`) + REST API, lưu lịch sử & đếm tin chưa đọc |
| **ai-service** | 8091 | `ai_db` | `tom_tat_chat`, `vector_index` | Tích hợp **LangChain4j + Gemini API** (có fallback offline): tóm tắt tin nhắn chưa đọc và tìm kiếm ngữ nghĩa (Cosine Similarity) |

Ngoài 3 service mới, **các bảng/cột mới** cũng được bổ sung vào các service hiện có:
* `detai_db`: thêm bảng `dot_nghien_cuu` và cột `ma_dot`, `ly_do_tu_choi`, `trang_thai_truoc_huy`, `huy_hen_luc` trên `detai`, `rut_hen_luc` trên `dangky`.
* `council_db`: thêm cột `ma_dot` trên `hoi_dong` để đồng bộ Hội đồng với Đợt NCKH.
* `storage_db`: thêm bảng `tai_lieu_quyen_xem` và cột `loai_tai_lieu`, `che_do_xem`.
* `user_db`: bổ sung dữ liệu danh mục đầy đủ cho `khoa` (`CNTT`, `TOAN`, `KT`) và `lop` (`KTPM_K46`, `KHMT_K46`, `CNTT_K46`, `TOAN_K46`, `SPTOAN_K46`, `KT_K46`, `KETOAN_K46`).

---

## 9. Kiến Trúc Giao Tiếp Mở Rộng (v2.0)

```mermaid
flowchart TD
    FE["Frontend (Angular 17 Standalone)\nPort: 4200"]
    GW["API Gateway (Spring Cloud Gateway)\nPort: 8080 · JWT RBAC · UTF-8 Header"]

    FE -->|REST + WebSocket + Bearer JWT| GW

    GW -->|/api/v1/auth/**| AUTH["auth-service :8084 (auth_db)"]
    GW -->|/api/v1/sinhvien, giangvien, khoa, lop| USER["user-service :8081 (user_db)"]
    GW -->|/api/v1/detai/**, /dot-nckh/**| DETAI["detai-service :8082 (detai_db)"]
    GW -->|/api/v1/hoi-dong/**| COUNCIL["council-service :8083 (council_db)"]
    GW -->|/api/v1/diem/**| GRADING["grading-service :8085 (grading_db)"]
    GW -->|/api/v1/thong-ke/**| ANALYTICS["analytics-service :8086 (analytics_db)"]
    GW -->|/api/v1/thong-bao/**| NOTIF["notification-service :8087 (notification_db)"]
    GW -->|/api/v1/tai-lieu/**| STORAGE["storage-service :8088 (storage_db)"]
    GW -->|/api/v1/cong-viec/**| TASK["task-service :8089 (task_db)"]
    GW -->|/api/v1/chat/**, /ws/chat/**| CHAT["chat-service :8090 (chat_db)"]
    GW -->|/api/v1/ai/**| AI["ai-service :8091 (ai_db)"]

    DETAI -.->|OpenFeign| USER
    DETAI -.->|OpenFeign| STORAGE
    DETAI -.->|OpenFeign| COUNCIL
    DETAI -.->|OpenFeign| GRADING
    STORAGE -.->|OpenFeign| DETAI
    STORAGE -.->|OpenFeign| COUNCIL
    COUNCIL -.->|RestTemplate| DETAI
    COUNCIL -.->|RestTemplate| STORAGE
    GRADING -.->|OpenFeign| DETAI
    GRADING -.->|OpenFeign| COUNCIL
    GRADING -.->|OpenFeign| STORAGE
    TASK -.->|OpenFeign| DETAI
    CHAT -.->|OpenFeign| DETAI
    AI -.->|OpenFeign| DETAI
    AI -.->|OpenFeign| STORAGE
    AI -.->|OpenFeign| CHAT
```

---

## 10. Chi Tiết Tính Năng & Thay Đổi Mới (v2.0)

### 10.1. Tổ chức NCKH theo Đợt & 5 Mốc Thời Gian Đồng Bộ (`/dot-nckh`)
* Quản lý Đợt NCKH (`DotNghienCuu`) với 8 mốc ngày qua 5 giai đoạn liên tiếp:
  1. **Mở đăng ký & lập nhóm** (`ngayMoDangKy` → `hanDangKy`)
  2. **Nộp Bản thuyết minh** (`hanNopThuyetMinh`)
  3. **Hội đồng thẩm định & chấm Đề cương** (`tuNgayChamDeCuong` → `hanChamDeCuong`)
  4. **Thực hiện nghiên cứu & nộp Báo cáo hoàn thành** (`hanNopBaoCao`)
  5. **Hội đồng Bảo vệ & Nghiệm thu** (`tuNgayChamNghiemThu` → `hanChamNghiemThu`)
* Có công cụ tự động tính các mốc ngày theo số ngày quy định của từng giai đoạn và cho phép Quản lý mở/đóng/gia hạn đợt.
* Ràng buộc thời hạn chéo giữa `detai-service`, `storage-service`, `council-service` và `grading-service` (chặn đăng ký, nộp tài liệu, gán hội đồng hoặc chấm điểm ngoài khung thời gian quy định / khi đợt đã đóng).

### 10.2. Tách 2 Loại Hình Hội Đồng & Chấm Điểm Riêng Từng Giai Đoạn
* Phân tách rõ **Hội đồng Thu bản thuyết minh & Duyệt đề tài (`DE_CUONG`)** và **Hội đồng Thu bản hoàn thành & Nghiệm thu (`BAO_VE_CHINH_THUC`)**.
* Chặn gán đề tài chưa nộp hồ sơ tương ứng (`THUYET_MINH` / `BAO_CAO_NGHIEM_THU`) hoặc khác Đợt NCKH vào hội đồng; mỗi loại hội đồng tối đa 1 Chủ tịch, 1 Thư ký, 1 Phản biện 1, 1 Phản biện 2.
* Tính riêng **ĐTB Đề cương** (đạt `>= 5.0` mới được chấp nhận triển khai) và **ĐTB Bảo vệ** (đạt `>= 5.0` mới được nghiệm thu), không cộng gộp 2 loại điểm.
* Chỉ GVHD của đề tài, thành viên Hội đồng đúng giai đoạn hoặc Quản lý mới được nhập/sửa/xóa phiếu điểm; giao diện trang **Hội đồng** được thiết kế đóng khung tách biệt từng thành phần.

### 10.3. Quản Lý Đề Tài, Nhóm Sinh Viên & Tài Liệu Chặt Chẽ Hơn
* **Đề xuất & Đổi thông tin đề tài:** Tự động sinh mã đề tài (`DT01...`), chọn lĩnh vực và GVHD từ danh sách, tự động điền SV chủ nhiệm; hỗ trợ sửa tên/mô tả/lĩnh vực đề tài.
* **Quản lý nhóm:** Mỗi sinh viên chỉ được tham gia tối đa 1 đề tài chưa hoàn thành; hỗ trợ xin tham gia nhóm, tìm & duyệt/từ chối thành viên, phân công SV đại diện, và kick thành viên.
* **Hủy & Rút có hẹn giờ hoàn tác:** Đề tài `CHO_DUYET` được hủy ngay lập tức (và có thể xóa vĩnh viễn khi `DA_HUY` / `TU_CHOI`); đề tài đã duyệt chuyển `CHO_HUY` 24h (cho phép bỏ hủy); thành viên rút khỏi nhóm chờ 3h (cho phép bỏ rút).
* **Tài liệu & Phân quyền xem:** Hỗ trợ `CHI_MINH_TOI`, `CHI_DINH`, `CONG_KHAI`; cho phép xóa tài liệu của đề tài bị từ chối/đã hủy.
* **Giao diện Đề tài & Người dùng:** Lọc đề tài theo phạm vi (`Tất cả`, `Đề tài của tôi`, `Đề tài cộng đồng`) và theo Đợt; Task & Chat chỉ mở khi đề tài đã được duyệt; form thêm Sinh viên dùng dropdown liên kết **Khoa → Lớp → Chuyên ngành**.

### 10.4. Cộng Tác Nhóm Realtime & Trợ Lý AI
* **Tiến độ nhóm (`/cong-viec`):** Tạo task, đổi trạng thái, gắn người phụ trách, bình luận trao đổi tiến độ.
* **Chat nhóm (`/chat`):** Giao tiếp realtime theo từng đề tài qua WebSocket STOMP (`/ws/chat`), tự động đánh dấu đã đọc.
* **AI Service (`/api/v1/ai`):**
  * **Tóm tắt tin nhắn chưa đọc** theo ngữ cảnh đề tài bằng Gemini LLM qua LangChain4j (có chế độ fallback nếu chưa cấu hình key).
  * **Tìm kiếm ngữ nghĩa (`Semantic Search - Cosine`)** bằng embedding tách chunk cho cả đề tài và nội dung tài liệu công khai.

### 10.5. Bảo Mật Gateway, Quên Mật Khẩu & Chuẩn Hóa UTF-8
* `JwtAuthenticationFilter` tại `api-gateway` xác thực JWT toàn cục, phân quyền RBAC theo vai trò và giới hạn tần suất (Rate Limit) cho `/auth/login` & `/auth/quen-mat-khau`.
* Hỗ trợ đăng ký tài khoản sinh viên mới và quên mật khẩu gửi mã OTP qua email (`auth-service`).
* Mã hóa `X-Auth-Name-B64` (UTF-8 Base64) qua API Gateway và dùng thống nhất font `Open Sans` trên Frontend để đảm bảo không lỗi dấu tiếng Việt.

---

## 11. Các API Endpoints Mới & Cập Nhật (v2.0 — Qua Gateway `:8080`)

> Lưu ý: Đường dẫn chuẩn hóa ở v2.0 dùng `/api/v1/sinhvien`, `/api/v1/giangvien`, `/api/v1/detai`.

| Chức Năng Mới / Cập Nhật | Method | Endpoint | Service Xử Lý |
| :--- | :---: | :--- | :---: |
| Đăng ký SV & Quên mật khẩu OTP | `POST` | `/api/v1/auth/register` · `/api/v1/auth/quen-mat-khau` · `/dat-lai-mat-khau` | `auth-service:8084` |
| Danh mục Khoa & Lớp | `GET` | `/api/v1/khoa` · `/api/v1/lop` | `user-service:8081` |
| Quản lý Đợt NCKH (5 mốc) | `GET` / `POST` / `PUT` | `/api/v1/dot-nckh` · `/hien-tai` · `/{maDot}/mo` · `/{maDot}/dong` | `detai-service:8082` |
| Tìm kiếm đề tài phân trang & Đề tài của tôi | `GET` | `/api/v1/detai/tim-kiem` · `/api/v1/detai/cua-toi` | `detai-service:8082` |
| Xét duyệt thuyết minh, Nộp NT & Nghiệm thu | `POST` | `/api/v1/detai/{ma}/xet-duyet-thuyet-minh` · `/nop-nghiem-thu` · `/nghiem-thu` | `detai-service:8082` |
| Hủy 24h / Bỏ hủy / Rút nhóm 3h / Kick | `POST` / `PUT` / `DELETE` | `/api/v1/detai/{ma}/huy` · `/bo-huy` · `/dang-ky/{id}/rut` · `/thanh-vien/{id}` | `detai-service:8082` |
| Phân công thành viên & Gán đề tài Hội đồng | `POST` / `DELETE` | `/api/v1/hoi-dong/{ma}/phan-cong` · `/gan-de-tai` · `/thanh-vien/{id}` · `/de-tai/{id}` | `council-service:8083` |
| Sửa / Xóa điểm & Kiểm tra trạng thái hồ sơ | `PUT` / `DELETE` / `GET` | `/api/v1/diem/{id}` · `/api/v1/tai-lieu/trang-thai-ho-so/{maDeTai}` | `grading` / `storage` |
| Quản lý công việc & Bình luận tiến độ | `GET` / `POST` / `PUT` | `/api/v1/cong-viec` · `/api/v1/cong-viec/{id}/binh-luan` | `task-service:8089` |
| Chat nhóm REST & WebSocket | `GET` / `POST` / `WS` | `/api/v1/chat/{maDeTai}/tin-nhan` · `/da-doc` · `/ws/chat` | `chat-service:8090` |
| Tóm tắt chat & Tìm kiếm ngữ nghĩa AI | `POST` | `/api/v1/ai/tom-tat/{maDeTai}` · `/api/v1/ai/semantic-search` · `/reindex` | `ai-service:8091` |

---

## 12. Cập Nhật Chạy Hệ Thống v2.0

```powershell
# 1. Tạo file .env ở thư mục gốc (tùy chọn để bật Gemini AI & gửi email OTP)
# GEMINI_API_KEY=your_gemini_api_key
# SPRING_MAIL_USERNAME=your_gmail@gmail.com
# SPRING_MAIL_PASSWORD=your_app_password

# 2. Đóng gói toàn bộ 12 modules Backend
mvn -f backend\pom.xml clean package -DskipTests

# 3. Build và khởi chạy toàn bộ 13 containers (MySQL + Gateway + 11 Services)
docker compose up -d --build

# 4. Khởi chạy Frontend Angular tại http://localhost:4200
cd frontend
npm install
npm start
```
