package com.soa.storage.dto;

import org.springframework.core.io.Resource;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class StorageDTOs {

    public record FileDownload(String fileName, Resource resource) {}

    public record BieuMauDTO(
            Long id, String maMau, String tieuDe, String moTa,
            String tenFile, Long kichThuoc, String nguoiDang, LocalDateTime ngayCapNhat) {}

    public record TaiLieuDTO(
            Long id, String maDeTai, String tenFile, String duongDan, String loaiTaiLieu,
            Long kichThuoc, String nguoiUpload, String cheDoXem, List<String> danhSachNguoiXem,
            boolean coQuyenSua, LocalDateTime ngayUpload) {
        public TaiLieuDTO {
            danhSachNguoiXem = danhSachNguoiXem != null ? danhSachNguoiXem : List.of();
        }
    }

    public record CapNhatQuyenXemRequest(String cheDoXem, List<String> danhSachNguoiXem) {}

    public record ThanhVienClientDTO(String maSv, String hoTen, String vaiTroThanhVien) {}

    public record DeTaiClientDTO(
            String maDeTai, String tenDeTai, String trangThai, String maSvChuNhiem,
            String maGvhd, String maDot, String maKhoa, List<ThanhVienClientDTO> thanhVienList) {}

    public record ThanhVienHoiDongClientDTO(String maGv, String vaiTro) {}

    public record PhanCongDeTaiClientDTO(String maDeTai) {}

    public record HoiDongClientDTO(
            String maHoiDong, String loaiHoiDong,
            List<ThanhVienHoiDongClientDTO> thanhVienList,
            List<PhanCongDeTaiClientDTO> deTaiList) {}

    public record HoSoDeTaiStatusDTO(
            String maDeTai, boolean hasThuyetMinh, boolean hasBaoCaoTienDo, boolean hasBaoCaoNghiemThu,
            long thuyetMinhCount, long baoCaoTienDoCount, long baoCaoNghiemThuCount) {
        public HoSoDeTaiStatusDTO(String maDeTai, long thuyetMinhCount, long baoCaoTienDoCount, long baoCaoNghiemThuCount) {
            this(maDeTai, thuyetMinhCount > 0, baoCaoTienDoCount > 0, baoCaoNghiemThuCount > 0,
                    thuyetMinhCount, baoCaoTienDoCount, baoCaoNghiemThuCount);
        }
    }

    public record DotNghienCuuClientDTO(
            String maDot, String tenDot, String trangThai,
            LocalDate ngayMoDangKy, LocalDate hanNopThuyetMinh, LocalDate hanNopBaoCao) {}
}
