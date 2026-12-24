package com.soa.detai.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class DeTaiDTOs {


    public static class ThanhVienDeTaiDTO implements Serializable {
        public Long id;
        public String maSv, hoTen, lop, khoa, email, vaiTroThanhVien, trangThai;
        public LocalDateTime ngayDangKy;

        public ThanhVienDeTaiDTO() {}

        public ThanhVienDeTaiDTO(Long id, String maSv, String hoTen, String lop, String khoa,
                                 String email, String vaiTroThanhVien, String trangThai, LocalDateTime ngayDangKy) {
            this.id = id;
            this.maSv = maSv;
            this.hoTen = hoTen;
            this.lop = lop;
            this.khoa = khoa;
            this.email = email;
            this.vaiTroThanhVien = vaiTroThanhVien;
            this.trangThai = trangThai;
            this.ngayDangKy = ngayDangKy;
        }
    }

    public static class DeTaiDTO implements Serializable {
        public String maDeTai, tenDeTai, moTa, linhVuc, maSvChuNhiem, maGvhd, tenGvhd, khoaGvhd;
        public String maDot, tenDot, maKhoa, loaiDeTai, trangThai, lyDoTuChoi, trangThaiTruocHuy;
        public Double kinhPhiDuKien;
        public Integer soLuongHienTai, soLuongToiDa;
        public LocalDateTime huyHenLuc, ngayTao;
        public List<ThanhVienDeTaiDTO> thanhVienList = new ArrayList<>();
        public List<ThanhVienDeTaiDTO> dangKyChoDuyetList = new ArrayList<>();

        public DeTaiDTO() {}
    }

    public static class PageResult<T> implements Serializable {
        public List<T> content;
        public int page, size, totalPages;
        public long totalElements;

        public PageResult() {}

        public PageResult(List<T> content, int page, int size, long totalElements, int totalPages) {
            this.content = content;
            this.page = page;
            this.size = size;
            this.totalElements = totalElements;
            this.totalPages = totalPages;
        }
    }

    public static class DotNghienCuuDTO implements Serializable {
        public Long id;
        public String maDot, tenDot, moTa, trangThai, maKhoa, loaiDot, giaiDoanHienTai, tenGiaiDoanHienTai;
        public LocalDate ngayMoDangKy, hanDangKy, hanNopThuyetMinh, tuNgayChamDeCuong, hanChamDeCuong;
        public LocalDate hanNopBaoCao, tuNgayChamNghiemThu, hanChamNghiemThu;
        public LocalDateTime ngayTao;
        public boolean choPhepDangKy, choPhepNopThuyetMinh, choPhepChamDeCuong, choPhepNopBaoCao, choPhepChamNghiemThu;

        public DotNghienCuuDTO() {}
    }


    public record TaoDeTaiRequest(
            String maDeTai, String tenDeTai, String moTa, String linhVuc, Double kinhPhiDuKien,
            String maSvChuNhiem, String maGvhd, String tenGvhd, String khoaGvhd,
            String maDot, String maKhoa, String loaiDeTai, Integer soLuongToiDa) {}

    public record DangKyDTO(Long id, String maDeTai, String maSv, String vaiTroThanhVien, String trangThai, LocalDateTime ngayDangKy) {}

    public record DangKyRequest(String maDeTai, String maSv) {}

    public record PhanCongDaiDienRequest(String maSv) {}

    public record DuyetThanhVienRequest(boolean chapNhan) {}

    public record XetDuyetThuyetMinhRequest(boolean chapNhan, String lyDo) {}

    public record TaoDotNghienCuuRequest(
            String maDot, String tenDot, String moTa,
            LocalDate ngayMoDangKy, LocalDate hanDangKy, LocalDate hanNopThuyetMinh,
            LocalDate tuNgayChamDeCuong, LocalDate hanChamDeCuong, LocalDate hanNopBaoCao,
            LocalDate tuNgayChamNghiemThu, LocalDate hanChamNghiemThu,
            String trangThai, String maKhoa, String loaiDot) {}

    public record DuplicateCheckRequest(String tenDeTai, String moTa, String excludeMaDeTai) {}

    public record DuplicateMatchDTO(String maDeTai, String tenDeTai, String maDot, String maKhoa, String trangThai, double tyLeTrung) {}

    public record DuplicateCheckResult(String mucDo, boolean biChan, double tyLeCaoNhat, String thongDiep, List<DuplicateMatchDTO> danhSachTrung) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record SinhVienClientDTO(String maSv, String hoTen, String lop, String khoa, String email, String trangThai) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record GiangVienClientDTO(String maGv, String hoTen, String hocVi, String khoa, String boMon) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record DiemClientDTO(Long id, String maDeTai, String maGv, String loaiDiem, Double diemSo) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record HoSoStatusClientDTO(
            String maDeTai, boolean hasThuyetMinh, boolean hasBaoCaoTienDo, boolean hasBaoCaoNghiemThu,
            long thuyetMinhCount, long baoCaoTienDoCount, long baoCaoNghiemThuCount) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ThanhVienHoiDongClientDTO(String maGv, String vaiTro) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PhanCongDeTaiClientDTO(String maDeTai) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record HoiDongClientDTO(
            String maHoiDong, String loaiHoiDong,
            List<ThanhVienHoiDongClientDTO> thanhVienList,
            List<PhanCongDeTaiClientDTO> deTaiList) {
        public HoiDongClientDTO {
            thanhVienList = thanhVienList != null ? thanhVienList : List.of();
            deTaiList = deTaiList != null ? deTaiList : List.of();
        }
    }
}
