package com.soa.grading.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class GradingDTOs {

    public record DiemDTO(
            Long id, String maDeTai, String maGv, String tenGv,
            String loaiDiem, Double diemSo, String nhanXet, LocalDateTime ngayCham) {}

    public record NhapDiemRequest(
            @NotBlank(message = "Mã đề tài không được để trống") String maDeTai,
            String maGv,
            String tenGv,
            String loaiDiem,
            @NotNull(message = "Điểm số không được để trống")
            @DecimalMin(value = "0.0", message = "Điểm số phải từ 0.0 đến 10.0")
            @DecimalMax(value = "10.0", message = "Điểm số phải từ 0.0 đến 10.0")
            Double diemSo,
            String nhanXet) {}

    public record DiemTrungBinhDTO(String maDeTai, Double diemTrungBinh, int soLuongGiangVienCham, String xepLoai) {
        @JsonIgnore
        public int getSoLuongPhieuCham() {
            return soLuongGiangVienCham;
        }
    }

    public record DeTaiClientDTO(String maDeTai, String maGvhd, String trangThai, String maDot) {}

    public record ThanhVienHoiDongClientDTO(String maGv, String vaiTro) {}

    public record PhanCongDeTaiClientDTO(String maDeTai) {}

    public record HoiDongClientDTO(
            String maHoiDong, String loaiHoiDong,
            List<ThanhVienHoiDongClientDTO> thanhVienList,
            List<PhanCongDeTaiClientDTO> deTaiList) {}

    public record HoSoStatusClientDTO(
            String maDeTai, boolean hasThuyetMinh, boolean hasBaoCaoTienDo, boolean hasBaoCaoNghiemThu) {}

    public record DotNghienCuuClientDTO(
            String maDot, String tenDot, String trangThai,
            LocalDate tuNgayChamDeCuong, LocalDate hanChamDeCuong,
            LocalDate tuNgayChamNghiemThu, LocalDate hanChamNghiemThu) {}
}
