package com.soa.grading.dto;

import java.time.LocalDate;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.List;

public class GradingDTOs {

    public static class DiemDTO {
        private Long id;
        private String maDeTai;
        private String maGv;
        private String tenGv;
        private String loaiDiem;
        private Double diemSo;
        private String nhanXet;
        private LocalDateTime ngayCham;

        public DiemDTO() {}

        public DiemDTO(Long id, String maDeTai, String maGv, String tenGv, String loaiDiem, Double diemSo, String nhanXet, LocalDateTime ngayCham) {
            this.id = id;
            this.maDeTai = maDeTai;
            this.maGv = maGv;
            this.tenGv = tenGv;
            this.loaiDiem = loaiDiem;
            this.diemSo = diemSo;
            this.nhanXet = nhanXet;
            this.ngayCham = ngayCham;
        }

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
        public String getMaGv() { return maGv; }
        public void setMaGv(String maGv) { this.maGv = maGv; }
        public String getTenGv() { return tenGv; }
        public void setTenGv(String tenGv) { this.tenGv = tenGv; }
        public String getLoaiDiem() { return loaiDiem; }
        public void setLoaiDiem(String loaiDiem) { this.loaiDiem = loaiDiem; }
        public Double getDiemSo() { return diemSo; }
        public void setDiemSo(Double diemSo) { this.diemSo = diemSo; }
        public String getNhanXet() { return nhanXet; }
        public void setNhanXet(String nhanXet) { this.nhanXet = nhanXet; }
        public LocalDateTime getNgayCham() { return ngayCham; }
        public void setNgayCham(LocalDateTime ngayCham) { this.ngayCham = ngayCham; }
    }

    public static class NhapDiemRequest {
        @NotBlank(message = "Mã đề tài không được để trống")
        private String maDeTai;
        private String maGv;
        private String tenGv;
        private String loaiDiem;
        @NotNull(message = "Điểm số không được để trống")
        @DecimalMin(value = "0.0", message = "Điểm số phải từ 0.0 đến 10.0")
        @DecimalMax(value = "10.0", message = "Điểm số phải từ 0.0 đến 10.0")
        private Double diemSo;
        private String nhanXet;

        public NhapDiemRequest() {}

        public NhapDiemRequest(String maDeTai, String maGv, String tenGv, String loaiDiem, Double diemSo, String nhanXet) {
            this.maDeTai = maDeTai;
            this.maGv = maGv;
            this.tenGv = tenGv;
            this.loaiDiem = loaiDiem;
            this.diemSo = diemSo;
            this.nhanXet = nhanXet;
        }

        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
        public String getMaGv() { return maGv; }
        public void setMaGv(String maGv) { this.maGv = maGv; }
        public String getTenGv() { return tenGv; }
        public void setTenGv(String tenGv) { this.tenGv = tenGv; }
        public String getLoaiDiem() { return loaiDiem; }
        public void setLoaiDiem(String loaiDiem) { this.loaiDiem = loaiDiem; }
        public Double getDiemSo() { return diemSo; }
        public void setDiemSo(Double diemSo) { this.diemSo = diemSo; }
        public String getNhanXet() { return nhanXet; }
        public void setNhanXet(String nhanXet) { this.nhanXet = nhanXet; }
    }

    public static class DiemTrungBinhDTO {
        private String maDeTai;
        private Double diemTrungBinh;
        private int soLuongGiangVienCham;
        private String xepLoai;

        public DiemTrungBinhDTO() {}

        public DiemTrungBinhDTO(String maDeTai, Double diemTrungBinh, int soLuongGiangVienCham, String xepLoai) {
            this.maDeTai = maDeTai;
            this.diemTrungBinh = diemTrungBinh;
            this.soLuongGiangVienCham = soLuongGiangVienCham;
            this.xepLoai = xepLoai;
        }

        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
        public Double getDiemTrungBinh() { return diemTrungBinh; }
        public void setDiemTrungBinh(Double diemTrungBinh) { this.diemTrungBinh = diemTrungBinh; }
        public int getSoLuongGiangVienCham() { return soLuongGiangVienCham; }
        public int getSoLuongPhieuCham() { return soLuongGiangVienCham; }
        public void setSoLuongGiangVienCham(int soLuongGiangVienCham) { this.soLuongGiangVienCham = soLuongGiangVienCham; }
        public String getXepLoai() { return xepLoai; }
        public void setXepLoai(String xepLoai) { this.xepLoai = xepLoai; }
    }

    public static class DeTaiClientDTO {
        private String maDeTai;
        private String maGvhd;
        private String trangThai;
        private String maDot;

        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
        public String getMaGvhd() { return maGvhd; }
        public void setMaGvhd(String maGvhd) { this.maGvhd = maGvhd; }
        public String getTrangThai() { return trangThai; }
        public void setTrangThai(String trangThai) { this.trangThai = trangThai; }
        public String getMaDot() { return maDot; }
        public void setMaDot(String maDot) { this.maDot = maDot; }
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
        private List<ThanhVienHoiDongClientDTO> thanhVienList;
        private List<PhanCongDeTaiClientDTO> deTaiList;

        public String getMaHoiDong() { return maHoiDong; }
        public void setMaHoiDong(String maHoiDong) { this.maHoiDong = maHoiDong; }
        public String getLoaiHoiDong() { return loaiHoiDong; }
        public void setLoaiHoiDong(String loaiHoiDong) { this.loaiHoiDong = loaiHoiDong; }
        public List<ThanhVienHoiDongClientDTO> getThanhVienList() { return thanhVienList; }
        public void setThanhVienList(List<ThanhVienHoiDongClientDTO> thanhVienList) { this.thanhVienList = thanhVienList; }
        public List<PhanCongDeTaiClientDTO> getDeTaiList() { return deTaiList; }
        public void setDeTaiList(List<PhanCongDeTaiClientDTO> deTaiList) { this.deTaiList = deTaiList; }
    }

    public static class HoSoStatusClientDTO {
        private String maDeTai;
        private boolean hasThuyetMinh;
        private boolean hasBaoCaoTienDo;
        private boolean hasBaoCaoNghiemThu;

        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
        public boolean isHasThuyetMinh() { return hasThuyetMinh; }
        public void setHasThuyetMinh(boolean hasThuyetMinh) { this.hasThuyetMinh = hasThuyetMinh; }
        public boolean isHasBaoCaoTienDo() { return hasBaoCaoTienDo; }
        public void setHasBaoCaoTienDo(boolean hasBaoCaoTienDo) { this.hasBaoCaoTienDo = hasBaoCaoTienDo; }
        public boolean isHasBaoCaoNghiemThu() { return hasBaoCaoNghiemThu; }
        public void setHasBaoCaoNghiemThu(boolean hasBaoCaoNghiemThu) { this.hasBaoCaoNghiemThu = hasBaoCaoNghiemThu; }
    }

    public static class DotNghienCuuClientDTO {
        private String maDot;
        private String tenDot;
        private String trangThai;
        private LocalDate tuNgayChamDeCuong;
        private LocalDate hanChamDeCuong;
        private LocalDate tuNgayChamNghiemThu;
        private LocalDate hanChamNghiemThu;

        public String getMaDot() { return maDot; }
        public void setMaDot(String maDot) { this.maDot = maDot; }
        public String getTenDot() { return tenDot; }
        public void setTenDot(String tenDot) { this.tenDot = tenDot; }
        public String getTrangThai() { return trangThai; }
        public void setTrangThai(String trangThai) { this.trangThai = trangThai; }
        public LocalDate getTuNgayChamDeCuong() { return tuNgayChamDeCuong; }
        public void setTuNgayChamDeCuong(LocalDate tuNgayChamDeCuong) { this.tuNgayChamDeCuong = tuNgayChamDeCuong; }
        public LocalDate getHanChamDeCuong() { return hanChamDeCuong; }
        public void setHanChamDeCuong(LocalDate hanChamDeCuong) { this.hanChamDeCuong = hanChamDeCuong; }
        public LocalDate getTuNgayChamNghiemThu() { return tuNgayChamNghiemThu; }
        public void setTuNgayChamNghiemThu(LocalDate tuNgayChamNghiemThu) { this.tuNgayChamNghiemThu = tuNgayChamNghiemThu; }
        public LocalDate getHanChamNghiemThu() { return hanChamNghiemThu; }
        public void setHanChamNghiemThu(LocalDate hanChamNghiemThu) { this.hanChamNghiemThu = hanChamNghiemThu; }
    }
}
