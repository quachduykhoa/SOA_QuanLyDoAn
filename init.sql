-- ========================================================
-- HỆ THỐNG QUẢN LÝ ĐỀ TÀI NCKH THEO KIẾN TRÚC SOA
-- Khởi tạo 11 Cơ sở dữ liệu độc lập (Database-per-Service)
-- ========================================================
SET NAMES utf8mb4;
SET CHARACTER SET utf8mb4;

-- 1. AUTH SERVICE DATABASE
CREATE DATABASE IF NOT EXISTS auth_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE auth_db;

CREATE TABLE IF NOT EXISTS tai_khoan (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ten_dang_nhap VARCHAR(50) UNIQUE NOT NULL,
    mat_khau VARCHAR(255) NOT NULL,
    ho_ten VARCHAR(100) NOT NULL,
    email VARCHAR(100),
    vai_tro VARCHAR(30) NOT NULL, -- ADMIN, SINH_VIEN, GIANG_VIEN, QUAN_LY
    ma_dinh_danh VARCHAR(50),
    trang_thai VARCHAR(20) DEFAULT 'HOAT_DONG',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Mật khẩu mặc định: 123456 (BCrypt)
INSERT INTO tai_khoan (ten_dang_nhap, mat_khau, ho_ten, email, vai_tro, ma_dinh_danh) VALUES
('admin', '$2a$12$fDNsgNBLY4cX1i3WJPbdu.2psJHglcm0mcB6fyaIDS1v99nukBOfm', 'Quản trị viên Hệ thống', 'admin@qnu.edu.vn', 'ADMIN', 'ADMIN01'),
('quanly', '$2a$12$fDNsgNBLY4cX1i3WJPbdu.2psJHglcm0mcB6fyaIDS1v99nukBOfm', 'Cán bộ Quản lý NCKH', 'qlkh@qnu.edu.vn', 'QUAN_LY', 'QL01'),
('gv_hung', '$2a$12$fDNsgNBLY4cX1i3WJPbdu.2psJHglcm0mcB6fyaIDS1v99nukBOfm', 'TS. Nguyễn Văn Hùng', 'nvhung@qnu.edu.vn', 'GIANG_VIEN', 'GV001'),
('gv_lan', '$2a$12$fDNsgNBLY4cX1i3WJPbdu.2psJHglcm0mcB6fyaIDS1v99nukBOfm', 'PGS.TS. Trần Thị Lan', 'ttlan@qnu.edu.vn', 'GIANG_VIEN', 'GV002'),
('sv_loc', '$2a$12$fDNsgNBLY4cX1i3WJPbdu.2psJHglcm0mcB6fyaIDS1v99nukBOfm', 'Võ Đại Lộc', 'vodailoc@gmail.com', 'SINH_VIEN', 'SV001'),
('sv_khoa', '$2a$12$fDNsgNBLY4cX1i3WJPbdu.2psJHglcm0mcB6fyaIDS1v99nukBOfm', 'Quách Duy Khoa', 'khoa@gmail.com', 'SINH_VIEN', 'SV002')
ON DUPLICATE KEY UPDATE id=id;

-- 2. USER SERVICE DATABASE
CREATE DATABASE IF NOT EXISTS user_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE user_db;

CREATE TABLE IF NOT EXISTS khoa (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ma_khoa VARCHAR(30) UNIQUE NOT NULL,
    ten_khoa VARCHAR(100) NOT NULL
);

CREATE TABLE IF NOT EXISTS lop (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ma_lop VARCHAR(30) UNIQUE NOT NULL,
    ten_lop VARCHAR(100) NOT NULL,
    ma_khoa VARCHAR(30)
);

CREATE TABLE IF NOT EXISTS sinhvien (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ma_sv VARCHAR(30) UNIQUE NOT NULL,
    ho_ten VARCHAR(100) NOT NULL,
    email VARCHAR(100),
    so_dien_thoai VARCHAR(20),
    chuyen_nganh VARCHAR(100),
    khoa VARCHAR(100),
    lop VARCHAR(50),
    gpa DOUBLE DEFAULT 3.2,
    trang_thai VARCHAR(30) DEFAULT 'DANG_HOC'
);

CREATE TABLE IF NOT EXISTS giangvien (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ma_gv VARCHAR(30) UNIQUE NOT NULL,
    ho_ten VARCHAR(100) NOT NULL,
    email VARCHAR(100),
    so_dien_thoai VARCHAR(20),
    hoc_vi VARCHAR(50),
    khoa VARCHAR(100),
    bo_mon VARCHAR(100),
    huong_nghien_cuu TEXT
);

INSERT INTO khoa (ma_khoa, ten_khoa) VALUES 
('CNTT', 'Khoa Công nghệ Thông tin'),
('TOAN', 'Khoa Toán - Thống kê'),
('KT', 'Khoa Kinh tế & Kế toán')
ON DUPLICATE KEY UPDATE id=id;

INSERT INTO lop (ma_lop, ten_lop, ma_khoa) VALUES 
('KTPM_K46', 'Kỹ thuật phần mềm K46', 'CNTT'),
('KHMT_K46', 'Khoa học máy tính K46', 'CNTT'),
('CNTT_K46', 'Công nghệ thông tin K46', 'CNTT'),
('TOAN_K46', 'Toán ứng dụng K46', 'TOAN'),
('SPTOAN_K46', 'Sư phạm Toán học K46', 'TOAN'),
('KT_K46', 'Kinh tế & Quản trị K46', 'KT'),
('KETOAN_K46', 'Kế toán K46', 'KT')
ON DUPLICATE KEY UPDATE id=id;

INSERT INTO sinhvien (ma_sv, ho_ten, email, so_dien_thoai, chuyen_nganh, khoa, lop, gpa, trang_thai) VALUES
('SV001', 'Võ Đại Lộc', 'vodailoc@gmail.com', '0912345678', 'Kỹ thuật phần mềm', 'Công nghệ Thông tin', 'KTPM_K46', 3.55, 'DANG_HOC'),
('SV002', 'Quách Duy Khoa', 'khoa@gmail.com', '0912345679', 'Kỹ thuật phần mềm', 'Công nghệ Thông tin', 'KTPM_K46', 3.60, 'DANG_HOC'),
('SV003', 'Hồ Đoàn Chiến', 'chien@gmail.com', '0912345680', 'Kỹ thuật phần mềm', 'Công nghệ Thông tin', 'KTPM_K46', 3.40, 'DANG_HOC')
ON DUPLICATE KEY UPDATE id=id;

INSERT INTO giangvien (ma_gv, ho_ten, email, so_dien_thoai, hoc_vi, khoa, bo_mon, huong_nghien_cuu) VALUES
('GV001', 'TS. Nguyễn Văn Hùng', 'nvhung@qnu.edu.vn', '0988111222', 'Tiến sĩ', 'Công nghệ Thông tin', 'Kỹ thuật phần mềm', 'Kiến trúc SOA, Microservices, Cloud Computing'),
('GV002', 'PGS.TS. Trần Thị Lan', 'ttlan@qnu.edu.vn', '0988333444', 'Phó Giáo sư', 'Công nghệ Thông tin', 'Khoa học máy tính', 'Trí tuệ nhân tạo, Xử lý ảnh, Deep Learning')
ON DUPLICATE KEY UPDATE id=id;

-- 3. DETAI SERVICE DATABASE
CREATE DATABASE IF NOT EXISTS detai_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE detai_db;

CREATE TABLE IF NOT EXISTS dot_nghien_cuu (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ma_dot VARCHAR(30) UNIQUE NOT NULL,
    ten_dot VARCHAR(255) NOT NULL,
    mo_ta TEXT,
    ngay_mo_dang_ky DATE NOT NULL,
    han_dang_ky DATE NOT NULL,
    han_nop_thuyet_minh DATE NOT NULL,
    tu_ngay_cham_de_cuong DATE NOT NULL,
    han_cham_de_cuong DATE NOT NULL,
    han_nop_bao_cao DATE NOT NULL,
    tu_ngay_cham_nghiem_thu DATE NOT NULL,
    han_cham_nghiem_thu DATE NOT NULL,
    trang_thai VARCHAR(30) DEFAULT 'DANG_MO', -- CHUAN_BI, DANG_MO, DONG
    ngay_tao TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS detai (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ma_detai VARCHAR(30) UNIQUE NOT NULL,
    ten_de_tai VARCHAR(255) NOT NULL,
    mo_ta TEXT,
    linh_vuc VARCHAR(100),
    kinh_phi_du_kien DOUBLE DEFAULT 15000000,
    ma_sv_chu_nhiem VARCHAR(30),
    ma_gvhd VARCHAR(30),
    ten_gvhd VARCHAR(100),
    ma_dot VARCHAR(30),
    so_luong_hien_tai INT DEFAULT 1,
    so_luong_toi_da INT DEFAULT 3,
    trang_thai VARCHAR(50) DEFAULT 'CHO_DUYET', -- CHO_DUYET, DA_DUYET, DANG_THUC_HIEN, CHO_NGHIEM_THU, DA_NGHIEM_THU, TU_CHOI, CHO_HUY, DA_HUY
    ly_do_tu_choi TEXT,
    trang_thai_truoc_huy VARCHAR(50),
    huy_hen_luc DATETIME,
    ngay_tao TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    ngay_cap_nhat TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS dangky (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ma_detai VARCHAR(30) NOT NULL,
    ma_sv VARCHAR(30) NOT NULL,
    vai_tro_thanh_vien VARCHAR(50) DEFAULT 'THANH_VIEN',
    trang_thai VARCHAR(30) DEFAULT 'XAC_NHAN',
    ngay_dang_ky TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    rut_hen_luc DATETIME,
    UNIQUE KEY uq_sv_detai (ma_sv, ma_detai)
);

INSERT INTO dot_nghien_cuu (
    ma_dot, ten_dot, mo_ta,
    ngay_mo_dang_ky, han_dang_ky, han_nop_thuyet_minh,
    tu_ngay_cham_de_cuong, han_cham_de_cuong,
    han_nop_bao_cao, tu_ngay_cham_nghiem_thu, han_cham_nghiem_thu, trang_thai
) VALUES (
    'DOT01', 'Đợt Nghiên cứu khoa học Sinh viên 2026 - 2027 (Đợt 1)',
    'Tổ chức đồng bộ toàn trường từ đăng ký đề tài, nộp bản thuyết minh, thẩm định đề cương đến bảo vệ nghiệm thu.',
    '2026-11-01', '2026-12-31', '2027-01-15',
    '2026-12-01', '2027-01-25',
    '2027-02-28', '2026-12-10', '2027-03-15', 'DANG_MO'
)
ON DUPLICATE KEY UPDATE id=id;

INSERT INTO detai (ma_detai, ten_de_tai, mo_ta, linh_vuc, kinh_phi_du_kien, ma_sv_chu_nhiem, ma_gvhd, ten_gvhd, ma_dot, so_luong_hien_tai, so_luong_toi_da, trang_thai) VALUES
('DT01', 'Nghiên cứu ứng dụng IoT và Kiến trúc Hướng Dịch vụ trong Nông nghiệp thông minh', 'Xây dựng mô hình giám sát nhiệt ẩm đất tự động bằng Microservices', 'Công nghệ phần mềm & IoT', 20000000, 'SV001', 'GV001', 'TS. Nguyễn Văn Hùng', 'DOT01', 2, 3, 'DA_DUYET'),
('DT02', 'Phát triển mô hình Deep Learning phân loại bệnh cây trồng', 'Ứng dụng mạng nơ-ron tích chập (CNN) phát hiện sâu bệnh trên lá lúa', 'Trí tuệ nhân tạo', 18000000, 'SV002', 'GV002', 'PGS.TS. Trần Thị Lan', 'DOT01', 1, 3, 'CHO_DUYET'),
('DT03', 'Hệ thống Quản lý Đề tài NCKH cấp Trường theo chuẩn SOA và Spring Cloud', 'Xây dựng giải pháp số hóa toàn diện quy trình NCKH trường đại học', 'Công nghệ thông tin', 25000000, 'SV003', 'GV001', 'TS. Nguyễn Văn Hùng', 'DOT01', 1, 3, 'DANG_THUC_HIEN')
ON DUPLICATE KEY UPDATE id=id;

INSERT INTO dangky (ma_detai, ma_sv, vai_tro_thanh_vien, trang_thai) VALUES
('DT01', 'SV001', 'CHU_NHIEM', 'XAC_NHAN'),
('DT01', 'SV002', 'THANH_VIEN', 'XAC_NHAN'),
('DT02', 'SV002', 'CHU_NHIEM', 'XAC_NHAN'),
('DT03', 'SV003', 'CHU_NHIEM', 'XAC_NHAN')
ON DUPLICATE KEY UPDATE id=id;

-- 4. COUNCIL SERVICE DATABASE
CREATE DATABASE IF NOT EXISTS council_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE council_db;

CREATE TABLE IF NOT EXISTS hoi_dong (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ma_hoidong VARCHAR(30) UNIQUE NOT NULL,
    ten_hoi_dong VARCHAR(255) NOT NULL,
    loai_hoi_dong VARCHAR(50) NOT NULL, -- DE_CUONG, BAO_VE_CHINH_THUC
    ma_dot VARCHAR(30),
    ngay_hop DATE,
    dia_diem VARCHAR(100),
    trang_thai VARCHAR(30) DEFAULT 'DANG_HOAT_DONG'
);

CREATE TABLE IF NOT EXISTS thanh_vien_hoi_dong (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ma_hoidong VARCHAR(30) NOT NULL,
    ma_gv VARCHAR(30) NOT NULL,
    ten_gv VARCHAR(100),
    vai_tro VARCHAR(50) NOT NULL -- CHU_TICH, THU_KY, PHAN_BIEN_1, PHAN_BIEN_2, UY_VIEN
);

CREATE TABLE IF NOT EXISTS phan_cong_de_tai (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ma_hoidong VARCHAR(30) NOT NULL,
    ma_detai VARCHAR(30) NOT NULL,
    ten_detai VARCHAR(255),
    ngay_phan_cong TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO hoi_dong (ma_hoidong, ten_hoi_dong, loai_hoi_dong, ma_dot, ngay_hop, dia_diem, trang_thai) VALUES
('HD01', 'Hội đồng Thẩm định Đề cương NCKH Khoa CNTT 2026', 'DE_CUONG', 'DOT01', '2026-11-30', 'Phòng Hội thảo A2', 'DANG_HOAT_DONG'),
('HD02', 'Hội đồng Nghiệm thu Đề tài NCKH Cấp Cơ sở Đợt 1', 'BAO_VE_CHINH_THUC', 'DOT01', '2027-01-15', 'Phòng Chuyên đề B1', 'DANG_HOAT_DONG')
ON DUPLICATE KEY UPDATE id=id;

INSERT INTO thanh_vien_hoi_dong (ma_hoidong, ma_gv, ten_gv, vai_tro) VALUES
('HD01', 'GV001', 'TS. Nguyễn Văn Hùng', 'CHU_TICH'),
('HD01', 'GV002', 'PGS.TS. Trần Thị Lan', 'PHAN_BIEN_1')
ON DUPLICATE KEY UPDATE id=id;

INSERT INTO phan_cong_de_tai (ma_hoidong, ma_detai, ten_detai) VALUES
('HD01', 'DT01', 'Nghiên cứu ứng dụng IoT và Kiến trúc Hướng Dịch vụ trong Nông nghiệp thông minh'),
('HD01', 'DT03', 'Hệ thống Quản lý Đề tài NCKH cấp Trường theo chuẩn SOA và Spring Cloud')
ON DUPLICATE KEY UPDATE id=id;

-- 5. GRADING SERVICE DATABASE
CREATE DATABASE IF NOT EXISTS grading_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE grading_db;

CREATE TABLE IF NOT EXISTS diem (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ma_detai VARCHAR(30) NOT NULL,
    ma_gv VARCHAR(30) NOT NULL,
    ten_gv VARCHAR(100),
    loai_diem VARCHAR(50) NOT NULL, -- DE_CUONG, BAO_VE
    diem_so DOUBLE NOT NULL,
    nhan_xet TEXT,
    ngay_cham TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uq_diem_detai_gv_loai (ma_detai, ma_gv, loai_diem)
);

INSERT INTO diem (ma_detai, ma_gv, ten_gv, loai_diem, diem_so, nhan_xet) VALUES
('DT01', 'GV001', 'TS. Nguyễn Văn Hùng', 'DE_CUONG', 8.5, 'Ý tưởng thuyết minh rõ ràng, tính ứng dụng thực tiễn cao.'),
('DT01', 'GV002', 'PGS.TS. Trần Thị Lan', 'DE_CUONG', 9.0, 'Đề tài bám sát chuyên môn, kế hoạch phân bổ thời gian hợp lý.')
ON DUPLICATE KEY UPDATE id=id;

-- 6. ANALYTICS SERVICE DATABASE
CREATE DATABASE IF NOT EXISTS analytics_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE analytics_db;

CREATE TABLE IF NOT EXISTS so_lieu_tong_hop (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ky_bao_cao VARCHAR(50) NOT NULL,
    tong_so_de_tai INT DEFAULT 0,
    so_de_tai_dat INT DEFAULT 0,
    so_de_tai_khong_dat INT DEFAULT 0,
    so_de_tai_dang_thuc_hien INT DEFAULT 0,
    ngay_tong_hop TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO so_lieu_tong_hop (ky_bao_cao, tong_so_de_tai, so_de_tai_dat, so_de_tai_khong_dat, so_de_tai_dang_thuc_hien) VALUES
('Học kỳ 1 Năm học 2026-2027', 3, 1, 0, 2)
ON DUPLICATE KEY UPDATE id=id;

-- 7. NOTIFICATION SERVICE DATABASE
CREATE DATABASE IF NOT EXISTS notification_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE notification_db;

CREATE TABLE IF NOT EXISTS thong_bao (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ma_nguoi_nhan VARCHAR(50) NOT NULL,
    tieu_de VARCHAR(255) NOT NULL,
    noi_dung TEXT NOT NULL,
    loai_thong_bao VARCHAR(50) DEFAULT 'HE_THONG',
    da_doc BOOLEAN DEFAULT FALSE,
    ngay_gui TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO thong_bao (ma_nguoi_nhan, tieu_de, noi_dung) VALUES
('SV001', 'Phê duyệt đề cương đề tài DT01', 'Đề tài của bạn đã được Hội đồng và Phòng QLKH phê duyệt.'),
('SV002', 'Đăng ký đề tài DT02 thành công', 'Hồ sơ thuyết minh đề tài DT02 đang chờ Phòng QLKH thẩm định.')
ON DUPLICATE KEY UPDATE id=id;

-- 8. STORAGE SERVICE DATABASE
CREATE DATABASE IF NOT EXISTS storage_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE storage_db;

CREATE TABLE IF NOT EXISTS tai_lieu (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ma_detai VARCHAR(30) NOT NULL,
    ten_file VARCHAR(255) NOT NULL,
    duong_dan VARCHAR(500) NOT NULL,
    loai_tai_lieu VARCHAR(50), -- THUYET_MINH, BAO_CAO_TIEN_DO, BAO_CAO_NGHIEM_THU
    kich_thuoc BIGINT,
    nguoi_upload VARCHAR(50),
    che_do_xem VARCHAR(30) DEFAULT 'CHI_MINH_TOI', -- CHI_MINH_TOI, CHI_DINH, CONG_KHAI
    ngay_upload TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS tai_lieu_quyen_xem (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tai_lieu_id BIGINT NOT NULL,
    ma_nguoi_dung VARCHAR(50) NOT NULL,
    UNIQUE KEY uq_tailieu_nguoidung (tai_lieu_id, ma_nguoi_dung)
);

INSERT INTO tai_lieu (ma_detai, ten_file, duong_dan, loai_tai_lieu, kich_thuoc, nguoi_upload, che_do_xem) VALUES
('DT01', 'Thuyet_Minh_De_Tai_DT01.pdf', '/uploads/DT01/Thuyet_Minh_De_Tai_DT01.pdf', 'THUYET_MINH', 1048576, 'SV001', 'CONG_KHAI'),
('DT01', 'Bao_Cao_Tien_Do_Tuan_1.docx', '/uploads/DT01/Bao_Cao_Tien_Do_Tuan_1.docx', 'BAO_CAO_TIEN_DO', 524288, 'GV001', 'CHI_MINH_TOI'),
('DT03', 'Kien_Truc_SOA_Tham_Khao.pdf', '/uploads/DT03/Kien_Truc_SOA_Tham_Khao.pdf', 'BAO_CAO_NGHIEM_THU', 2097152, 'SV003', 'CHI_DINH')
ON DUPLICATE KEY UPDATE id=id;

INSERT INTO tai_lieu_quyen_xem (tai_lieu_id, ma_nguoi_dung) VALUES
(3, 'SV001')
ON DUPLICATE KEY UPDATE id=id;

-- 9. TASK SERVICE DATABASE (Kanban Trello)
CREATE DATABASE IF NOT EXISTS task_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE task_db;

CREATE TABLE IF NOT EXISTS cong_viec (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ma_detai VARCHAR(30) NOT NULL,
    tieu_de VARCHAR(255) NOT NULL,
    mo_ta TEXT,
    cot_trang_thai VARCHAR(30) NOT NULL DEFAULT 'CAN_LAM', -- CAN_LAM, DANG_LAM, CHO_DUYET, HOAN_THANH
    thu_tu INT NOT NULL DEFAULT 0,
    ma_sv_phu_trach VARCHAR(30),
    ten_sv_phu_trach VARCHAR(100),
    do_uu_tien VARCHAR(20) DEFAULT 'TRUNG_BINH', -- THAP, TRUNG_BINH, CAO
    han_hoan_thanh DATE,
    tien_do_phan_tram INT DEFAULT 0,
    nguoi_tao VARCHAR(50),
    ngay_tao TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    ngay_cap_nhat TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS binh_luan_cong_viec (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    cong_viec_id BIGINT NOT NULL,
    nguoi_binh_luan VARCHAR(50) NOT NULL,
    ten_nguoi_binh_luan VARCHAR(100),
    vai_tro VARCHAR(30),
    noi_dung TEXT NOT NULL,
    ngay_tao TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO cong_viec (ma_detai, tieu_de, mo_ta, cot_trang_thai, thu_tu, ma_sv_phu_trach, ten_sv_phu_trach, do_uu_tien, han_hoan_thanh, tien_do_phan_tram, nguoi_tao) VALUES
('DT01', 'Khảo sát cảm biến IoT nhiệt ẩm', 'Thu thập thông số phần cứng DHT22 và ESP32', 'HOAN_THANH', 0, 'SV001', 'Võ Đại Lộc', 'CAO', '2026-12-01', 100, 'GV001'),
('DT01', 'Thiết kế API Gateway & User Service', 'Xây dựng routing và xác thực JWT', 'DANG_LAM', 0, 'SV002', 'Quách Duy Khoa', 'CAO', '2026-12-15', 60, 'SV001'),
('DT01', 'Viết báo cáo thuyết minh chương 2', 'Hoàn thiện sơ đồ Use Case và ERD', 'CAN_LAM', 0, 'SV001', 'Võ Đại Lộc', 'TRUNG_BINH', '2026-12-20', 0, 'SV001')
ON DUPLICATE KEY UPDATE id=id;

-- 10. CHAT SERVICE DATABASE
CREATE DATABASE IF NOT EXISTS chat_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE chat_db;

CREATE TABLE IF NOT EXISTS tin_nhan (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ma_detai VARCHAR(30) NOT NULL,
    ma_nguoi_gui VARCHAR(50) NOT NULL,
    ten_nguoi_gui VARCHAR(100) NOT NULL,
    vai_tro VARCHAR(30) NOT NULL,
    noi_dung TEXT NOT NULL,
    thoi_gian TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS chat_da_doc (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ma_detai VARCHAR(30) NOT NULL,
    ma_nguoi_dung VARCHAR(50) NOT NULL,
    last_read_msg_id BIGINT DEFAULT 0,
    ngay_cap_nhat TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uq_chat_dadoc (ma_detai, ma_nguoi_dung)
);

INSERT INTO tin_nhan (ma_detai, ma_nguoi_gui, ten_nguoi_gui, vai_tro, noi_dung) VALUES
('DT01', 'GV001', 'TS. Nguyễn Văn Hùng', 'GIANG_VIEN', 'Chào cả nhóm, tuần này hoàn thành phần thiết kế kiến trúc SOA nhé.'),
('DT01', 'SV001', 'Võ Đại Lộc', 'SINH_VIEN', 'Dạ thầy, em đã hoàn thành phần khảo sát cảm biến IoT rồi ạ.'),
('DT01', 'SV002', 'Quách Duy Khoa', 'SINH_VIEN', 'Em đang làm phần API Gateway và sẽ nộp code trước thứ 6 tuần này ạ.')
ON DUPLICATE KEY UPDATE id=id;

-- 11. AI SERVICE DATABASE
CREATE DATABASE IF NOT EXISTS ai_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE ai_db;

CREATE TABLE IF NOT EXISTS vector_index (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    loai_doi_tuong VARCHAR(30) NOT NULL, -- DETAI, TAILIEU
    ma_doi_tuong VARCHAR(100) NOT NULL,
    ma_detai VARCHAR(30),
    tieu_de VARCHAR(500),
    van_ban_nguon TEXT NOT NULL,
    embedding_json LONGTEXT NOT NULL,
    ngay_cap_nhat TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uq_vector_obj (loai_doi_tuong, ma_doi_tuong)
);

CREATE TABLE IF NOT EXISTS tom_tat_chat (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ma_detai VARCHAR(30) NOT NULL,
    ma_nguoi_dung VARCHAR(50) NOT NULL,
    den_msg_id BIGINT NOT NULL,
    so_tin_nhan INT NOT NULL,
    noi_dung_tom_tat TEXT NOT NULL,
    ngay_tao TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
