package com.soa.detai.helper;

import com.soa.common.dto.ApiResponse;
import com.soa.common.util.TextNormalizer;
import com.soa.common.util.TopicAuthUtils;
import com.soa.detai.client.CouncilClient;
import com.soa.detai.client.GradingClient;
import com.soa.detai.client.StorageClient;
import com.soa.detai.client.UserClient;
import com.soa.detai.dto.DeTaiDTOs.*;
import com.soa.detai.entity.DangKy;
import com.soa.detai.entity.DeTai;
import com.soa.detai.entity.DotNghienCuu;
import com.soa.detai.repository.DangKyRepository;
import com.soa.detai.repository.DeTaiRepository;
import com.soa.detai.repository.DotNghienCuuRepository;
import feign.FeignException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Component
public class DeTaiRuleHelper {

    public static final Set<String> OPEN_FOR_REGISTRATION = Set.of("CHO_DUYET", "DA_DUYET", "DANG_THUC_HIEN");
    public static final Set<String> FINISHED_STATUSES = Set.of("DA_NGHIEM_THU", "DA_HUY", "TU_CHOI");
    public static final int MIN_COUNCIL_QUORUM = 2;
    public static final int MAX_MEMBERS_QNU = 5;
    public static final int MAX_SV_TOPICS_PER_GVHD = 2;

    private final DeTaiRepository deTaiRepository;
    private final DangKyRepository dangKyRepository;
    private final UserClient userClient;
    private final GradingClient gradingClient;
    private final StorageClient storageClient;
    private final CouncilClient councilClient;
    private final DotNghienCuuRepository dotRepository;

    @Autowired
    public DeTaiRuleHelper(DeTaiRepository deTaiRepository,
                           DangKyRepository dangKyRepository,
                           UserClient userClient,
                           GradingClient gradingClient,
                           StorageClient storageClient,
                           CouncilClient councilClient,
                           @Autowired(required = false) DotNghienCuuRepository dotRepository) {
        this.deTaiRepository = deTaiRepository;
        this.dangKyRepository = dangKyRepository;
        this.userClient = userClient;
        this.gradingClient = gradingClient;
        this.storageClient = storageClient;
        this.councilClient = councilClient;
        this.dotRepository = dotRepository;
    }

    public DeTai findTopicOrThrow(String maDeTai) {
        return deTaiRepository.findByMaDeTai(maDeTai)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đề tài: " + maDeTai));
    }

    public String resolveNewTopicCode(String requestedCode) {
        String code = (requestedCode != null && !requestedCode.isBlank())
                ? requestedCode.trim().toUpperCase(Locale.ROOT)
                : TopicAuthUtils.nextCode("DT", deTaiRepository.findAll().stream().map(DeTai::getMaDeTai).toList());
        if (deTaiRepository.existsByMaDeTai(code)) {
            throw new IllegalArgumentException("Mã đề tài đã tồn tại: " + code);
        }
        return code;
    }

    public String resolveLeaderForCreate(TaoDeTaiRequest req, String authRole, String authMaDinhDanh) {
        String maSv = req.maSvChuNhiem();
        if ("SINH_VIEN".equals(authRole) && authMaDinhDanh != null && !authMaDinhDanh.isBlank()) {
            if (maSv != null && !maSv.isBlank() && !authMaDinhDanh.equals(maSv.trim())) {
                throw new SecurityException("Không được phép tạo đề tài mạo danh mã sinh viên khác");
            }
            return authMaDinhDanh.trim();
        }
        return (maSv != null && !maSv.isBlank()) ? maSv.trim() : null;
    }

    public String resolveAdvisorForCreate(TaoDeTaiRequest req, String authRole, String authMaDinhDanh) {
        if ("GIANG_VIEN".equals(authRole) && authMaDinhDanh != null && !authMaDinhDanh.isBlank()) {
            return authMaDinhDanh.trim();
        }
        return req.maGvhd();
    }

    public String resolveTopicType(String requestedType, String authRole) {
        String type = "SINH_VIEN";
        if (!"SINH_VIEN".equals(authRole) && requestedType != null && !requestedType.isBlank()) {
            type = requestedType.trim().toUpperCase(Locale.ROOT);
        }
        if (!"SINH_VIEN".equals(type) && !"GIANG_VIEN".equals(type)) {
            throw new IllegalArgumentException("Loại đề tài chỉ hỗ trợ SINH_VIEN hoặc GIANG_VIEN");
        }
        return type;
    }

    public String resolveFaculty(String requestedFaculty, String authMaKhoa) {
        if (requestedFaculty != null && !requestedFaculty.isBlank()) return requestedFaculty.trim().toUpperCase(Locale.ROOT);
        if (authMaKhoa != null && !authMaKhoa.isBlank()) return authMaKhoa.trim().toUpperCase(Locale.ROOT);
        return "CNTT";
    }

    public void validateCreateInput(TaoDeTaiRequest req, String maGvhd, double budget, int maxMembers) {
        if (req == null || req.tenDeTai() == null || req.tenDeTai().isBlank()) {
            throw new IllegalArgumentException("Tên đề tài không được để trống");
        }
        if (req.linhVuc() == null || req.linhVuc().isBlank()) {
            throw new IllegalArgumentException("Vui lòng chọn lĩnh vực nghiên cứu cho đề tài");
        }
        if (req.moTa() == null || req.moTa().isBlank()) {
            throw new IllegalArgumentException("Vui lòng nhập mô tả đề tài đầy đủ trước khi đăng ký");
        }
        if (maGvhd == null || maGvhd.isBlank()) {
            throw new IllegalArgumentException("Vui lòng chọn giảng viên hướng dẫn cho đề tài");
        }
        if (budget <= 0) {
            throw new IllegalArgumentException("Kinh phí dự kiến phải lớn hơn 0");
        }
        if (maxMembers < 1 || maxMembers > MAX_MEMBERS_QNU) {
            throw new IllegalArgumentException("Số lượng thành viên tối đa phải từ 1 đến " + MAX_MEMBERS_QNU + " (theo TT 26/2021/TT-BGDĐT)");
        }
        kiemTraTrungTenDeTai(req.tenDeTai(), null);
    }

    public void kiemTraTrungTenDeTai(String tenDeTai, String excludeMaDeTai) {
        if (tenDeTai == null || tenDeTai.isBlank()) return;
        String target = TextNormalizer.normalizeVietnamese(tenDeTai).replaceAll("\\s+", " ").trim();
        for (DeTai existing : deTaiRepository.findAll()) {
            if ("DA_HUY".equals(existing.getTrangThai()) || "TU_CHOI".equals(existing.getTrangThai())) continue;
            if (excludeMaDeTai != null && excludeMaDeTai.equalsIgnoreCase(existing.getMaDeTai())) continue;
            String norm = TextNormalizer.normalizeVietnamese(existing.getTenDeTai()).replaceAll("\\s+", " ").trim();
            if (target.equals(norm)) {
                throw new IllegalArgumentException("Tên đề tài đã tồn tại trong hệ thống (" + existing.getMaDeTai() + "), vui lòng đặt tên khác");
            }
        }
    }

    public String resolveOpenCycleCode(String requestedMaDot) {
        if (dotRepository == null) return null;
        DotNghienCuu cycle = (requestedMaDot != null && !requestedMaDot.isBlank())
                ? dotRepository.findByMaDot(requestedMaDot.trim())
                        .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy Đợt NCKH: " + requestedMaDot))
                : dotRepository.findFirstByTrangThaiOrderByNgayTaoDesc("DANG_MO")
                        .orElseThrow(() -> new IllegalStateException("Hiện chưa có Đợt NCKH nào đang mở."));
        checkCycleWindow(cycle, "DANG_KY");
        return cycle.getMaDot();
    }

    public DotNghienCuu findCycleForTopic(DeTai dt) {
        if (dotRepository == null) return null;
        if (dt != null && dt.getMaDot() != null && !dt.getMaDot().isBlank()) {
            return dotRepository.findByMaDot(dt.getMaDot()).orElse(null);
        }
        return dotRepository.findFirstByTrangThaiOrderByNgayTaoDesc("DANG_MO").orElse(null);
    }

    public void checkCycleWindow(DotNghienCuu dot, String stage) {
        if (dot == null) return;
        if ("DONG".equalsIgnoreCase(dot.getTrangThai())) {
            throw new IllegalStateException("Đợt NCKH " + dot.getMaDot() + " (" + dot.getTenDot() + ") đã đóng.");
        }
        if (!"DANG_MO".equalsIgnoreCase(dot.getTrangThai())) {
            throw new IllegalStateException("Đợt NCKH " + dot.getMaDot() + " hiện chưa mở (" + dot.getTrangThai() + ").");
        }
        LocalDate today = LocalDate.now();
        switch (stage) {
            case "DANG_KY" -> requireWithinDates(today, dot.getNgayMoDangKy(), dot.getHanDangKy(),
                    "Ngoài thời gian đăng ký Đợt " + dot.getMaDot() + " (" + dot.getNgayMoDangKy() + " → " + dot.getHanDangKy() + ").");
            case "CHAM_DE_CUONG" -> requireWithinDates(today, dot.getTuNgayChamDeCuong(), dot.getHanChamDeCuong(),
                    "Ngoài thời gian chấm Đề cương Đợt " + dot.getMaDot() + " (" + dot.getTuNgayChamDeCuong() + " → " + dot.getHanChamDeCuong() + ").");
            case "NOP_BAO_CAO" -> requireWithinDates(today, dot.getNgayMoDangKy(), dot.getHanNopBaoCao(),
                    "Ngoài thời gian nộp Báo cáo hoàn thành Đợt " + dot.getMaDot() + " (" + dot.getNgayMoDangKy() + " → " + dot.getHanNopBaoCao() + ").");
            case "CHAM_NGHIEM_THU" -> requireWithinDates(today, dot.getTuNgayChamNghiemThu(), dot.getHanChamNghiemThu(),
                    "Ngoài thời gian chấm Nghiệm thu Đợt " + dot.getMaDot() + " (" + dot.getTuNgayChamNghiemThu() + " → " + dot.getHanChamNghiemThu() + ").");
            default -> {}
        }
    }

    public void checkAdvisorQuota(String maGvhd, String loaiDeTai, String maDot, String excludeMaDeTai) {
        if ("GIANG_VIEN".equalsIgnoreCase(loaiDeTai) || maGvhd == null || maGvhd.isBlank()) return;
        String gvhd = maGvhd.trim();
        long active = deTaiRepository.findByMaGvhd(gvhd).stream()
                .filter(t -> excludeMaDeTai == null || !excludeMaDeTai.equals(t.getMaDeTai()))
                .filter(t -> !"GIANG_VIEN".equalsIgnoreCase(t.getLoaiDeTai()))
                .filter(t -> !FINISHED_STATUSES.contains(t.getTrangThai()))
                .filter(t -> maDot == null || maDot.equalsIgnoreCase(t.getMaDot()))
                .count();
        if (active >= MAX_SV_TOPICS_PER_GVHD) {
            throw new IllegalStateException("Giảng viên " + gvhd + " đã đạt định mức tối đa "
                    + MAX_SV_TOPICS_PER_GVHD + " đề tài SV trong đợt này (theo TT 26/2021/TT-BGDĐT).");
        }
    }

    public void checkActiveStudent(String maSv) {
        ApiResponse<SinhVienClientDTO> res;
        try {
            res = userClient.getSinhVienByMa(maSv);
        } catch (FeignException.NotFound e) {
            throw new IllegalArgumentException("Không tìm thấy sinh viên trong hệ thống: " + maSv);
        } catch (Exception e) {
            throw new IllegalStateException("Không thể kết nối đến user-service để xác thực sinh viên: " + e.getMessage());
        }
        if (res == null || res.data() == null || !"DANG_HOC".equals(res.data().trangThai())) {
            throw new IllegalArgumentException("Sinh viên không hợp lệ hoặc đã bị khóa");
        }
    }

    public DeTai timDeTaiDangLamCuaSv(String maSv, String excludeMaDeTai) {
        if (maSv == null || maSv.isBlank()) return null;
        List<DangKy> regs = dangKyRepository.findByMaSv(maSv.trim());
        if (regs == null || regs.isEmpty()) return null;
        Set<String> codes = regs.stream()
                .filter(dk -> "XAC_NHAN".equals(dk.getTrangThai()) || "CHO_DUYET".equals(dk.getTrangThai()))
                .map(DangKy::getMaDeTai)
                .filter(code -> code != null && (excludeMaDeTai == null || !excludeMaDeTai.equals(code)))
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (codes.isEmpty()) return null;
        return deTaiRepository.findByMaDeTaiIn(codes).stream()
                .filter(dt -> !FINISHED_STATUSES.contains(dt.getTrangThai()))
                .findFirst()
                .orElse(null);
    }

    public void checkAdvisorOrManager(DeTai dt, String authRole, String authMaDinhDanh, String errorMessage) {
        if ("QUAN_LY".equals(authRole)) return;
        if ("GIANG_VIEN".equals(authRole) && authMaDinhDanh != null && authMaDinhDanh.equals(dt.getMaGvhd())) return;
        throw new SecurityException(errorMessage);
    }

    public boolean canManageTopic(DeTai dt, String authRole, String authMaDinhDanh) {
        if ("QUAN_LY".equals(authRole)) return true;
        if (authMaDinhDanh == null || authMaDinhDanh.isBlank()) return false;
        if ("GIANG_VIEN".equals(authRole)) return authMaDinhDanh.equals(dt.getMaGvhd());
        if ("SINH_VIEN".equals(authRole)) {
            if (authMaDinhDanh.equals(dt.getMaSvChuNhiem())) return true;
            return dangKyRepository.findByMaSvAndMaDeTai(authMaDinhDanh, dt.getMaDeTai())
                    .map(dk -> "XAC_NHAN".equals(dk.getTrangThai())
                            && ("DAI_DIEN".equals(dk.getVaiTroThanhVien()) || "CHU_NHIEM".equals(dk.getVaiTroThanhVien())))
                    .orElse(false);
        }
        return false;
    }

    public void kiemTraMoDangKy(DeTai dt) {
        if ("GIANG_VIEN".equalsIgnoreCase(dt.getLoaiDeTai())) {
            throw new IllegalStateException("Đề tài cấp Giảng viên không mở cho sinh viên đăng ký tham gia");
        }
        if (!OPEN_FOR_REGISTRATION.contains(dt.getTrangThai())) {
            throw new IllegalStateException("Đề tài hiện không mở đăng ký (trạng thái: " + dt.getTrangThai() + ")");
        }
        if (dt.getSoLuongHienTai() >= dt.getSoLuongToiDa()) {
            throw new IllegalStateException("Đề tài đã đủ số lượng thành viên tối đa");
        }
    }

    public HoSoStatusClientDTO fetchDocumentStatus(String maDeTai) {
        try {
            ApiResponse<HoSoStatusClientDTO> res = storageClient.getHoSoStatus(maDeTai);
            return (res != null && res.data() != null) ? res.data() : new HoSoStatusClientDTO(maDeTai, false, false, false, 0, 0, 0);
        } catch (Exception e) {
            throw new IllegalStateException("Không thể kiểm tra hồ sơ tài liệu từ storage-service: " + e.getMessage());
        }
    }

    public double tinhDiemHoiDong(DeTai dt, String cycleStage, String councilType,
                                                String gradeType, String gradeLabel,
                                                String authRole, String authMaDinhDanh) {
        checkCycleWindow(findCycleForTopic(dt), cycleStage);
        boolean isManager = "QUAN_LY".equals(authRole);
        if (!isManager) {
            if (!"GIANG_VIEN".equals(authRole) || authMaDinhDanh == null || authMaDinhDanh.isBlank()) {
                throw new SecurityException("Chỉ thành viên Hội đồng độc lập hoặc cán bộ Quản lý NCKH mới có quyền " + gradeLabel);
            }
            if (authMaDinhDanh.equals(dt.getMaGvhd())) {
                throw new SecurityException("Vi phạm xung đột lợi ích (COI): Giảng viên hướng dẫn không được tự xét duyệt hoặc nghiệm thu đề tài của chính mình.");
            }
        }

        List<HoiDongClientDTO> councils = findMatchingCouncils(dt.getMaDeTai(), councilType);
        if (!isManager && councils.stream().noneMatch(hd -> hd.thanhVienList().stream().anyMatch(tv -> authMaDinhDanh.equals(tv.maGv())))) {
            throw new SecurityException("Chỉ thành viên Hội đồng " + gradeLabel + " độc lập hoặc cán bộ Quản lý NCKH mới có quyền thực hiện");
        }

        kiemTraHoSoXetDuyet(dt, councilType);
        if (councils.isEmpty()) {
            throw new IllegalStateException("Đề tài " + dt.getMaDeTai() + " chưa được gán vào Hội đồng (" + councilType + ").");
        }
        Set<String> activeMembers = councils.stream()
                .flatMap(hd -> hd.thanhVienList().stream())
                .map(ThanhVienHoiDongClientDTO::maGv)
                .filter(m -> m != null && !m.isBlank())
                .collect(java.util.stream.Collectors.toSet());
        return tinhDiemTrungBinhHd(dt, gradeType, gradeLabel, activeMembers);
    }

    private List<HoiDongClientDTO> findMatchingCouncils(String maDeTai, String councilType) {
        try {
            ApiResponse<List<HoiDongClientDTO>> res = councilClient.getAllHoiDong();
            return (res != null && res.data() != null ? res.data() : List.<HoiDongClientDTO>of()).stream()
                    .filter(hd -> councilType.equalsIgnoreCase(hd.loaiHoiDong()))
                    .filter(hd -> hd.deTaiList().stream().anyMatch(p -> maDeTai.equals(p.maDeTai())))
                    .toList();
        } catch (Exception e) {
            throw new IllegalStateException("Không thể kiểm tra hội đồng từ council-service: " + e.getMessage());
        }
    }

    private void kiemTraHoSoXetDuyet(DeTai dt, String councilType) {
        boolean isProposal = "DE_CUONG".equals(councilType);
        if (isProposal) {
            if (!"CHO_DUYET".equals(dt.getTrangThai())) {
                throw new IllegalStateException("Chỉ có thể xét duyệt thuyết minh cho đề tài đang ở trạng thái CHO_DUYET");
            }
        } else {
            if (FINISHED_STATUSES.contains(dt.getTrangThai()) || "CHO_HUY".equals(dt.getTrangThai())) {
                throw new IllegalStateException("Đề tài đã kết thúc hoặc đang chờ hủy: " + dt.getTrangThai());
            }
            if ("CHO_DUYET".equals(dt.getTrangThai())) {
                throw new IllegalStateException("Đề tài chưa được duyệt triển khai nên chưa thể nghiệm thu");
            }
        }
        HoSoStatusClientDTO hoSo = fetchDocumentStatus(dt.getMaDeTai());
        if (isProposal && !hoSo.hasThuyetMinh()) {
            throw new IllegalStateException("Đề tài " + dt.getMaDeTai() + " chưa nộp bản thuyết minh (THUYET_MINH).");
        }
        if (!isProposal && !hoSo.hasBaoCaoNghiemThu()) {
            throw new IllegalStateException("Đề tài " + dt.getMaDeTai() + " chưa nộp báo cáo nghiệm thu (BAO_CAO_NGHIEM_THU).");
        }
    }

    private double tinhDiemTrungBinhHd(DeTai dt, String gradeType, String gradeLabel, Set<String> activeMembers) {
        ApiResponse<List<DiemClientDTO>> diemRes;
        try {
            diemRes = gradingClient.getDiemByDeTai(dt.getMaDeTai());
        } catch (Exception e) {
            throw new IllegalStateException("Không thể kiểm tra điểm " + gradeLabel + " từ grading-service: " + e.getMessage());
        }
        List<DiemClientDTO> valid = (diemRes != null && diemRes.data() != null ? diemRes.data() : List.<DiemClientDTO>of()).stream()
                .filter(s -> gradeType.equalsIgnoreCase(s.loaiDiem()) && s.diemSo() != null)
                .filter(s -> s.maGv() != null && !s.maGv().isBlank() && !s.maGv().equals(dt.getMaGvhd()))
                .filter(s -> activeMembers.contains(s.maGv()))
                .toList();
        long distinctGraders = valid.stream().map(DiemClientDTO::maGv).distinct().count();
        if (distinctGraders < MIN_COUNCIL_QUORUM) {
            throw new IllegalStateException("Đề tài " + dt.getMaDeTai() + " cần tối thiểu " + MIN_COUNCIL_QUORUM
                    + " phiếu chấm " + gradeLabel + " độc lập từ Hội đồng (hiện có " + distinctGraders + " phiếu hợp lệ).");
        }
        double rawAvg = valid.stream().mapToDouble(DiemClientDTO::diemSo).average().orElse(0.0);
        return Math.round(rawAvg * 100.0) / 100.0;
    }

    private void requireWithinDates(LocalDate today, LocalDate start, LocalDate end, String message) {
        if (today.isBefore(start) || today.isAfter(end)) {
            throw new IllegalStateException(message);
        }
    }

    public void applyReviewDecision(DeTai dt, boolean chapNhan, String lyDo, double avg) {
        if (chapNhan) {
            if (avg < 5.0) throw new IllegalStateException("Điểm trung bình Đề cương đạt " + avg + " (< 5.0 — KHÔNG ĐẠT) nên không thể duyệt đề tài.");
            dt.setTrangThai("DA_DUYET");
            dt.setLyDoTuChoi(null);
            return;
        }
        if (avg >= 5.0) throw new IllegalStateException("Điểm trung bình Đề cương đạt " + avg + " (>= 5.0 — ĐẠT) nên chỉ Không chấp nhận khi ĐTB < 5.0.");
        dt.setTrangThai("TU_CHOI");
        dt.setLyDoTuChoi((lyDo != null && !lyDo.isBlank()) ? lyDo.trim() : "ĐTB Đề cương đạt " + avg + " (< 5.0) — Hội đồng thuyết minh không chấp nhận");
    }

    public boolean xuLyHuyDeTai(DeTai dt) {
        if (FINISHED_STATUSES.contains(dt.getTrangThai())) {
            throw new IllegalStateException("Không thể hủy đề tài đã nghiệm thu, đã hủy hoặc bị từ chối");
        }
        if ("CHO_HUY".equals(dt.getTrangThai())) {
            throw new IllegalStateException("Đề tài đã được đặt lịch hủy sau 24 giờ rồi");
        }
        if ("CHO_DUYET".equals(dt.getTrangThai())) {
            dt.setTrangThai("DA_HUY");
            dt.setTrangThaiTruocHuy(null);
            dt.setHuyHenLuc(null);
            return true;
        }
        dt.setTrangThaiTruocHuy(dt.getTrangThai());
        dt.setTrangThai("CHO_HUY");
        dt.setHuyHenLuc(java.time.LocalDateTime.now().plusHours(24));
        return false;
    }

    public void checkStudentCanRegister(String maSv, String maDeTai, Optional<DangKy> existingOpt) {
        if (existingOpt.isPresent()) {
            String st = existingOpt.get().getTrangThai();
            if ("XAC_NHAN".equals(st)) throw new IllegalStateException("Sinh viên đã là thành viên của đề tài này rồi");
            if ("CHO_DUYET".equals(st)) throw new IllegalStateException("Sinh viên đã gửi yêu cầu tham gia đề tài này và đang chờ duyệt");
        }
        DeTai unfinished = timDeTaiDangLamCuaSv(maSv, maDeTai);
        if (unfinished != null) {
            throw new IllegalStateException("Bạn đã đăng ký tham gia đề tài " + unfinished.getMaDeTai()
                    + " (" + unfinished.getTrangThai() + "). Chỉ được đăng ký đề tài mới sau khi nghiệm thu đề tài cũ!");
        }
        checkActiveStudent(maSv);
    }

    public void applyMemberApproval(DeTai dt, DangKy dk, boolean chapNhan) {
        if (!"CHO_DUYET".equals(dk.getTrangThai())) {
            throw new IllegalStateException("Yêu cầu này đã được xử lý trước đó (" + dk.getTrangThai() + ")");
        }
        if (!chapNhan) {
            dk.setTrangThai("TU_CHOI");
            return;
        }
        if (!OPEN_FOR_REGISTRATION.contains(dt.getTrangThai())) {
            throw new IllegalStateException("Đề tài hiện không ở trạng thái cho phép duyệt thêm thành viên (" + dt.getTrangThai() + ")");
        }
        if (dt.getSoLuongHienTai() >= dt.getSoLuongToiDa()) {
            throw new IllegalStateException("Đề tài đã đủ số lượng thành viên tối đa, không thể duyệt thêm");
        }
        DeTai activeOther = timDeTaiDangLamCuaSv(dk.getMaSv(), dt.getMaDeTai());
        if (activeOther != null) {
            throw new IllegalStateException("Sinh viên " + dk.getMaSv() + " đã tham gia đề tài khác (" + activeOther.getMaDeTai() + ")");
        }
        dk.setTrangThai("XAC_NHAN");
        if (dt.getMaSvChuNhiem() == null || dt.getMaSvChuNhiem().isBlank()) {
            dk.setVaiTroThanhVien("CHU_NHIEM");
            dt.setMaSvChuNhiem(dk.getMaSv());
        }
        dt.setSoLuongHienTai((dt.getSoLuongHienTai() != null ? dt.getSoLuongHienTai() : 0) + 1);
    }

    public void chuyenQuyenDaiDien(DeTai dt, List<DangKy> members, String maSv) {
        DangKy target = members.stream()
                .filter(m -> maSv.trim().equals(m.getMaSv()) && "XAC_NHAN".equals(m.getTrangThai()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Sinh viên " + maSv + " chưa phải thành viên chính thức của đề tài " + dt.getMaDeTai()));
        for (DangKy m : members) {
            if ("DAI_DIEN".equals(m.getVaiTroThanhVien()) || "CHU_NHIEM".equals(m.getVaiTroThanhVien())) {
                m.setVaiTroThanhVien("THANH_VIEN");
                dangKyRepository.save(m);
            }
        }
        target.setVaiTroThanhVien("DAI_DIEN");
        target.setRutHenLuc(null);
        dangKyRepository.save(target);
        dt.setMaSvChuNhiem(target.getMaSv());
    }

    public void checkCanCancelRegistration(DangKy dk, DeTai dt, String authRole, String authMaSv) {
        boolean allowed = "QUAN_LY".equals(authRole)
                || ("GIANG_VIEN".equals(authRole) && dt != null && authMaSv != null && authMaSv.equals(dt.getMaGvhd()))
                || ("SINH_VIEN".equals(authRole) && authMaSv != null && authMaSv.equals(dk.getMaSv()));
        if (!allowed) throw new SecurityException("Bạn không có quyền hủy lượt đăng ký này");
        if ("CHU_NHIEM".equals(dk.getVaiTroThanhVien()) || "DAI_DIEN".equals(dk.getVaiTroThanhVien())) {
            throw new IllegalStateException("Người đại diện / chủ nhiệm đề tài không thể tự rút đăng ký; hãy liên hệ GVHD để chuyển quyền đại diện trước");
        }
        if ("SINH_VIEN".equals(authRole) && "XAC_NHAN".equals(dk.getTrangThai())) {
            throw new IllegalStateException("Thành viên chính thức không thể tự hủy đăng ký; hãy liên hệ GVHD hoặc Quản lý.");
        }
    }

    public List<DeTai> fetchTopicsByFilter(String trangThai, String maKhoa) {
        String khoa = TopicAuthUtils.isBlank(maKhoa) ? null : maKhoa.trim().toUpperCase(Locale.ROOT);
        if (!TopicAuthUtils.isBlank(trangThai)) {
            List<DeTai> list = deTaiRepository.findByTrangThai(trangThai);
            return khoa == null ? list : list.stream().filter(dt -> khoa.equalsIgnoreCase(dt.getMaKhoa())).toList();
        }
        return khoa != null ? deTaiRepository.findByMaKhoa(khoa) : deTaiRepository.findAll();
    }

    public List<DeTai> fetchStudentTopics(String maSv) {
        Set<String> codes = dangKyRepository.findByMaSv(maSv).stream()
                .filter(dk -> "XAC_NHAN".equals(dk.getTrangThai()))
                .map(DangKy::getMaDeTai).collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
        return codes.isEmpty() ? List.of() : deTaiRepository.findByMaDeTaiIn(codes);
    }

    public void requireNotAdminForCreate(String authRole) {
        if ("ADMIN".equals(authRole)) {
            throw new SecurityException("Separation of Duties: Quản trị viên IT (ADMIN) không được tạo đề tài NCKH");
        }
    }

    public void requireCanManageTopic(DeTai dt, String role, String maUser, String message) {
        if (!canManageTopic(dt, role, maUser)) throw new SecurityException(message);
    }

    public void checkCanUpdate(DeTai dt, String role, String maUser) {
        requireCanManageTopic(dt, role, maUser,
                "Chỉ chủ nhiệm/đại diện đề tài, GVHD của đề tài hoặc quản lý mới được sửa thông tin đề tài");
        if (FINISHED_STATUSES.contains(dt.getTrangThai())) {
            throw new IllegalStateException("Không thể sửa đề tài đã nghiệm thu hoặc đã hủy");
        }
    }

    public void checkCanDelete(DeTai dt, String role, String maUser) {
        requireCanManageTopic(dt, role, maUser,
                "Chỉ giảng viên hướng dẫn, quản lý hoặc SV chủ nhiệm/đại diện mới có quyền xóa đề tài này");
        if (!"QUAN_LY".equals(role) && !"DA_HUY".equals(dt.getTrangThai()) && !"TU_CHOI".equals(dt.getTrangThai())) {
            throw new IllegalStateException(
                    "Chỉ có thể xóa vĩnh viễn đề tài sau khi đã hủy (DA_HUY) hoặc không được chấp nhận (TU_CHOI)");
        }
    }

    public void checkCanSubmitReport(DeTai dt, String role, String maUser) {
        checkCycleWindow(findCycleForTopic(dt), "NOP_BAO_CAO");
        requireCanManageTopic(dt, role, maUser,
                "Chỉ SV chủ nhiệm/đại diện, GVHD hoặc quản lý mới được gửi báo cáo hoàn thành đề tài");
        if (!"DA_DUYET".equals(dt.getTrangThai()) && !"DANG_THUC_HIEN".equals(dt.getTrangThai())) {
            throw new IllegalStateException(
                    "Chỉ đề tài đang ở trạng thái DA_DUYET hoặc DANG_THUC_HIEN mới có thể nộp báo cáo nghiệm thu");
        }
        if (!fetchDocumentStatus(dt.getMaDeTai()).hasBaoCaoNghiemThu()) {
            throw new IllegalStateException("Đề tài " + dt.getMaDeTai()
                    + " chưa có tệp Báo cáo nghiệm thu (BAO_CAO_NGHIEM_THU). Vui lòng upload ở mục Tài liệu trước.");
        }
    }

    public void checkPassingDefense(double avg) {
        if (avg < 5.0) {
            throw new IllegalStateException("Điểm trung bình Bảo vệ đạt " + avg
                    + " (< 5.0 — KHÔNG ĐẠT) nên không thể xác nhận nghiệm thu hoàn thành.");
        }
    }

    public void checkCanCancelTopic(DeTai dt, String role, String maUser) {
        boolean isPendingOwner = "CHO_DUYET".equals(dt.getTrangThai()) && canManageTopic(dt, role, maUser);
        if (!isPendingOwner) {
            checkAdvisorOrManager(dt, role, maUser,
                    "Chỉ giảng viên hướng dẫn, quản lý hoặc SV chủ nhiệm (khi đề tài đang chờ duyệt) mới có quyền hủy đề tài này");
        }
    }

    public void restoreFromCancel(DeTai dt, String role, String maUser) {
        checkAdvisorOrManager(dt, role, maUser,
                "Chỉ giảng viên hướng dẫn hoặc cán bộ Quản lý mới có quyền bỏ lịch hủy 24h của đề tài này");
        if (!"CHO_HUY".equals(dt.getTrangThai())) {
            throw new IllegalStateException("Đề tài hiện không nằm trong trạng thái chờ hủy 24 giờ");
        }
        String restored = TopicAuthUtils.isBlank(dt.getTrangThaiTruocHuy()) ? "CHO_DUYET" : dt.getTrangThaiTruocHuy();
        dt.setTrangThai(restored);
        dt.setTrangThaiTruocHuy(null);
        dt.setHuyHenLuc(null);
    }

    public void checkCanExtend(DeTai dt) {
        if (!"DA_DUYET".equals(dt.getTrangThai()) && !"DANG_THUC_HIEN".equals(dt.getTrangThai())) {
            throw new IllegalStateException("Chỉ có thể gia hạn đề tài đang triển khai hoặc đã duyệt");
        }
    }

    public void checkCanAssignRep(DeTai dt, String maSv, String role, String maUser) {
        TopicAuthUtils.requireText(maSv, "Vui lòng chọn mã sinh viên làm đại diện nhóm");
        if (FINISHED_STATUSES.contains(dt.getTrangThai())) {
            throw new IllegalStateException("Không thể đổi đại diện cho đề tài đã kết thúc (" + dt.getTrangThai() + ")");
        }
        checkAdvisorOrManager(dt, role, maUser,
                "Chỉ giảng viên hướng dẫn của đề tài hoặc quản lý mới được phân công người đại diện nhóm");
    }

    public void validateRegisterRequest(DangKyRequest req) {
        if (req == null || TopicAuthUtils.isBlank(req.maDeTai()) || TopicAuthUtils.isBlank(req.maSv())) {
            throw new IllegalArgumentException("Mã đề tài và mã sinh viên không được để trống");
        }
    }

    public DangKy findRegistrationInTopic(String maDeTai, Long dangKyId, String notFoundMsg, String mismatchMsg) {
        DangKy dk = dangKyRepository.findById(dangKyId)
                .orElseThrow(() -> new IllegalArgumentException(notFoundMsg + dangKyId));
        if (!maDeTai.equals(dk.getMaDeTai())) throw new IllegalArgumentException(mismatchMsg + maDeTai);
        return dk;
    }

    public void checkCanKickMember(DangKy dk) {
        if ("CHU_NHIEM".equals(dk.getVaiTroThanhVien()) || "DAI_DIEN".equals(dk.getVaiTroThanhVien())) {
            throw new IllegalStateException(
                    "Không thể kick người đại diện / chủ nhiệm nhóm; GVHD hãy chuyển quyền đại diện trước");
        }
    }

    public void giamSoLuongThanhVien(DeTai dt, DangKy dk) {
        if ("XAC_NHAN".equals(dk.getTrangThai()) && dt != null
                && dt.getSoLuongHienTai() != null && dt.getSoLuongHienTai() > 0) {
            dt.setSoLuongHienTai(dt.getSoLuongHienTai() - 1);
            deTaiRepository.save(dt);
        }
    }

    public String reviewTitle(String maDeTai, boolean accepted) {
        return accepted
                ? "Đề tài " + maDeTai + " đã được duyệt triển khai"
                : "Đề tài " + maDeTai + " chưa đạt duyệt thuyết minh";
    }

    public String reviewContent(boolean accepted, double avg, String lyDo) {
        return accepted
                ? "Hội đồng đã chấp nhận đề tài (ĐTB: " + avg + "). Bạn đã có thể mở bảng Công việc & Chat nhóm."
                : "Lý do: " + lyDo;
    }
}
