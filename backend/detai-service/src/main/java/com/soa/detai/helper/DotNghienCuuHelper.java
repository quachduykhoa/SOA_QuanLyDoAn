package com.soa.detai.helper;

import com.soa.common.util.TopicAuthUtils;
import com.soa.detai.dto.DeTaiDTOs.DotNghienCuuDTO;
import com.soa.detai.dto.DeTaiDTOs.TaoDotNghienCuuRequest;
import com.soa.detai.entity.DotNghienCuu;
import com.soa.detai.repository.DeTaiRepository;
import com.soa.detai.repository.DotNghienCuuRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Locale;
import java.util.Set;

@Component
public class DotNghienCuuHelper {

    public static final Set<String> ALLOWED_STATUSES = Set.of("CHUAN_BI", "DANG_MO", "DONG");

    public String normalizeStatus(String raw) {
        if (raw == null || raw.isBlank()) return "DANG_MO";
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_STATUSES.contains(normalized)) {
            throw new IllegalArgumentException("Trạng thái Đợt NCKH không hợp lệ. Chỉ chấp nhận: " + ALLOWED_STATUSES);
        }
        return normalized;
    }

    public void validateDates(TaoDotNghienCuuRequest r) {
        if (r == null || r.tenDot() == null || r.tenDot().isBlank()) {
            throw new IllegalArgumentException("Tên Đợt NCKH không được để trống");
        }
        if (r.ngayMoDangKy() == null || r.hanChamNghiemThu() == null) {
            throw new IllegalArgumentException("Vui lòng nhập đầy đủ ngày bắt đầu và ngày kết thúc của Đợt NCKH");
        }
        if (r.hanChamNghiemThu().isBefore(r.ngayMoDangKy())) {
            throw new IllegalArgumentException("Ngày kết thúc phải lớn hơn hoặc bằng ngày bắt đầu");
        }
    }

    public DotNghienCuu prepareNewDot(TaoDotNghienCuuRequest req, DotNghienCuuRepository repo) {
        validateDates(req);
        String maDot = TopicAuthUtils.isBlank(req.maDot())
                ? TopicAuthUtils.nextCode("DOT", repo.findAll().stream().map(DotNghienCuu::getMaDot).toList())
                : req.maDot().trim().toUpperCase(Locale.ROOT);
        if (repo.existsByMaDot(maDot)) {
            throw new IllegalArgumentException("Mã Đợt NCKH đã tồn tại: " + maDot);
        }
        DotNghienCuu d = new DotNghienCuu();
        d.setMaDot(maDot);
        applyFields(d, req, normalizeStatus(req.trangThai()));
        return d;
    }

    public DotNghienCuu prepareUpdatedDot(DotNghienCuu d, TaoDotNghienCuuRequest req) {
        validateDates(req);
        String status = TopicAuthUtils.isBlank(req.trangThai())
                ? d.getTrangThai() : normalizeStatus(req.trangThai());
        applyFields(d, req, status);
        return d;
    }

    public void checkCanDelete(String maDot, DeTaiRepository deTaiRepo) {
        if (deTaiRepo.existsByMaDot(maDot)) {
            throw new IllegalStateException("Không thể xóa Đợt NCKH " + maDot
                    + " vì đã có đề tài thuộc đợt này (có thể chọn Đóng đợt thay vì xóa)");
        }
    }

    public void applyFields(DotNghienCuu d, TaoDotNghienCuuRequest req, String status) {
        LocalDate start = req.ngayMoDangKy();
        LocalDate end = req.hanChamNghiemThu();
        d.setTenDot(req.tenDot().trim());
        d.setMoTa(req.moTa() != null ? req.moTa().trim() : null);
        d.setNgayMoDangKy(start);
        d.setHanDangKy(req.hanDangKy() != null ? req.hanDangKy() : end);
        d.setHanNopThuyetMinh(req.hanNopThuyetMinh() != null ? req.hanNopThuyetMinh() : end);
        d.setTuNgayChamDeCuong(req.tuNgayChamDeCuong() != null ? req.tuNgayChamDeCuong() : start);
        d.setHanChamDeCuong(req.hanChamDeCuong() != null ? req.hanChamDeCuong() : end);
        d.setHanNopBaoCao(req.hanNopBaoCao() != null ? req.hanNopBaoCao() : end);
        d.setTuNgayChamNghiemThu(req.tuNgayChamNghiemThu() != null ? req.tuNgayChamNghiemThu() : start);
        d.setHanChamNghiemThu(end);
        d.setMaKhoa(req.maKhoa() != null && !req.maKhoa().isBlank() ? req.maKhoa().trim().toUpperCase(Locale.ROOT) : null);
        d.setLoaiDot(req.loaiDot() != null && !req.loaiDot().isBlank() ? req.loaiDot().trim().toUpperCase(Locale.ROOT) : "SINH_VIEN");
        d.setTrangThai(status);
    }

    public DotNghienCuuDTO toDto(DotNghienCuu d) {
        DotNghienCuuDTO dto = new DotNghienCuuDTO();
        dto.id = d.getId();
        dto.maDot = d.getMaDot();
        dto.tenDot = d.getTenDot();
        dto.moTa = d.getMoTa();
        dto.ngayMoDangKy = d.getNgayMoDangKy();
        dto.hanDangKy = d.getHanDangKy();
        dto.hanNopThuyetMinh = d.getHanNopThuyetMinh();
        dto.tuNgayChamDeCuong = d.getTuNgayChamDeCuong();
        dto.hanChamDeCuong = d.getHanChamDeCuong();
        dto.hanNopBaoCao = d.getHanNopBaoCao();
        dto.tuNgayChamNghiemThu = d.getTuNgayChamNghiemThu();
        dto.hanChamNghiemThu = d.getHanChamNghiemThu();
        dto.trangThai = d.getTrangThai();
        dto.maKhoa = d.getMaKhoa();
        dto.loaiDot = d.getLoaiDot();
        dto.ngayTao = d.getNgayTao();

        LocalDate today = LocalDate.now();
        boolean open = "DANG_MO".equalsIgnoreCase(d.getTrangThai());
        dto.choPhepDangKy = open && !today.isBefore(d.getNgayMoDangKy()) && !today.isAfter(d.getHanDangKy());
        dto.choPhepNopThuyetMinh = open && !today.isBefore(d.getNgayMoDangKy()) && !today.isAfter(d.getHanNopThuyetMinh());
        dto.choPhepChamDeCuong = open && !today.isBefore(d.getTuNgayChamDeCuong()) && !today.isAfter(d.getHanChamDeCuong());
        dto.choPhepNopBaoCao = open && !today.isBefore(d.getNgayMoDangKy()) && !today.isAfter(d.getHanNopBaoCao());
        dto.choPhepChamNghiemThu = open && !today.isBefore(d.getTuNgayChamNghiemThu()) && !today.isAfter(d.getHanChamNghiemThu());

        if ("DONG".equalsIgnoreCase(d.getTrangThai())) {
            dto.giaiDoanHienTai = "DA_DONG";
            dto.tenGiaiDoanHienTai = "Đợt NCKH đã đóng";
        } else if ("CHUAN_BI".equalsIgnoreCase(d.getTrangThai()) || today.isBefore(d.getNgayMoDangKy())) {
            dto.giaiDoanHienTai = "CHUA_MO";
            dto.tenGiaiDoanHienTai = "Chưa mở (" + d.getNgayMoDangKy() + ")";
        } else if (!today.isAfter(d.getHanChamNghiemThu())) {
            dto.giaiDoanHienTai = "DANG_MO";
            dto.tenGiaiDoanHienTai = "Đang mở (" + d.getNgayMoDangKy() + " → " + d.getHanChamNghiemThu() + ")";
        } else {
            dto.giaiDoanHienTai = "HET_HAN";
            dto.tenGiaiDoanHienTai = "Đã hết hạn (" + d.getHanChamNghiemThu() + ")";
        }
        return dto;
    }
}
