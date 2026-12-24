package com.soa.task.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class TaskDTOs {

    public static class CongViecDTO {
        private Long id;
        private String maDeTai;
        private String tieuDe;
        private String moTa;
        private String cotTrangThai;
        private Integer thuTu;
        private String maSvPhuTrach;
        private String tenSvPhuTrach;
        private String doUuTien;
        private LocalDate hanHoanThanh;
        private Integer tienDoPhanTram;
        private String nguoiTao;
        private LocalDateTime ngayTao;
        private LocalDateTime ngayCapNhat;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
        public String getTieuDe() { return tieuDe; }
        public void setTieuDe(String tieuDe) { this.tieuDe = tieuDe; }
        public String getMoTa() { return moTa; }
        public void setMoTa(String moTa) { this.moTa = moTa; }
        public String getCotTrangThai() { return cotTrangThai; }
        public void setCotTrangThai(String cotTrangThai) { this.cotTrangThai = cotTrangThai; }
        public Integer getThuTu() { return thuTu; }
        public void setThuTu(Integer thuTu) { this.thuTu = thuTu; }
        public String getMaSvPhuTrach() { return maSvPhuTrach; }
        public void setMaSvPhuTrach(String maSvPhuTrach) { this.maSvPhuTrach = maSvPhuTrach; }
        public String getTenSvPhuTrach() { return tenSvPhuTrach; }
        public void setTenSvPhuTrach(String tenSvPhuTrach) { this.tenSvPhuTrach = tenSvPhuTrach; }
        public String getDoUuTien() { return doUuTien; }
        public void setDoUuTien(String doUuTien) { this.doUuTien = doUuTien; }
        public LocalDate getHanHoanThanh() { return hanHoanThanh; }
        public void setHanHoanThanh(LocalDate hanHoanThanh) { this.hanHoanThanh = hanHoanThanh; }
        public Integer getTienDoPhanTram() { return tienDoPhanTram; }
        public void setTienDoPhanTram(Integer tienDoPhanTram) { this.tienDoPhanTram = tienDoPhanTram; }
        public String getNguoiTao() { return nguoiTao; }
        public void setNguoiTao(String nguoiTao) { this.nguoiTao = nguoiTao; }
        public LocalDateTime getNgayTao() { return ngayTao; }
        public void setNgayTao(LocalDateTime ngayTao) { this.ngayTao = ngayTao; }
        public LocalDateTime getNgayCapNhat() { return ngayCapNhat; }
        public void setNgayCapNhat(LocalDateTime ngayCapNhat) { this.ngayCapNhat = ngayCapNhat; }
    }

    public static class TaoCongViecRequest {
        private String maDeTai;
        private String tieuDe;
        private String moTa;
        private String cotTrangThai;
        private String maSvPhuTrach;
        private String tenSvPhuTrach;
        private String doUuTien;
        private LocalDate hanHoanThanh;
        private Integer tienDoPhanTram;

        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
        public String getTieuDe() { return tieuDe; }
        public void setTieuDe(String tieuDe) { this.tieuDe = tieuDe; }
        public String getMoTa() { return moTa; }
        public void setMoTa(String moTa) { this.moTa = moTa; }
        public String getCotTrangThai() { return cotTrangThai; }
        public void setCotTrangThai(String cotTrangThai) { this.cotTrangThai = cotTrangThai; }
        public String getMaSvPhuTrach() { return maSvPhuTrach; }
        public void setMaSvPhuTrach(String maSvPhuTrach) { this.maSvPhuTrach = maSvPhuTrach; }
        public String getTenSvPhuTrach() { return tenSvPhuTrach; }
        public void setTenSvPhuTrach(String tenSvPhuTrach) { this.tenSvPhuTrach = tenSvPhuTrach; }
        public String getDoUuTien() { return doUuTien; }
        public void setDoUuTien(String doUuTien) { this.doUuTien = doUuTien; }
        public LocalDate getHanHoanThanh() { return hanHoanThanh; }
        public void setHanHoanThanh(LocalDate hanHoanThanh) { this.hanHoanThanh = hanHoanThanh; }
        public Integer getTienDoPhanTram() { return tienDoPhanTram; }
        public void setTienDoPhanTram(Integer tienDoPhanTram) { this.tienDoPhanTram = tienDoPhanTram; }
    }

    public static class DiChuyenCongViecRequest {
        private String cotTrangThai;
        private Integer thuTu;

        public String getCotTrangThai() { return cotTrangThai; }
        public void setCotTrangThai(String cotTrangThai) { this.cotTrangThai = cotTrangThai; }
        public Integer getThuTu() { return thuTu; }
        public void setThuTu(Integer thuTu) { this.thuTu = thuTu; }
    }

    public static class BinhLuanDTO {
        private Long id;
        private Long congViecId;
        private String nguoiBinhLuan;
        private String tenNguoiBinhLuan;
        private String vaiTro;
        private String noiDung;
        private LocalDateTime ngayTao;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public Long getCongViecId() { return congViecId; }
        public void setCongViecId(Long congViecId) { this.congViecId = congViecId; }
        public String getNguoiBinhLuan() { return nguoiBinhLuan; }
        public void setNguoiBinhLuan(String nguoiBinhLuan) { this.nguoiBinhLuan = nguoiBinhLuan; }
        public String getTenNguoiBinhLuan() { return tenNguoiBinhLuan; }
        public void setTenNguoiBinhLuan(String tenNguoiBinhLuan) { this.tenNguoiBinhLuan = tenNguoiBinhLuan; }
        public String getVaiTro() { return vaiTro; }
        public void setVaiTro(String vaiTro) { this.vaiTro = vaiTro; }
        public String getNoiDung() { return noiDung; }
        public void setNoiDung(String noiDung) { this.noiDung = noiDung; }
        public LocalDateTime getNgayTao() { return ngayTao; }
        public void setNgayTao(LocalDateTime ngayTao) { this.ngayTao = ngayTao; }
    }

    public static class ThemBinhLuanRequest {
        private String noiDung;

        public String getNoiDung() { return noiDung; }
        public void setNoiDung(String noiDung) { this.noiDung = noiDung; }
    }

    public static class TienDoThanhVienDTO {
        private String maSv;
        private String hoTen;
        private int tongCongViec;
        private int hoanThanh;
        private int dangLam;
        private double phanTramTrungBinh;

        public String getMaSv() { return maSv; }
        public void setMaSv(String maSv) { this.maSv = maSv; }
        public String getHoTen() { return hoTen; }
        public void setHoTen(String hoTen) { this.hoTen = hoTen; }
        public int getTongCongViec() { return tongCongViec; }
        public void setTongCongViec(int tongCongViec) { this.tongCongViec = tongCongViec; }
        public int getHoanThanh() { return hoanThanh; }
        public void setHoanThanh(int hoanThanh) { this.hoanThanh = hoanThanh; }
        public int getDangLam() { return dangLam; }
        public void setDangLam(int dangLam) { this.dangLam = dangLam; }
        public double getPhanTramTrungBinh() { return phanTramTrungBinh; }
        public void setPhanTramTrungBinh(double phanTramTrungBinh) { this.phanTramTrungBinh = phanTramTrungBinh; }
    }

    public static class TienDoDeTaiDTO {
        private String maDeTai;
        private int tongCongViec;
        private int canLam;
        private int dangLam;
        private int choDuyet;
        private int hoanThanh;
        private double phanTramTongThe;
        private List<TienDoThanhVienDTO> theoThanhVien = new ArrayList<>();

        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
        public int getTongCongViec() { return tongCongViec; }
        public void setTongCongViec(int tongCongViec) { this.tongCongViec = tongCongViec; }
        public int getCanLam() { return canLam; }
        public void setCanLam(int canLam) { this.canLam = canLam; }
        public int getDangLam() { return dangLam; }
        public void setDangLam(int dangLam) { this.dangLam = dangLam; }
        public int getChoDuyet() { return choDuyet; }
        public void setChoDuyet(int choDuyet) { this.choDuyet = choDuyet; }
        public int getHoanThanh() { return hoanThanh; }
        public void setHoanThanh(int hoanThanh) { this.hoanThanh = hoanThanh; }
        public double getPhanTramTongThe() { return phanTramTongThe; }
        public void setPhanTramTongThe(double phanTramTongThe) { this.phanTramTongThe = phanTramTongThe; }
        public List<TienDoThanhVienDTO> getTheoThanhVien() { return theoThanhVien; }
        public void setTheoThanhVien(List<TienDoThanhVienDTO> theoThanhVien) { this.theoThanhVien = theoThanhVien; }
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
        private String maSvChuNhiem;
        private String maGvhd;
        private String maKhoa;
        private String trangThai;
        private List<ThanhVienClientDTO> thanhVienList = new ArrayList<>();

        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
        public String getTenDeTai() { return tenDeTai; }
        public void setTenDeTai(String tenDeTai) { this.tenDeTai = tenDeTai; }
        public String getMaSvChuNhiem() { return maSvChuNhiem; }
        public void setMaSvChuNhiem(String maSvChuNhiem) { this.maSvChuNhiem = maSvChuNhiem; }
        public String getMaGvhd() { return maGvhd; }
        public void setMaGvhd(String maGvhd) { this.maGvhd = maGvhd; }
        public String getMaKhoa() { return maKhoa; }
        public void setMaKhoa(String maKhoa) { this.maKhoa = maKhoa; }
        public String getTrangThai() { return trangThai; }
        public void setTrangThai(String trangThai) { this.trangThai = trangThai; }
        public List<ThanhVienClientDTO> getThanhVienList() { return thanhVienList; }
        public void setThanhVienList(List<ThanhVienClientDTO> thanhVienList) { this.thanhVienList = thanhVienList; }
    }
}
