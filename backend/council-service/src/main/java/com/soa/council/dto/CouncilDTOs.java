package com.soa.council.dto;

import java.time.LocalDate;
import java.util.List;

public class CouncilDTOs {

    public record HoiDongDTO(
            String maHoiDong,
            String tenHoiDong,
            String loaiHoiDong,
            String maDot,
            String maKhoa,
            LocalDate ngayHop,
            String diaDiem,
            String trangThai,
            List<ThanhVienHoiDongDTO> thanhVienList,
            List<PhanCongDeTaiDTO> deTaiList) {
        public List<ThanhVienHoiDongDTO> getThanhVien() { return thanhVienList; }
        public List<PhanCongDeTaiDTO> getDeTaiPhanCong() { return deTaiList; }
    }

    public record ThanhVienHoiDongDTO(Long id, String maHoiDong, String maGv, String tenGv, String vaiTro) {}

    public record PhanCongDeTaiDTO(Long id, String maHoiDong, String maDeTai, String tenDeTai) {}

    public record TaoHoiDongRequest(
            String maHoiDong, String tenHoiDong, String loaiHoiDong,
            String maDot, String maKhoa, LocalDate ngayHop, String diaDiem) {}

    public record PhanCongGVRequest(String maGv, String tenGv, String vaiTro) {}

    public record GanDeTaiRequest(String maDeTai, String tenDeTai) {}
}
