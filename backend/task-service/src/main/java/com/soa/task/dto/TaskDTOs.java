package com.soa.task.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class TaskDTOs {

    public record CongViecDTO(
            Long id, String maDeTai, String tieuDe, String moTa, String cotTrangThai, Integer thuTu,
            String maSvPhuTrach, String tenSvPhuTrach, String doUuTien, LocalDate hanHoanThanh,
            Integer tienDoPhanTram, String nguoiTao, LocalDateTime ngayTao, LocalDateTime ngayCapNhat) {}

    public record TaoCongViecRequest(
            String maDeTai, String tieuDe, String moTa, String cotTrangThai,
            String maSvPhuTrach, String tenSvPhuTrach, String doUuTien,
            LocalDate hanHoanThanh, Integer tienDoPhanTram) {}

    public record DiChuyenCongViecRequest(String cotTrangThai, Integer thuTu) {}

    public record BinhLuanDTO(
            Long id, Long congViecId, String nguoiBinhLuan, String tenNguoiBinhLuan,
            String vaiTro, String noiDung, LocalDateTime ngayTao) {}

    public record ThemBinhLuanRequest(String noiDung) {}

    public record TienDoThanhVienDTO(
            String maSv, String hoTen, int tongCongViec, int hoanThanh, int dangLam, double phanTramTrungBinh) {}

    public record TienDoDeTaiDTO(
            String maDeTai, int tongCongViec, int canLam, int dangLam, int choDuyet, int hoanThanh,
            double phanTramTongThe, List<TienDoThanhVienDTO> theoThanhVien) {}

    public record ThanhVienClientDTO(String maSv, String hoTen, String vaiTroThanhVien) {}

    public record DeTaiClientDTO(
            String maDeTai, String tenDeTai, String maSvChuNhiem, String maGvhd,
            String maKhoa, String trangThai, List<ThanhVienClientDTO> thanhVienList) {}
}
