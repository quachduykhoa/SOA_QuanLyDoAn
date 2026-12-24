package com.soa.detai.service;

import com.soa.common.util.TopicAuthUtils;
import com.soa.detai.dto.DeTaiDTOs.DotNghienCuuDTO;
import com.soa.detai.dto.DeTaiDTOs.TaoDotNghienCuuRequest;
import com.soa.detai.entity.DotNghienCuu;
import com.soa.detai.repository.DeTaiRepository;
import com.soa.detai.repository.DotNghienCuuRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class DotNghienCuuService {

    private static final Set<String> ALLOWED_STATUSES = Set.of("CHUAN_BI", "DANG_MO", "DONG");

    private final DotNghienCuuRepository dotRepository;
    private final DeTaiRepository deTaiRepository;

    public DotNghienCuuService(DotNghienCuuRepository dotRepository, DeTaiRepository deTaiRepository) {
        this.dotRepository = dotRepository;
        this.deTaiRepository = deTaiRepository;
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
            dto.tenGiaiDoanHienTai = "Chưa đến ngày mở đăng ký (" + d.getNgayMoDangKy() + ")";
        } else if (!today.isAfter(d.getHanDangKy())) {
            dto.giaiDoanHienTai = "DANG_KY";
            dto.tenGiaiDoanHienTai = "Giai đoạn 1: Đang mở đăng ký & lập nhóm đề tài (hạn " + d.getHanDangKy() + ")";
        } else if (!today.isAfter(d.getHanNopThuyetMinh())) {
            dto.giaiDoanHienTai = "NOP_THUYET_MINH";
            dto.tenGiaiDoanHienTai = "Giai đoạn 2: Nộp Bản thuyết minh (hạn " + d.getHanNopThuyetMinh() + ")";
        } else if (!today.isAfter(d.getHanChamDeCuong())) {
            dto.giaiDoanHienTai = "CHAM_DE_CUONG";
            dto.tenGiaiDoanHienTai = "Giai đoạn 3: Hội đồng thẩm định & chấm Đề cương (" + d.getTuNgayChamDeCuong() + " → " + d.getHanChamDeCuong() + ")";
        } else if (!today.isAfter(d.getHanNopBaoCao())) {
            dto.giaiDoanHienTai = "THUC_HIEN_NOP_BAO_CAO";
            dto.tenGiaiDoanHienTai = "Giai đoạn 4: Thực hiện nghiên cứu & nộp Báo cáo hoàn thành (hạn " + d.getHanNopBaoCao() + ")";
        } else if (!today.isAfter(d.getHanChamNghiemThu())) {
            dto.giaiDoanHienTai = "CHAM_NGHIEM_THU";
            dto.tenGiaiDoanHienTai = "Giai đoạn 5: Hội đồng chấm Bảo vệ & Nghiệm thu (" + d.getTuNgayChamNghiemThu() + " → " + d.getHanChamNghiemThu() + ")";
        } else {
            dto.giaiDoanHienTai = "HET_HAN";
            dto.tenGiaiDoanHienTai = "Đã kết thúc toàn bộ các mốc thời gian của Đợt (hạn cuối " + d.getHanChamNghiemThu() + ")";
        }
        return dto;
    }

    public List<DotNghienCuuDTO> getAllDot() {
        return dotRepository.findAllByOrderByNgayTaoDesc().stream().map(this::toDto).toList();
    }

    public DotNghienCuuDTO getDotHienTai() {
        return dotRepository.findFirstByTrangThaiOrderByNgayTaoDesc("DANG_MO").map(this::toDto).orElse(null);
    }

    public DotNghienCuuDTO getDotByMa(String maDot) {
        return toDto(findDot(maDot));
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DotNghienCuuDTO createDot(TaoDotNghienCuuRequest req, String authRole) {
        requireManager(authRole);
        validateDates(req);
        String maDot = (req.maDot() != null && !req.maDot().isBlank())
                ? req.maDot().trim().toUpperCase(Locale.ROOT)
                : TopicAuthUtils.nextCode("DOT", dotRepository.findAll().stream().map(DotNghienCuu::getMaDot).toList());
        if (dotRepository.existsByMaDot(maDot)) {
            throw new IllegalArgumentException("Mã Đợt NCKH đã tồn tại: " + maDot);
        }
        DotNghienCuu d = new DotNghienCuu();
        d.setMaDot(maDot);
        applyFields(d, req, normalizeStatus(req.trangThai()));
        return toDto(dotRepository.save(d));
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DotNghienCuuDTO updateDot(String maDot, TaoDotNghienCuuRequest req, String authRole) {
        requireManager(authRole);
        DotNghienCuu d = findDot(maDot);
        validateDates(req);
        String status = (req.trangThai() != null && !req.trangThai().isBlank())
                ? normalizeStatus(req.trangThai()) : d.getTrangThai();
        applyFields(d, req, status);
        return toDto(dotRepository.save(d));
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DotNghienCuuDTO setTrangThai(String maDot, String trangThai, String authRole) {
        requireManager(authRole);
        DotNghienCuu d = findDot(maDot);
        d.setTrangThai(normalizeStatus(trangThai));
        return toDto(dotRepository.save(d));
    }

    @Transactional
    public void deleteDot(String maDot, String authRole) {
        requireManager(authRole);
        DotNghienCuu d = findDot(maDot);
        if (deTaiRepository.existsByMaDot(maDot)) {
            throw new IllegalStateException("Không thể xóa Đợt NCKH " + maDot + " vì đã có đề tài thuộc đợt này (có thể chọn Đóng đợt thay vì xóa)");
        }
        dotRepository.delete(d);
    }

    private DotNghienCuu findDot(String maDot) {
        return dotRepository.findByMaDot(maDot)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy Đợt NCKH: " + maDot));
    }

    private void requireManager(String authRole) {
        if (!"QUAN_LY".equals(authRole)) {
            throw new SecurityException("Chỉ cán bộ Quản lý NCKH (QUAN_LY) mới có quyền quản trị Đợt NCKH");
        }
    }

    private String normalizeStatus(String raw) {
        if (raw == null || raw.isBlank()) return "DANG_MO";
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_STATUSES.contains(normalized)) {
            throw new IllegalArgumentException("Trạng thái Đợt NCKH không hợp lệ. Chỉ chấp nhận: " + ALLOWED_STATUSES);
        }
        return normalized;
    }

    private void validateDates(TaoDotNghienCuuRequest r) {
        if (r == null || r.tenDot() == null || r.tenDot().isBlank()) {
            throw new IllegalArgumentException("Tên Đợt NCKH không được để trống");
        }
        if (r.ngayMoDangKy() == null || r.hanDangKy() == null || r.hanNopThuyetMinh() == null
                || r.tuNgayChamDeCuong() == null || r.hanChamDeCuong() == null || r.hanNopBaoCao() == null
                || r.tuNgayChamNghiemThu() == null || r.hanChamNghiemThu() == null) {
            throw new IllegalArgumentException("Vui lòng nhập đầy đủ 8 mốc thời gian quy định của Đợt NCKH");
        }
        if (r.hanDangKy().isBefore(r.ngayMoDangKy())) throw new IllegalArgumentException("Hạn đăng ký phải >= ngày mở đăng ký");
        if (r.hanNopThuyetMinh().isBefore(r.hanDangKy())) throw new IllegalArgumentException("Hạn nộp thuyết minh phải >= hạn đăng ký");
        if (r.tuNgayChamDeCuong().isBefore(r.ngayMoDangKy())) throw new IllegalArgumentException("Ngày bắt đầu chấm đề cương phải >= ngày mở đăng ký");
        if (r.hanChamDeCuong().isBefore(r.tuNgayChamDeCuong())) throw new IllegalArgumentException("Hạn chấm đề cương phải >= ngày bắt đầu chấm đề cương");
        if (r.hanChamDeCuong().isBefore(r.hanNopThuyetMinh())) throw new IllegalArgumentException("Hạn chấm đề cương phải >= hạn nộp thuyết minh");
        if (r.hanNopBaoCao().isBefore(r.hanChamDeCuong())) throw new IllegalArgumentException("Hạn nộp báo cáo hoàn thành phải >= hạn chấm đề cương");
        if (r.hanChamNghiemThu().isBefore(r.tuNgayChamNghiemThu())) throw new IllegalArgumentException("Hạn chấm nghiệm thu phải >= ngày bắt đầu chấm nghiệm thu");
        if (r.hanChamNghiemThu().isBefore(r.hanNopBaoCao())) throw new IllegalArgumentException("Hạn chấm nghiệm thu phải >= hạn nộp báo cáo hoàn thành");
        if (r.tuNgayChamNghiemThu().isBefore(r.tuNgayChamDeCuong())) throw new IllegalArgumentException("Thời gian chấm nghiệm thu không được trước thời gian chấm đề cương");
    }

    private void applyFields(DotNghienCuu d, TaoDotNghienCuuRequest req, String status) {
        d.setTenDot(req.tenDot().trim());
        d.setMoTa(req.moTa() != null ? req.moTa().trim() : null);
        d.setNgayMoDangKy(req.ngayMoDangKy());
        d.setHanDangKy(req.hanDangKy());
        d.setHanNopThuyetMinh(req.hanNopThuyetMinh());
        d.setTuNgayChamDeCuong(req.tuNgayChamDeCuong());
        d.setHanChamDeCuong(req.hanChamDeCuong());
        d.setHanNopBaoCao(req.hanNopBaoCao());
        d.setTuNgayChamNghiemThu(req.tuNgayChamNghiemThu());
        d.setHanChamNghiemThu(req.hanChamNghiemThu());
        d.setMaKhoa(req.maKhoa() != null && !req.maKhoa().isBlank() ? req.maKhoa().trim().toUpperCase(Locale.ROOT) : null);
        d.setLoaiDot(req.loaiDot() != null && !req.loaiDot().isBlank() ? req.loaiDot().trim().toUpperCase(Locale.ROOT) : "SINH_VIEN");
        d.setTrangThai(status);
    }
}
