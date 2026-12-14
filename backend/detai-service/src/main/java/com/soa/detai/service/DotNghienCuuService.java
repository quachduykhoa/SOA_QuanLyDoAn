package com.soa.detai.service;

import com.soa.detai.dto.DeTaiDTOs.DotNghienCuuDTO;
import com.soa.detai.dto.DeTaiDTOs.TaoDotNghienCuuRequest;
import com.soa.detai.entity.DotNghienCuu;
import com.soa.detai.repository.DeTaiRepository;
import com.soa.detai.repository.DotNghienCuuRepository;
import com.soa.detai.service.interfaces.IDotNghienCuuService;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class DotNghienCuuService implements IDotNghienCuuService {

    private static final Set<String> ALLOWED_STATUSES = Set.of("CHUAN_BI", "DANG_MO", "DONG");

    private final DotNghienCuuRepository dotRepository;
    private final DeTaiRepository deTaiRepository;

    public DotNghienCuuService(DotNghienCuuRepository dotRepository, DeTaiRepository deTaiRepository) {
        this.dotRepository = dotRepository;
        this.deTaiRepository = deTaiRepository;
    }

    public DotNghienCuuDTO toDto(DotNghienCuu d) {
        DotNghienCuuDTO dto = new DotNghienCuuDTO();
        dto.setId(d.getId());
        dto.setMaDot(d.getMaDot());
        dto.setTenDot(d.getTenDot());
        dto.setMoTa(d.getMoTa());
        dto.setNgayMoDangKy(d.getNgayMoDangKy());
        dto.setHanDangKy(d.getHanDangKy());
        dto.setHanNopThuyetMinh(d.getHanNopThuyetMinh());
        dto.setTuNgayChamDeCuong(d.getTuNgayChamDeCuong());
        dto.setHanChamDeCuong(d.getHanChamDeCuong());
        dto.setHanNopBaoCao(d.getHanNopBaoCao());
        dto.setTuNgayChamNghiemThu(d.getTuNgayChamNghiemThu());
        dto.setHanChamNghiemThu(d.getHanChamNghiemThu());
        dto.setTrangThai(d.getTrangThai());
        dto.setNgayTao(d.getNgayTao());

        LocalDate today = LocalDate.now();
        boolean isOpen = "DANG_MO".equalsIgnoreCase(d.getTrangThai());
        boolean regOpen = isOpen && !today.isBefore(d.getNgayMoDangKy()) && !today.isAfter(d.getHanDangKy());
        boolean outlineUploadOpen = isOpen && !today.isBefore(d.getNgayMoDangKy()) && !today.isAfter(d.getHanNopThuyetMinh());
        boolean outlineGradeOpen = isOpen && !today.isBefore(d.getTuNgayChamDeCuong()) && !today.isAfter(d.getHanChamDeCuong());
        boolean reportUploadOpen = isOpen && !today.isBefore(d.getNgayMoDangKy()) && !today.isAfter(d.getHanNopBaoCao());
        boolean defenseGradeOpen = isOpen && !today.isBefore(d.getTuNgayChamNghiemThu()) && !today.isAfter(d.getHanChamNghiemThu());

        dto.setChoPhepDangKy(regOpen);
        dto.setChoPhepNopThuyetMinh(outlineUploadOpen);
        dto.setChoPhepChamDeCuong(outlineGradeOpen);
        dto.setChoPhepNopBaoCao(reportUploadOpen);
        dto.setChoPhepChamNghiemThu(defenseGradeOpen);

        String phaseCode;
        String phaseLabel;
        if ("DONG".equalsIgnoreCase(d.getTrangThai())) {
            phaseCode = "DA_DONG";
            phaseLabel = "Đợt NCKH đã đóng";
        } else if ("CHUAN_BI".equalsIgnoreCase(d.getTrangThai()) || today.isBefore(d.getNgayMoDangKy())) {
            phaseCode = "CHUA_MO";
            phaseLabel = "Chưa đến ngày mở đăng ký (" + d.getNgayMoDangKy() + ")";
        } else if (!today.isAfter(d.getHanDangKy())) {
            phaseCode = "DANG_KY";
            phaseLabel = "Giai đoạn 1: Đang mở đăng ký & lập nhóm đề tài (hạn " + d.getHanDangKy() + ")";
        } else if (!today.isAfter(d.getHanNopThuyetMinh())) {
            phaseCode = "NOP_THUYET_MINH";
            phaseLabel = "Giai đoạn 2: Nộp Bản thuyết minh (hạn " + d.getHanNopThuyetMinh() + ")";
        } else if (!today.isAfter(d.getHanChamDeCuong())) {
            phaseCode = "CHAM_DE_CUONG";
            phaseLabel = "Giai đoạn 3: Hội đồng thẩm định & chấm Đề cương (" + d.getTuNgayChamDeCuong() + " → " + d.getHanChamDeCuong() + ")";
        } else if (!today.isAfter(d.getHanNopBaoCao())) {
            phaseCode = "THUC_HIEN_NOP_BAO_CAO";
            phaseLabel = "Giai đoạn 4: Thực hiện nghiên cứu & nộp Báo cáo hoàn thành (hạn " + d.getHanNopBaoCao() + ")";
        } else if (!today.isAfter(d.getHanChamNghiemThu())) {
            phaseCode = "CHAM_NGHIEM_THU";
            phaseLabel = "Giai đoạn 5: Hội đồng chấm Bảo vệ & Nghiệm thu (" + d.getTuNgayChamNghiemThu() + " → " + d.getHanChamNghiemThu() + ")";
        } else {
            phaseCode = "HET_HAN";
            phaseLabel = "Đã kết thúc toàn bộ các mốc thời gian của Đợt (hạn cuối " + d.getHanChamNghiemThu() + ")";
        }
        dto.setGiaiDoanHienTai(phaseCode);
        dto.setTenGiaiDoanHienTai(phaseLabel);
        return dto;
    }

    private void validateDates(TaoDotNghienCuuRequest req) {
        if (req == null || req.getTenDot() == null || req.getTenDot().isBlank()) {
            throw new IllegalArgumentException("Tên Đợt NCKH không được để trống");
        }
        if (req.getNgayMoDangKy() == null || req.getHanDangKy() == null
                || req.getHanNopThuyetMinh() == null
                || req.getTuNgayChamDeCuong() == null || req.getHanChamDeCuong() == null
                || req.getHanNopBaoCao() == null
                || req.getTuNgayChamNghiemThu() == null || req.getHanChamNghiemThu() == null) {
            throw new IllegalArgumentException("Vui lòng nhập đầy đủ 8 mốc thời gian quy định của Đợt NCKH");
        }
        if (req.getHanDangKy().isBefore(req.getNgayMoDangKy())) {
            throw new IllegalArgumentException("Hạn đăng ký phải lớn hơn hoặc bằng ngày mở đăng ký");
        }
        if (req.getHanNopThuyetMinh().isBefore(req.getHanDangKy())) {
            throw new IllegalArgumentException("Hạn nộp bản thuyết minh phải lớn hơn hoặc bằng hạn đăng ký đề tài");
        }
        if (req.getTuNgayChamDeCuong().isBefore(req.getNgayMoDangKy())) {
            throw new IllegalArgumentException("Ngày bắt đầu chấm đề cương không được trước ngày mở đăng ký");
        }
        if (req.getHanChamDeCuong().isBefore(req.getTuNgayChamDeCuong())) {
            throw new IllegalArgumentException("Hạn chấm đề cương phải lớn hơn hoặc bằng ngày bắt đầu chấm đề cương");
        }
        if (req.getHanChamDeCuong().isBefore(req.getHanNopThuyetMinh())) {
            throw new IllegalArgumentException("Hạn chấm đề cương phải sau hoặc bằng hạn nộp bản thuyết minh");
        }
        if (req.getHanNopBaoCao().isBefore(req.getHanChamDeCuong())) {
            throw new IllegalArgumentException("Hạn nộp báo cáo hoàn thành phải sau hoặc bằng hạn chấm duyệt đề cương");
        }
        if (req.getHanChamNghiemThu().isBefore(req.getTuNgayChamNghiemThu())) {
            throw new IllegalArgumentException("Hạn chấm nghiệm thu phải lớn hơn hoặc bằng ngày bắt đầu chấm nghiệm thu");
        }
        if (req.getHanChamNghiemThu().isBefore(req.getHanNopBaoCao())) {
            throw new IllegalArgumentException("Hạn chấm nghiệm thu phải sau hoặc bằng hạn nộp báo cáo hoàn thành");
        }
        if (req.getTuNgayChamNghiemThu().isBefore(req.getTuNgayChamDeCuong())) {
            throw new IllegalArgumentException("Thời gian chấm nghiệm thu không được trước thời gian chấm đề cương");
        }
    }

    private String generateNextMaDot() {
        int maxNum = 0;
        for (DotNghienCuu existing : dotRepository.findAll()) {
            String code = existing.getMaDot();
            if (code != null && code.toUpperCase(Locale.ROOT).matches("^DOT\\d+$")) {
                try {
                    int n = Integer.parseInt(code.substring(3));
                    if (n > maxNum) maxNum = n;
                } catch (NumberFormatException ignored) {}
            }
        }
        int next = maxNum + 1;
        String candidate = next < 10 ? "DOT0" + next : "DOT" + next;
        while (dotRepository.existsByMaDot(candidate)) {
            next++;
            candidate = next < 10 ? "DOT0" + next : "DOT" + next;
        }
        return candidate;
    }

    private void closeOtherOpenCycles(String exceptMaDot) {
        for (DotNghienCuu other : dotRepository.findByTrangThai("DANG_MO")) {
            if (exceptMaDot == null || !exceptMaDot.equals(other.getMaDot())) {
                other.setTrangThai("DONG");
                dotRepository.save(other);
            }
        }
    }

    private String normalizeStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            return "DANG_MO";
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_STATUSES.contains(normalized)) {
            throw new IllegalArgumentException("Trạng thái Đợt NCKH không hợp lệ. Chỉ chấp nhận: " + ALLOWED_STATUSES);
        }
        return normalized;
    }

    @Override
    public List<DotNghienCuuDTO> getAllDot() {
        return dotRepository.findAllByOrderByNgayTaoDesc().stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    public DotNghienCuuDTO getDotHienTai() {
        return dotRepository.findFirstByTrangThaiOrderByNgayTaoDesc("DANG_MO")
                .map(this::toDto)
                .orElse(null);
    }

    @Override
    public DotNghienCuuDTO getDotByMa(String maDot) {
        return dotRepository.findByMaDot(maDot)
                .map(this::toDto)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy Đợt NCKH: " + maDot));
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DotNghienCuuDTO createDot(TaoDotNghienCuuRequest req) {
        validateDates(req);
        String maDot = (req.getMaDot() != null && !req.getMaDot().isBlank())
                ? req.getMaDot().trim().toUpperCase(Locale.ROOT)
                : generateNextMaDot();
        if (dotRepository.existsByMaDot(maDot)) {
            throw new IllegalArgumentException("Mã Đợt NCKH đã tồn tại: " + maDot);
        }

        String status = normalizeStatus(req.getTrangThai());
        if ("DANG_MO".equals(status)) {
            closeOtherOpenCycles(null);
        }

        DotNghienCuu d = new DotNghienCuu();
        d.setMaDot(maDot);
        applyFields(d, req, status);
        return toDto(dotRepository.save(d));
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DotNghienCuuDTO updateDot(String maDot, TaoDotNghienCuuRequest req) {
        DotNghienCuu d = dotRepository.findByMaDot(maDot)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy Đợt NCKH: " + maDot));
        validateDates(req);
        String status = req.getTrangThai() != null && !req.getTrangThai().isBlank()
                ? normalizeStatus(req.getTrangThai())
                : d.getTrangThai();
        if ("DANG_MO".equals(status)) {
            closeOtherOpenCycles(maDot);
        }
        applyFields(d, req, status);
        return toDto(dotRepository.save(d));
    }

    private void applyFields(DotNghienCuu d, TaoDotNghienCuuRequest req, String status) {
        d.setTenDot(req.getTenDot().trim());
        d.setMoTa(req.getMoTa() != null ? req.getMoTa().trim() : null);
        d.setNgayMoDangKy(req.getNgayMoDangKy());
        d.setHanDangKy(req.getHanDangKy());
        d.setHanNopThuyetMinh(req.getHanNopThuyetMinh());
        d.setTuNgayChamDeCuong(req.getTuNgayChamDeCuong());
        d.setHanChamDeCuong(req.getHanChamDeCuong());
        d.setHanNopBaoCao(req.getHanNopBaoCao());
        d.setTuNgayChamNghiemThu(req.getTuNgayChamNghiemThu());
        d.setHanChamNghiemThu(req.getHanChamNghiemThu());
        d.setTrangThai(status);
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DotNghienCuuDTO moDot(String maDot) {
        DotNghienCuu d = dotRepository.findByMaDot(maDot)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy Đợt NCKH: " + maDot));
        closeOtherOpenCycles(maDot);
        d.setTrangThai("DANG_MO");
        return toDto(dotRepository.save(d));
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DotNghienCuuDTO dongDot(String maDot) {
        DotNghienCuu d = dotRepository.findByMaDot(maDot)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy Đợt NCKH: " + maDot));
        d.setTrangThai("DONG");
        return toDto(dotRepository.save(d));
    }

    @Override
    @Transactional
    public void deleteDot(String maDot) {
        DotNghienCuu d = dotRepository.findByMaDot(maDot)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy Đợt NCKH: " + maDot));
        if (deTaiRepository.existsByMaDot(maDot)) {
            throw new IllegalStateException("Không thể xóa Đợt NCKH " + maDot + " vì đã có đề tài thuộc đợt này (có thể chọn Đóng đợt thay vì xóa)");
        }
        dotRepository.delete(d);
    }
}
