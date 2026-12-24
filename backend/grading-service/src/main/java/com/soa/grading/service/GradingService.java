package com.soa.grading.service;

import com.soa.grading.client.CouncilClient;
import com.soa.grading.client.DeTaiClient;
import com.soa.grading.client.StorageClient;
import com.soa.grading.dto.ApiResponse;
import com.soa.grading.dto.GradingDTOs.*;
import com.soa.grading.entity.Diem;
import com.soa.grading.repository.DiemRepository;
import com.soa.grading.service.interfaces.IGradingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class GradingService implements IGradingService {

    private static final Logger log = LoggerFactory.getLogger(GradingService.class);

    private final DiemRepository diemRepository;
    private final CouncilClient councilClient;
    private final DeTaiClient deTaiClient;
    private final StorageClient storageClient;

    public GradingService(DiemRepository diemRepository,
                          CouncilClient councilClient,
                          DeTaiClient deTaiClient,
                          StorageClient storageClient) {
        this.diemRepository = diemRepository;
        this.councilClient = councilClient;
        this.deTaiClient = deTaiClient;
        this.storageClient = storageClient;
    }

    private DiemDTO toDto(Diem d) {
        return new DiemDTO(
                d.getId(),
                d.getMaDeTai(),
                d.getMaGv(),
                d.getTenGv(),
                d.getLoaiDiem(),
                d.getDiemSo(),
                d.getNhanXet(),
                d.getNgayCham()
        );
    }

    private void validateScore(Double diemSo) {
        if (diemSo == null || Double.isNaN(diemSo) || Double.isInfinite(diemSo) || diemSo < 0.0 || diemSo > 10.0) {
            throw new IllegalArgumentException("Điểm số phải nằm trong khoảng từ 0.0 đến 10.0");
        }
    }

    private List<HoiDongClientDTO> fetchAllCouncils() {
        try {
            ApiResponse<List<HoiDongClientDTO>> res = councilClient.getAllHoiDong();
            return (res != null && res.getData() != null) ? res.getData() : List.of();
        } catch (Exception e) {
            log.warn("Không thể kiểm tra hội đồng: {}", e.getMessage());
            throw new IllegalStateException("Không thể kết nối đến council-service để xác thực hội đồng chấm điểm.");
        }
    }

    private String expectedCouncilTypeForGrade(String loaiDiem) {
        return "DE_CUONG".equals(loaiDiem) ? "DE_CUONG" : "BAO_VE_CHINH_THUC";
    }

    private boolean hasTopicCouncilOfType(List<HoiDongClientDTO> councils, String maDeTai, String expectedCouncilType) {
        return councils.stream()
                .filter(hd -> expectedCouncilType.equalsIgnoreCase(hd.getLoaiHoiDong()))
                .anyMatch(hd -> hd.getDeTaiList() != null
                        && hd.getDeTaiList().stream().anyMatch(dt -> maDeTai.equals(dt.getMaDeTai())));
    }

    private boolean isAssignedCouncilMemberForType(List<HoiDongClientDTO> councils, String maDeTai, String maGv, String expectedCouncilType) {
        return councils.stream()
                .filter(hd -> expectedCouncilType.equalsIgnoreCase(hd.getLoaiHoiDong()))
                .anyMatch(hd -> {
                    boolean hasTopic = hd.getDeTaiList() != null
                            && hd.getDeTaiList().stream().anyMatch(dt -> maDeTai.equals(dt.getMaDeTai()));
                    boolean hasLecturer = hd.getThanhVienList() != null
                            && hd.getThanhVienList().stream().anyMatch(tv -> maGv.equals(tv.getMaGv()));
                    return hasTopic && hasLecturer;
                });
    }

    private void verifyDocumentSubmittedForGradeType(String maDeTai, String loaiDiem) {
        HoSoStatusClientDTO status;
        try {
            ApiResponse<HoSoStatusClientDTO> res = storageClient.getHoSoStatus(maDeTai);
            status = (res != null && res.getData() != null) ? res.getData() : new HoSoStatusClientDTO();
        } catch (Exception e) {
            log.warn("Không thể kiểm tra hồ sơ tài liệu đề tài {}: {}", maDeTai, e.getMessage());
            throw new IllegalStateException("Không thể kết nối đến storage-service để kiểm tra bản thuyết minh / báo cáo hoàn thành.");
        }
        if ("DE_CUONG".equals(loaiDiem) && !status.isHasThuyetMinh()) {
            throw new IllegalStateException("Đề tài " + maDeTai
                    + " chưa nộp Bản thuyết minh (THUYET_MINH) nên Hội đồng chưa thể chấm điểm Đề cương.");
        }
        if ("BAO_VE".equals(loaiDiem) && !status.isHasBaoCaoNghiemThu()) {
            throw new IllegalStateException("Đề tài " + maDeTai
                    + " chưa nộp Báo cáo hoàn thành (BAO_CAO_NGHIEM_THU) nên Hội đồng chưa thể chấm điểm Bảo vệ.");
        }
    }

    private DeTaiClientDTO fetchTopicInfo(String maDeTai) {
        try {
            ApiResponse<DeTaiClientDTO> res = deTaiClient.getDeTaiByMa(maDeTai);
            if (res != null && res.getData() != null) {
                return res.getData();
            }
        } catch (Exception e) {
            log.warn("Không thể lấy thông tin đề tài {}: {}", maDeTai, e.getMessage());
            throw new IllegalStateException("Không thể kết nối đến detai-service để kiểm tra trạng thái đề tài.");
        }
        throw new IllegalArgumentException("Không tìm thấy đề tài: " + maDeTai);
    }

    private String normalizeLoaiDiem(String raw) {
        String normalized = (raw != null && !raw.isBlank()) ? raw.trim().toUpperCase() : "DE_CUONG";
        if (!"DE_CUONG".equals(normalized) && !"BAO_VE".equals(normalized)) {
            throw new IllegalArgumentException("Loại điểm chỉ hỗ trợ DE_CUONG hoặc BAO_VE");
        }
        return normalized;
    }

    private void ensureTopicOpenForGrading(DeTaiClientDTO dt) {
        String status = dt.getTrangThai();
        if ("DA_HUY".equals(status) || "CHO_HUY".equals(status) || "DA_NGHIEM_THU".equals(status)) {
            throw new IllegalStateException("Đề tài " + dt.getMaDeTai() + " đang ở trạng thái " + status + " nên đã khóa thay đổi điểm");
        }
    }

    private DotNghienCuuClientDTO fetchDot(String maDot) {
        try {
            ApiResponse<DotNghienCuuClientDTO> res = deTaiClient.getDotByMa(maDot);
            return res != null ? res.getData() : null;
        } catch (Exception e) {
            log.warn("Không thể kiểm tra thời gian chấm điểm của Đợt {}: {}", maDot, e.getMessage());
            throw new IllegalStateException("Không thể kết nối đến detai-service để kiểm tra thời gian chấm điểm Đợt NCKH.");
        }
    }

    private void checkTrongKhoangNgay(LocalDate today, LocalDate from, LocalDate to, String errMsg) {
        if ((from != null && today.isBefore(from)) || (to != null && today.isAfter(to))) {
            throw new IllegalStateException(errMsg);
        }
    }

    private void verifyGradingWindow(DeTaiClientDTO dt, String loaiDiem) {
        if (dt == null || dt.getMaDot() == null || dt.getMaDot().isBlank()) {
            return;
        }
        DotNghienCuuClientDTO dot = fetchDot(dt.getMaDot());
        if (dot == null) {
            return;
        }
        if ("DONG".equalsIgnoreCase(dot.getTrangThai())) {
            throw new IllegalStateException("Đợt NCKH " + dot.getMaDot() + " đã đóng, đã khóa điểm.");
        }
        if (!"DANG_MO".equalsIgnoreCase(dot.getTrangThai())) {
            throw new IllegalStateException("Đợt NCKH " + dot.getMaDot() + " hiện chưa mở (" + dot.getTrangThai() + ").");
        }
        LocalDate today = LocalDate.now();
        if ("DE_CUONG".equalsIgnoreCase(loaiDiem)) {
            checkTrongKhoangNgay(today, dot.getTuNgayChamDeCuong(), dot.getHanChamDeCuong(),
                    "Ngoài thời gian chấm điểm Đề cương / Thuyết minh của Đợt " + dot.getMaDot()
                            + " (quy định: " + dot.getTuNgayChamDeCuong() + " → " + dot.getHanChamDeCuong() + ").");
        }
        if ("BAO_VE".equalsIgnoreCase(loaiDiem)) {
            checkTrongKhoangNgay(today, dot.getTuNgayChamNghiemThu(), dot.getHanChamNghiemThu(),
                    "Ngoài thời gian chấm điểm Bảo vệ & Nghiệm thu của Đợt " + dot.getMaDot()
                            + " (quy định: " + dot.getTuNgayChamNghiemThu() + " → " + dot.getHanChamNghiemThu() + ").");
        }
    }

    private void verifyTopicStatusForGradeType(DeTaiClientDTO dt, String loaiDiem) {
        String status = dt.getTrangThai();
        if (status == null || status.isBlank()) {
            return;
        }
        ensureTopicOpenForGrading(dt);
        if ("BAO_VE".equalsIgnoreCase(loaiDiem) && "CHO_DUYET".equals(status)) {
            throw new IllegalStateException("Đề tài " + dt.getMaDeTai() + " chưa được duyệt triển khai (CHO_DUYET) nên chưa thể chấm điểm Bảo vệ — chỉ được chấm điểm Đề cương");
        }
        if ("DE_CUONG".equalsIgnoreCase(loaiDiem) && !"CHO_DUYET".equals(status)) {
            throw new IllegalStateException("Đề tài " + dt.getMaDeTai() + " đã được duyệt qua giai đoạn đề cương (" + status + ") nên chỉ được chấm điểm Bảo vệ");
        }
    }

    private void verifyIndependentCouncilGrader(List<HoiDongClientDTO> councils, DeTaiClientDTO topicInfo,
                                                String expectedCouncilType, String authRole, String authMaDinhDanh) {
        if (!"GIANG_VIEN".equals(authRole) || authMaDinhDanh == null || authMaDinhDanh.isBlank()) {
            throw new SecurityException("Separation of Duties: Chỉ giảng viên thuộc Hội đồng thẩm định mới có quyền nhập/sửa/xóa điểm (ADMIN và QUAN_LY chỉ được xem).");
        }
        if (topicInfo == null) {
            throw new IllegalArgumentException("Không tìm thấy thông tin đề tài để xác thực hội đồng.");
        }
        String maGv = authMaDinhDanh.trim();
        if (maGv.equals(topicInfo.getMaGvhd())) {
            throw new SecurityException("Vi phạm xung đột lợi ích (COI): Giảng viên hướng dẫn không được chấm điểm đề tài do chính mình hướng dẫn (" + topicInfo.getMaDeTai() + ").");
        }
        if (!isAssignedCouncilMemberForType(councils, topicInfo.getMaDeTai(), maGv, expectedCouncilType)) {
            throw new SecurityException("Bạn không thuộc Hội đồng đúng giai đoạn (" + expectedCouncilType + ") của đề tài " + topicInfo.getMaDeTai());
        }
    }

    private void checkHoiDongVaNguoiCham(DeTaiClientDTO topicInfo, String loaiDiem, String authRole, String authMaDinhDanh) {
        String expectedCouncilType = expectedCouncilTypeForGrade(loaiDiem);
        List<HoiDongClientDTO> councils = fetchAllCouncils();
        if (!hasTopicCouncilOfType(councils, topicInfo.getMaDeTai(), expectedCouncilType)) {
            throw new IllegalStateException("Đề tài " + topicInfo.getMaDeTai() + " chưa được gán vào Hội đồng "
                    + ("DE_CUONG".equals(loaiDiem)
                            ? "Thu bản thuyết minh (DE_CUONG)"
                            : "Thu bản hoàn thành & Nghiệm thu (BAO_VE_CHINH_THUC)")
                    + " nên chưa thể chấm điểm.");
        }
        verifyIndependentCouncilGrader(councils, topicInfo, expectedCouncilType, authRole, authMaDinhDanh);
    }

    private void checkSuaHoacXoaDiem(Diem d, String targetLoaiDiem, String authRole, String authMaDinhDanh, String errMsg) {
        if (!"GIANG_VIEN".equals(authRole) || authMaDinhDanh == null || !authMaDinhDanh.trim().equals(d.getMaGv())) {
            throw new SecurityException(errMsg);
        }
        DeTaiClientDTO topicInfo = fetchTopicInfo(d.getMaDeTai());
        verifyIndependentCouncilGrader(fetchAllCouncils(), topicInfo, expectedCouncilTypeForGrade(targetLoaiDiem), authRole, authMaDinhDanh);
        verifyTopicStatusForGradeType(topicInfo, targetLoaiDiem);
        verifyGradingWindow(topicInfo, targetLoaiDiem);
    }

    @Override
    @Transactional
    public DiemDTO nhapDiem(NhapDiemRequest req, String authRole, String authMaDinhDanh, String authName) {
        if (req == null || req.getMaDeTai() == null || req.getMaDeTai().isBlank()) {
            throw new IllegalArgumentException("Mã đề tài không được để trống");
        }
        String maDeTai = req.getMaDeTai().trim();
        validateScore(req.getDiemSo());
        String loaiDiem = normalizeLoaiDiem(req.getLoaiDiem());

        DeTaiClientDTO topicInfo = fetchTopicInfo(maDeTai);
        verifyTopicStatusForGradeType(topicInfo, loaiDiem);
        verifyGradingWindow(topicInfo, loaiDiem);
        verifyDocumentSubmittedForGradeType(maDeTai, loaiDiem);
        checkHoiDongVaNguoiCham(topicInfo, loaiDiem, authRole, authMaDinhDanh);

        String effectiveMaGv = authMaDinhDanh.trim();
        String effectiveTenGv = (authName != null && !authName.isBlank()) ? authName.trim() : req.getTenGv();

        if (diemRepository.existsByMaDeTaiAndMaGvAndLoaiDiem(maDeTai, effectiveMaGv, loaiDiem)) {
            throw new IllegalArgumentException("Giảng viên " + effectiveMaGv + " đã chấm điểm " + loaiDiem + " cho đề tài " + maDeTai);
        }
        Diem d = new Diem(maDeTai, effectiveMaGv, effectiveTenGv, loaiDiem, req.getDiemSo(), req.getNhanXet());
        return toDto(diemRepository.save(d));
    }

    @Override
    @Transactional
    public DiemDTO suaDiem(Long id, NhapDiemRequest req, String authRole, String authMaDinhDanh) {
        if (req == null) {
            throw new IllegalArgumentException("Dữ liệu cập nhật điểm không được để trống");
        }
        Diem d = diemRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy bản ghi điểm: " + id));
        String targetLoaiDiem = (req.getLoaiDiem() != null && !req.getLoaiDiem().isBlank())
                ? normalizeLoaiDiem(req.getLoaiDiem())
                : d.getLoaiDiem();

        checkSuaHoacXoaDiem(d, targetLoaiDiem, authRole, authMaDinhDanh,
                "Separation of Duties: Bạn chỉ có thể sửa phiếu điểm do chính mình chấm (ADMIN/QUAN_LY không được can thiệp điểm).");
        if (!targetLoaiDiem.equals(d.getLoaiDiem())
                && diemRepository.existsByMaDeTaiAndMaGvAndLoaiDiem(d.getMaDeTai(), d.getMaGv(), targetLoaiDiem)) {
            throw new IllegalArgumentException("Giảng viên " + d.getMaGv() + " đã chấm điểm " + targetLoaiDiem + " cho đề tài " + d.getMaDeTai());
        }

        if (req.getDiemSo() != null) {
            validateScore(req.getDiemSo());
            d.setDiemSo(req.getDiemSo());
        }
        if (req.getNhanXet() != null) d.setNhanXet(req.getNhanXet());
        d.setLoaiDiem(targetLoaiDiem);

        return toDto(diemRepository.save(d));
    }

    @Override
    @Transactional
    public void xoaDiem(Long id, String authRole, String authMaDinhDanh) {
        Diem d = diemRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy bản ghi điểm: " + id));
        checkSuaHoacXoaDiem(d, d.getLoaiDiem(), authRole, authMaDinhDanh,
                "Separation of Duties: Bạn chỉ có thể xóa phiếu điểm do chính mình chấm (ADMIN/QUAN_LY không được xóa điểm giảng viên).");
        diemRepository.delete(d);
    }

    @Override
    public List<DiemDTO> getDiemByDeTai(String maDeTai) {
        return diemRepository.findByMaDeTai(maDeTai).stream().map(this::toDto).collect(Collectors.toList());
    }

    @Override
    public DiemTrungBinhDTO tinhDiemTrungBinh(String maDeTai) {
        return tinhDiemTrungBinh(maDeTai, null);
    }

    private List<Diem> chonDanhSachDiem(List<Diem> list, String loaiDiem) {
        if (loaiDiem != null && !loaiDiem.isBlank()) {
            String normalizedType = normalizeLoaiDiem(loaiDiem);
            return list.stream()
                    .filter(d -> normalizedType.equalsIgnoreCase(d.getLoaiDiem()))
                    .collect(Collectors.toList());
        }
        List<Diem> defenseScores = list.stream()
                .filter(d -> "BAO_VE".equalsIgnoreCase(d.getLoaiDiem()))
                .collect(Collectors.toList());
        return !defenseScores.isEmpty() ? defenseScores : list;
    }

    private String xepLoaiDiem(double avg) {
        if (avg >= 9.0) return "XUAT_SAC";
        if (avg >= 8.0) return "GIOI";
        if (avg >= 7.0) return "KHA";
        if (avg >= 5.0) return "DAT";
        return "KHONG_DAT";
    }

    @Override
    public DiemTrungBinhDTO tinhDiemTrungBinh(String maDeTai, String loaiDiem) {
        List<Diem> list = diemRepository.findByMaDeTai(maDeTai);
        if (list.isEmpty()) {
            return new DiemTrungBinhDTO(maDeTai, 0.0, 0, "CHUA_CHAM");
        }
        List<Diem> targetScores = chonDanhSachDiem(list, loaiDiem);
        if (targetScores.isEmpty()) {
            return new DiemTrungBinhDTO(maDeTai, 0.0, 0, "CHUA_CHAM");
        }
        double sum = targetScores.stream().mapToDouble(Diem::getDiemSo).sum();
        double avg = Math.round((sum / targetScores.size()) * 100.0) / 100.0;
        return new DiemTrungBinhDTO(maDeTai, avg, targetScores.size(), xepLoaiDiem(avg));
    }
}
