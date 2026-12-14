export interface ApiResponse<T> {
  success: boolean;
  message: string;
  data: T;
}

export interface PageResult<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface AuthResponse {
  accessToken: string;
  token?: string;
  tokenType: string;
  tenDangNhap: string;
  hoTen: string;
  vaiTro: string;
  maDinhDanh: string;
  expiresIn: number;
}

export interface LoginRequest {
  tenDangNhap: string;
  matKhau: string;
}

export interface RegisterRequest {
  tenDangNhap: string;
  matKhau: string;
  hoTen: string;
  email: string;
  maSinhVien: string;
}

export interface SinhVien {
  maSv: string;
  hoTen: string;
  email: string;
  soDienThoai: string;
  chuyenNganh: string;
  khoa: string;
  lop: string;
  gpa: number;
  trangThai: string;
}

export interface GiangVien {
  maGv: string;
  hoTen: string;
  email: string;
  soDienThoai: string;
  hocVi: string;
  khoa: string;
  boMon: string;
  huongNghienCuu: string;
}

export interface Khoa {
  maKhoa: string;
  tenKhoa: string;
}

export interface Lop {
  maLop: string;
  tenLop: string;
  maKhoa: string;
}

export interface ThanhVienDeTai {
  id: number;
  maSv: string;
  hoTen: string;
  vaiTroThanhVien: string;
  trangThai: string;
  ngayDangKy?: string;
  rutHenLuc?: string;
}

export interface DeTai {
  maDeTai: string;
  tenDeTai: string;
  moTa: string;
  linhVuc: string;
  kinhPhiDuKien: number;
  maSvChuNhiem: string;
  maGvhd: string;
  tenGvhd: string;
  maDot?: string;
  tenDot?: string;
  soLuongHienTai: number;
  soLuongToiDa: number;
  trangThai: string;
  lyDoTuChoi?: string;
  trangThaiTruocHuy?: string;
  huyHenLuc?: string;
  ngayTao: string;
  thanhVienList?: ThanhVienDeTai[];
  dangKyChoDuyetList?: ThanhVienDeTai[];
}

export interface TaoDeTaiRequest {
  maDeTai: string;
  tenDeTai: string;
  moTa: string;
  linhVuc: string;
  kinhPhiDuKien: number;
  maSvChuNhiem: string;
  maGvhd: string;
  tenGvhd: string;
  maDot?: string;
  soLuongToiDa: number;
}

export interface DangKyRequest {
  maDeTai: string;
  maSv: string;
}

export interface ThanhVienHoiDong {
  id: number;
  maHoiDong: string;
  maGv: string;
  tenGv: string;
  vaiTro: string;
}

export interface PhanCongDeTai {
  id: number;
  maHoiDong: string;
  maDeTai: string;
  tenDeTai: string;
}

export interface HoiDong {
  maHoiDong: string;
  tenHoiDong: string;
  loaiHoiDong: string;
  maDot?: string;
  ngayHop: string;
  diaDiem: string;
  trangThai: string;
  thanhVienList?: ThanhVienHoiDong[];
  deTaiList?: PhanCongDeTai[];
  thanhVien?: ThanhVienHoiDong[];
  deTaiPhanCong?: PhanCongDeTai[];
}

export interface Diem {
  id: number;
  maDeTai: string;
  maGv: string;
  tenGv: string;
  loaiDiem: string;
  diemSo: number;
  nhanXet: string;
  ngayCham: string;
}

export interface DiemTrungBinh {
  maDeTai: string;
  diemTrungBinh: number;
  soLuongPhieuCham: number;
  xepLoai: string;
}

export interface ThongKeTrangThai {
  tongSoDeTai: number;
  choDuyet: number;
  daDuyet: number;
  dangThucHien: number;
  choNghiemThu: number;
  daNghiemThu: number;
  daHuy: number;
  phanBoTheoTrangThai: Record<string, number>;
}

export interface TiLeKetQua {
  kyBaoCao: string;
  tongSo: number;
  soLuongDat: number;
  soLuongKhongDat: number;
  tyLeDatPhanTram: number;
}

export interface TienDoDeTai {
  dungTienDo: number;
  chamTienDo: number;
  daHoanThanh: number;
}

export interface ThongBao {
  id: number;
  maNguoiNhan: string;
  tieuDe: string;
  noiDung: string;
  loaiThongBao: string;
  daDoc: boolean;
  ngayGui: string;
}

export interface TaiLieu {
  id: number;
  maDeTai: string;
  tenFile: string;
  duongDan: string;
  loaiTaiLieu: string;
  kichThuoc: number;
  nguoiUpload: string;
  cheDoXem: string;
  danhSachNguoiXem: string[];
  coQuyenSua: boolean;
  ngayUpload: string;
}

export interface HoSoDeTaiStatus {
  maDeTai: string;
  hasThuyetMinh: boolean;
  hasBaoCaoTienDo: boolean;
  hasBaoCaoNghiemThu: boolean;
  thuyetMinhCount: number;
  baoCaoTienDoCount: number;
  baoCaoNghiemThuCount: number;
}

export interface CongViec {
  id: number;
  maDeTai: string;
  tieuDe: string;
  moTa: string;
  cotTrangThai: 'CAN_LAM' | 'DANG_LAM' | 'CHO_DUYET' | 'HOAN_THANH';
  thuTu: number;
  maSvPhuTrach: string;
  tenSvPhuTrach: string;
  doUuTien: 'THAP' | 'TRUNG_BINH' | 'CAO';
  hanHoanThanh: string;
  tienDoPhanTram: number;
  nguoiTao: string;
  ngayTao: string;
  ngayCapNhat: string;
}

export interface BinhLuanCongViec {
  id: number;
  congViecId: number;
  nguoiBinhLuan: string;
  tenNguoiBinhLuan: string;
  vaiTro: string;
  noiDung: string;
  ngayTao: string;
}

export interface TienDoThanhVien {
  maSv: string;
  hoTen: string;
  tongCongViec: number;
  hoanThanh: number;
  dangLam: number;
  phanTramTrungBinh: number;
}

export interface TienDoNhomDeTai {
  maDeTai: string;
  tongCongViec: number;
  canLam: number;
  dangLam: number;
  choDuyet: number;
  hoanThanh: number;
  phanTramTongThe: number;
  theoThanhVien: TienDoThanhVien[];
}

export interface TinNhan {
  id: number;
  maDeTai: string;
  maNguoiGui: string;
  tenNguoiGui: string;
  vaiTro: string;
  noiDung: string;
  thoiGian: string;
}

export interface LichSuChat {
  maDeTai: string;
  tenDeTai: string;
  lastReadMsgId: number;
  soTinChuaDoc: number;
  messages: TinNhan[];
}

export interface PhongChat {
  maDeTai: string;
  tenDeTai: string;
  tenGvhd: string;
  soTinChuaDoc: number;
  tinNhanCuoi: string;
}

export interface SemanticSearchItem {
  loaiDoiTuong: 'DETAI' | 'TAILIEU';
  maDoiTuong: string;
  maDeTai: string;
  tieuDe: string;
  moTaNgan: string;
  similarityScore: number;
  chiTiet: any;
}

export interface TomTatChat {
  maDeTai: string;
  soTinChuaDoc: number;
  denMsgId: number;
  noiDungTomTat: string;
  nguonXuLy: string;
  thoiGianTao: string;
}

export interface DotNghienCuu {
  id: number;
  maDot: string;
  tenDot: string;
  moTa?: string;
  ngayMoDangKy: string;
  hanDangKy: string;
  hanNopThuyetMinh: string;
  tuNgayChamDeCuong: string;
  hanChamDeCuong: string;
  hanNopBaoCao: string;
  tuNgayChamNghiemThu: string;
  hanChamNghiemThu: string;
  trangThai: 'CHUAN_BI' | 'DANG_MO' | 'DONG' | string;
  ngayTao?: string;
  giaiDoanHienTai: string;
  tenGiaiDoanHienTai: string;
  choPhepDangKy: boolean;
  choPhepNopThuyetMinh: boolean;
  choPhepChamDeCuong: boolean;
  choPhepNopBaoCao: boolean;
  choPhepChamNghiemThu: boolean;
}

export interface TaoDotNghienCuuRequest {
  maDot?: string;
  tenDot: string;
  moTa?: string;
  ngayMoDangKy: string;
  hanDangKy: string;
  hanNopThuyetMinh: string;
  tuNgayChamDeCuong: string;
  hanChamDeCuong: string;
  hanNopBaoCao: string;
  tuNgayChamNghiemThu: string;
  hanChamNghiemThu: string;
  trangThai?: string;
}
