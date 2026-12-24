package com.soa.storage.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class StorageDTOs {

    public static class TaiLieuDTO {
        private Long id;
        private String maDeTai;
        private String tenFile;
        private String duongDan;
        private String loaiTaiLieu;
        private Long kichThuoc;
        private String nguoiUpload;
        private String cheDoXem;
        private List<String> danhSachNguoiXem = new ArrayList<>();
        private boolean coQuyenSua;
        private LocalDateTime ngayUpload;

        public TaiLieuDTO() {}

        public TaiLieuDTO(Long id, String maDeTai, String tenFile, String duongDan, String loaiTaiLieu, Long kichThuoc, String nguoiUpload, String cheDoXem, List<String> danhSachNguoiXem, boolean coQuyenSua, LocalDateTime ngayUpload) {
            this.id = id;
            this.maDeTai = maDeTai;
            this.tenFile = tenFile;
            this.duongDan = duongDan;
            this.loaiTaiLieu = loaiTaiLieu;
            this.kichThuoc = kichThuoc;
            this.nguoiUpload = nguoiUpload;
            this.cheDoXem = cheDoXem;
            this.danhSachNguoiXem = danhSachNguoiXem != null ? danhSachNguoiXem : new ArrayList<>();
            this.coQuyenSua = coQuyenSua;
            this.ngayUpload = ngayUpload;
        }

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
        public String getTenFile() { return tenFile; }
        public void setTenFile(String tenFile) { this.tenFile = tenFile; }
        public String getDuongDan() { return duongDan; }
        public void setDuongDan(String duongDan) { this.duongDan = duongDan; }
        public String getLoaiTaiLieu() { return loaiTaiLieu; }
        public void setLoaiTaiLieu(String loaiTaiLieu) { this.loaiTaiLieu = loaiTaiLieu; }
        public Long getKichThuoc() { return kichThuoc; }
        public void setKichThuoc(Long kichThuoc) { this.kichThuoc = kichThuoc; }
        public String getNguoiUpload() { return nguoiUpload; }
        public void setNguoiUpload(String nguoiUpload) { this.nguoiUpload = nguoiUpload; }
        public String getCheDoXem() { return cheDoXem; }
        public void setCheDoXem(String cheDoXem) { this.cheDoXem = cheDoXem; }
        public List<String> getDanhSachNguoiXem() { return danhSachNguoiXem; }
        public void setDanhSachNguoiXem(List<String> danhSachNguoiXem) { this.danhSachNguoiXem = danhSachNguoiXem; }
        public boolean isCoQuyenSua() { return coQuyenSua; }
        public void setCoQuyenSua(boolean coQuyenSua) { this.coQuyenSua = coQuyenSua; }
        public LocalDateTime getNgayUpload() { return ngayUpload; }
        public void setNgayUpload(LocalDateTime ngayUpload) { this.ngayUpload = ngayUpload; }
    }

    public static class CapNhatQuyenXemRequest {
        private String cheDoXem;
        private List<String> danhSachNguoiXem = new ArrayList<>();

        public CapNhatQuyenXemRequest() {}

        public String getCheDoXem() { return cheDoXem; }
        public void setCheDoXem(String cheDoXem) { this.cheDoXem = cheDoXem; }
        public List<String> getDanhSachNguoiXem() { return danhSachNguoiXem; }
        public void setDanhSachNguoiXem(List<String> danhSachNguoiXem) { this.danhSachNguoiXem = danhSachNguoiXem; }
    }

    public static class ThanhVienClientDTO {
        private String maSv;
        private String hoTen;
        private String vaiTroThanhVien;

        public String getMaSv() { return maSv; }
        public void setMaSv(String maSv) { this.maSv = maSv; }
        public String getHoTen() { return hoTen; }
        public void setHoTen(String hoTen) { this.hoTen = hoTen; }
        public String getVaiTroThanhVien() { return vaiTroThanhVien; }
        public void setVaiTroThanhVien(String vaiTroThanhVien) { this.vaiTroThanhVien = vaiTroThanhVien; }
    }

    public static class DeTaiClientDTO {
        private String maDeTai;
        private String tenDeTai;
        private String trangThai;
        private String maSvChuNhiem;
        private String maGvhd;
        private String maDot;
        private String maKhoa;
        private List<ThanhVienClientDTO> thanhVienList = new ArrayList<>();

        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
        public String getTenDeTai() { return tenDeTai; }
        public void setTenDeTai(String tenDeTai) { this.tenDeTai = tenDeTai; }
        public String getTrangThai() { return trangThai; }
        public void setTrangThai(String trangThai) { this.trangThai = trangThai; }
        public String getMaSvChuNhiem() { return maSvChuNhiem; }
        public void setMaSvChuNhiem(String maSvChuNhiem) { this.maSvChuNhiem = maSvChuNhiem; }
        public String getMaGvhd() { return maGvhd; }
        public void setMaGvhd(String maGvhd) { this.maGvhd = maGvhd; }
        public String getMaDot() { return maDot; }
        public void setMaDot(String maDot) { this.maDot = maDot; }
        public String getMaKhoa() { return maKhoa; }
        public void setMaKhoa(String maKhoa) { this.maKhoa = maKhoa; }
        public List<ThanhVienClientDTO> getThanhVienList() { return thanhVienList; }
        public void setThanhVienList(List<ThanhVienClientDTO> thanhVienList) { this.thanhVienList = thanhVienList; }
    }

    public static class ThanhVienHoiDongClientDTO {
        private String maGv;
        private String vaiTro;

        public String getMaGv() { return maGv; }
        public void setMaGv(String maGv) { this.maGv = maGv; }
        public String getVaiTro() { return vaiTro; }
        public void setVaiTro(String vaiTro) { this.vaiTro = vaiTro; }
    }

    public static class PhanCongDeTaiClientDTO {
        private String maDeTai;

        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
    }

    public static class HoiDongClientDTO {
        private String maHoiDong;
        private String loaiHoiDong;
        private List<ThanhVienHoiDongClientDTO> thanhVienList = new ArrayList<>();
        private List<PhanCongDeTaiClientDTO> deTaiList = new ArrayList<>();

        public String getMaHoiDong() { return maHoiDong; }
        public void setMaHoiDong(String maHoiDong) { this.maHoiDong = maHoiDong; }
        public String getLoaiHoiDong() { return loaiHoiDong; }
        public void setLoaiHoiDong(String loaiHoiDong) { this.loaiHoiDong = loaiHoiDong; }
        public List<ThanhVienHoiDongClientDTO> getThanhVienList() { return thanhVienList; }
        public void setThanhVienList(List<ThanhVienHoiDongClientDTO> thanhVienList) { this.thanhVienList = thanhVienList; }
        public List<PhanCongDeTaiClientDTO> getDeTaiList() { return deTaiList; }
        public void setDeTaiList(List<PhanCongDeTaiClientDTO> deTaiList) { this.deTaiList = deTaiList; }
    }

    public static class HoSoDeTaiStatusDTO {
        private String maDeTai;
        private boolean hasThuyetMinh;
        private boolean hasBaoCaoTienDo;
        private boolean hasBaoCaoNghiemThu;
        private long thuyetMinhCount;
        private long baoCaoTienDoCount;
        private long baoCaoNghiemThuCount;

        public HoSoDeTaiStatusDTO() {}

        public HoSoDeTaiStatusDTO(String maDeTai, long thuyetMinhCount, long baoCaoTienDoCount, long baoCaoNghiemThuCount) {
            this.maDeTai = maDeTai;
            this.thuyetMinhCount = thuyetMinhCount;
            this.baoCaoTienDoCount = baoCaoTienDoCount;
            this.baoCaoNghiemThuCount = baoCaoNghiemThuCount;
            this.hasThuyetMinh = thuyetMinhCount > 0;
            this.hasBaoCaoTienDo = baoCaoTienDoCount > 0;
            this.hasBaoCaoNghiemThu = baoCaoNghiemThuCount > 0;
        }

        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
        public boolean isHasThuyetMinh() { return hasThuyetMinh; }
        public void setHasThuyetMinh(boolean hasThuyetMinh) { this.hasThuyetMinh = hasThuyetMinh; }
        public boolean isHasBaoCaoTienDo() { return hasBaoCaoTienDo; }
        public void setHasBaoCaoTienDo(boolean hasBaoCaoTienDo) { this.hasBaoCaoTienDo = hasBaoCaoTienDo; }
        public boolean isHasBaoCaoNghiemThu() { return hasBaoCaoNghiemThu; }
        public void setHasBaoCaoNghiemThu(boolean hasBaoCaoNghiemThu) { this.hasBaoCaoNghiemThu = hasBaoCaoNghiemThu; }
        public long getThuyetMinhCount() { return thuyetMinhCount; }
        public void setThuyetMinhCount(long thuyetMinhCount) { this.thuyetMinhCount = thuyetMinhCount; }
        public long getBaoCaoTienDoCount() { return baoCaoTienDoCount; }
        public void setBaoCaoTienDoCount(long baoCaoTienDoCount) { this.baoCaoTienDoCount = baoCaoTienDoCount; }
        public long getBaoCaoNghiemThuCount() { return baoCaoNghiemThuCount; }
        public void setBaoCaoNghiemThuCount(long baoCaoNghiemThuCount) { this.baoCaoNghiemThuCount = baoCaoNghiemThuCount; }
    }

    public static class DotNghienCuuClientDTO {
        private String maDot;
        private String tenDot;
        private String trangThai;
        private LocalDate ngayMoDangKy;
        private LocalDate hanNopThuyetMinh;
        private LocalDate hanNopBaoCao;

        public String getMaDot() { return maDot; }
        public void setMaDot(String maDot) { this.maDot = maDot; }
        public String getTenDot() { return tenDot; }
        public void setTenDot(String tenDot) { this.tenDot = tenDot; }
        public String getTrangThai() { return trangThai; }
        public void setTrangThai(String trangThai) { this.trangThai = trangThai; }
        public LocalDate getNgayMoDangKy() { return ngayMoDangKy; }
        public void setNgayMoDangKy(LocalDate ngayMoDangKy) { this.ngayMoDangKy = ngayMoDangKy; }
        public LocalDate getHanNopThuyetMinh() { return hanNopThuyetMinh; }
        public void setHanNopThuyetMinh(LocalDate hanNopThuyetMinh) { this.hanNopThuyetMinh = hanNopThuyetMinh; }
        public LocalDate getHanNopBaoCao() { return hanNopBaoCao; }
        public void setHanNopBaoCao(LocalDate hanNopBaoCao) { this.hanNopBaoCao = hanNopBaoCao; }
    }
}
