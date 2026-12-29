package com.soa.grading.helper;

import com.soa.common.dto.ApiResponse;
import com.soa.common.util.TopicAuthUtils;
import com.soa.grading.client.CouncilClient;
import com.soa.grading.client.DeTaiClient;
import com.soa.grading.client.StorageClient;
import com.soa.grading.dto.GradingDTOs.*;
import com.soa.grading.entity.Diem;
import com.soa.grading.repository.DiemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

@Component
public class GradingHelper {

    private static final Logger log = LoggerFactory.getLogger(GradingHelper.class);

    private final CouncilClient councilClient;
    private final DeTaiClient deTaiClient;
    private final StorageClient storageClient;

    public GradingHelper(CouncilClient councilClient, DeTaiClient deTaiClient, StorageClient storageClient) {
        this.councilClient = councilClient;
        this.deTaiClient = deTaiClient;
        this.storageClient = storageClient;
    }

    public void checkValidScore(Double diemSo) {
        if (diemSo == null || Double.isNaN(diemSo) || Double.isInfinite(diemSo) || diemSo < 0.0 || diemSo > 10.0) {
            throw new IllegalArgumentException("Điểm số phải nằm trong khoảng từ 0.0 đến 10.0");
        }
    }

    public String rankScore(double avg) {
        if (avg >= 9.0) return "XUAT_SAC";
        if (avg >= 8.0) return "GIOI";
        if (avg >= 7.0) return "KHA";
        if (avg >= 5.0) return "DAT";
        return "KHONG_DAT";
    }

    public DiemDTO toDto(Diem d) {
        return new DiemDTO(d.getId(), d.getMaDeTai(), d.getMaGv(), d.getTenGv(),
                d.getLoaiDiem(), d.getDiemSo(), d.getNhanXet(), d.getNgayCham());
    }

    public String normalizeGradeType(String raw) {
        String normalized = (raw != null && !raw.isBlank()) ? raw.trim().toUpperCase() : "DE_CUONG";
        if (!"DE_CUONG".equals(normalized) && !"BAO_VE".equals(normalized)) {
            throw new IllegalArgumentException("Loại điểm chỉ hỗ trợ DE_CUONG hoặc BAO_VE");
        }
        return normalized;
    }

    public DeTaiClientDTO fetchTopicInfo(String maDeTai) {
        try {
            ApiResponse<DeTaiClientDTO> res = deTaiClient.getDeTaiByMa(maDeTai);
            if (res != null && res.data() != null) return res.data();
        } catch (Exception e) {
            log.warn("Không thể lấy thông tin đề tài {}: {}", maDeTai, e.getMessage());
            throw new IllegalStateException("Không thể kết nối đến detai-service để kiểm tra trạng thái đề tài.");
        }
        throw new IllegalArgumentException("Không tìm thấy đề tài: " + maDeTai);
    }

    public void kiemTraHanChamDiem(DeTaiClientDTO dt, String loaiDiem) {
        String status = dt.trangThai();
        if (status != null && !status.isBlank()) {
            if ("DA_HUY".equals(status) || "CHO_HUY".equals(status)
                    || "DA_NGHIEM_THU".equals(status) || "TU_CHOI".equals(status)) {
                throw new IllegalStateException("Đề tài " + dt.maDeTai() + " đang ở trạng thái " + status + " nên đã khóa thay đổi điểm");
            }
            if ("BAO_VE".equals(loaiDiem) && "CHO_DUYET".equals(status)) {
                throw new IllegalStateException("Đề tài " + dt.maDeTai() + " chưa được duyệt triển khai (CHO_DUYET) nên chưa thể chấm điểm Bảo vệ — chỉ được chấm điểm Đề cương");
            }
            if ("DE_CUONG".equals(loaiDiem) && !"CHO_DUYET".equals(status)) {
                throw new IllegalStateException("Đề tài " + dt.maDeTai() + " đã được duyệt qua giai đoạn đề cương (" + status + ") nên chỉ được chấm điểm Bảo vệ");
            }
        }
        if (dt.maDot() == null || dt.maDot().isBlank()) return;
        DotNghienCuuClientDTO dot;
        try {
            ApiResponse<DotNghienCuuClientDTO> res = deTaiClient.getDotByMa(dt.maDot());
            dot = res != null ? res.data() : null;
        } catch (Exception e) {
            log.warn("Không thể kiểm tra thời gian chấm điểm của Đợt {}: {}", dt.maDot(), e.getMessage());
            throw new IllegalStateException("Không thể kết nối đến detai-service để kiểm tra thời gian chấm điểm Đợt NCKH.");
        }
        if (dot == null) return;
        if ("DONG".equalsIgnoreCase(dot.trangThai())) {
            throw new IllegalStateException("Đợt NCKH " + dot.maDot() + " đã đóng, đã khóa điểm.");
        }
        if (!"DANG_MO".equalsIgnoreCase(dot.trangThai())) {
            throw new IllegalStateException("Đợt NCKH " + dot.maDot() + " hiện chưa mở (" + dot.trangThai() + ").");
        }
        LocalDate today = LocalDate.now();
        LocalDate from = "DE_CUONG".equals(loaiDiem) ? dot.tuNgayChamDeCuong() : dot.tuNgayChamNghiemThu();
        LocalDate to = "DE_CUONG".equals(loaiDiem) ? dot.hanChamDeCuong() : dot.hanChamNghiemThu();
        if ((from != null && today.isBefore(from)) || (to != null && today.isAfter(to))) {
            String label = "DE_CUONG".equals(loaiDiem) ? "Đề cương / Thuyết minh" : "Bảo vệ & Nghiệm thu";
            throw new IllegalStateException("Ngoài thời gian chấm điểm " + label + " của Đợt " + dot.maDot() + " (quy định: " + from + " → " + to + ").");
        }
    }

    public void checkScoreOwner(String ownerMaGv, String authRole, String authMaDinhDanh, String errMsg) {
        if (!"GIANG_VIEN".equals(authRole) || authMaDinhDanh == null || !authMaDinhDanh.trim().equals(ownerMaGv)) {
            throw new SecurityException(errMsg);
        }
    }

    public void checkCouncilMember(DeTaiClientDTO topic, String loaiDiem, String authRole,
                                   String authMaDinhDanh, boolean requireCouncilAssigned) {
        List<HoiDongClientDTO> councils;
        try {
            ApiResponse<List<HoiDongClientDTO>> res = councilClient.getAllHoiDong();
            councils = (res != null && res.data() != null) ? res.data() : List.of();
        } catch (Exception e) {
            log.warn("Không thể kiểm tra hội đồng: {}", e.getMessage());
            throw new IllegalStateException("Không thể kết nối đến council-service để xác thực hội đồng chấm điểm.");
        }
        String expectedType = "DE_CUONG".equals(loaiDiem) ? "DE_CUONG" : "BAO_VE_CHINH_THUC";
        List<HoiDongClientDTO> matchingCouncils = councils.stream()
                .filter(hd -> expectedType.equalsIgnoreCase(hd.loaiHoiDong())
                        && hd.deTaiList() != null
                        && hd.deTaiList().stream().anyMatch(dt -> topic.maDeTai().equals(dt.maDeTai())))
                .toList();

        if (requireCouncilAssigned && matchingCouncils.isEmpty()) {
            throw new IllegalStateException("Đề tài " + topic.maDeTai() + " chưa được gán vào Hội đồng "
                    + ("DE_CUONG".equals(loaiDiem) ? "Thu bản thuyết minh (DE_CUONG)" : "Thu bản hoàn thành & Nghiệm thu (BAO_VE_CHINH_THUC)")
                    + " nên chưa thể chấm điểm.");
        }
        if (!"GIANG_VIEN".equals(authRole) || authMaDinhDanh == null || authMaDinhDanh.isBlank()) {
            throw new SecurityException("Separation of Duties: Chỉ giảng viên thuộc Hội đồng thẩm định mới có quyền nhập/sửa/xóa điểm (ADMIN và QUAN_LY chỉ được xem).");
        }
        String maGv = authMaDinhDanh.trim();
        if (maGv.equals(topic.maGvhd())) {
            throw new SecurityException("Vi phạm xung đột lợi ích (COI): Giảng viên hướng dẫn không được chấm điểm đề tài do chính mình hướng dẫn (" + topic.maDeTai() + ").");
        }
        boolean isMember = matchingCouncils.stream()
                .anyMatch(hd -> hd.thanhVienList() != null
                        && hd.thanhVienList().stream().anyMatch(tv -> maGv.equals(tv.maGv())));
        if (!isMember) {
            throw new SecurityException("Bạn không thuộc Hội đồng đúng giai đoạn (" + expectedType + ") của đề tài " + topic.maDeTai());
        }
    }

    public void kiemTraDaNopHoSo(String maDeTai, String loaiDiem) {
        HoSoStatusClientDTO docStatus;
        try {
            ApiResponse<HoSoStatusClientDTO> res = storageClient.getHoSoStatus(maDeTai);
            docStatus = (res != null && res.data() != null) ? res.data() : new HoSoStatusClientDTO(maDeTai, false, false, false);
        } catch (Exception e) {
            log.warn("Không thể kiểm tra hồ sơ tài liệu đề tài {}: {}", maDeTai, e.getMessage());
            throw new IllegalStateException("Không thể kết nối đến storage-service để kiểm tra bản thuyết minh / báo cáo hoàn thành.");
        }
        if ("DE_CUONG".equals(loaiDiem) && !docStatus.hasThuyetMinh()) {
            throw new IllegalStateException("Đề tài " + maDeTai + " chưa nộp Bản thuyết minh (THUYET_MINH) nên Hội đồng chưa thể chấm điểm Đề cương.");
        }
        if ("BAO_VE".equals(loaiDiem) && !docStatus.hasBaoCaoNghiemThu()) {
            throw new IllegalStateException("Đề tài " + maDeTai + " chưa nộp Báo cáo hoàn thành (BAO_CAO_NGHIEM_THU) nên Hội đồng chưa thể chấm điểm Bảo vệ.");
        }
    }

    public String resolveLecturerName(String authName, String fallback) {
        return (authName != null && !authName.isBlank()) ? authName.trim() : fallback;
    }

    public Diem prepareNewScore(NhapDiemRequest req, String role, String maUser,
                                String tenUser, DiemRepository repo) {
        String maDeTai = TopicAuthUtils.requireText(
                req != null ? req.maDeTai() : null, "Mã đề tài không được để trống");
        checkValidScore(req.diemSo());
        String loaiDiem = normalizeGradeType(req.loaiDiem());
        DeTaiClientDTO topic = fetchTopicInfo(maDeTai);

        checkCouncilMember(topic, loaiDiem, role, maUser, true);
        kiemTraHanChamDiem(topic, loaiDiem);
        kiemTraDaNopHoSo(maDeTai, loaiDiem);

        String maGv = maUser.trim();
        if (repo.existsByMaDeTaiAndMaGvAndLoaiDiem(maDeTai, maGv, loaiDiem)) {
            throw new IllegalArgumentException(
                    "Giảng viên " + maGv + " đã chấm điểm " + loaiDiem + " cho đề tài " + maDeTai);
        }
        String tenGv = resolveLecturerName(tenUser, req.tenGv());
        return new Diem(maDeTai, maGv, tenGv, loaiDiem, req.diemSo(), req.nhanXet());
    }

    public Diem prepareUpdatedScore(Long id, NhapDiemRequest req, String role,
                                    String maUser, DiemRepository repo) {
        if (req == null) throw new IllegalArgumentException("Dữ liệu cập nhật điểm không được để trống");
        Diem d = repo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy bản ghi điểm: " + id));
        String targetLoai = TopicAuthUtils.isBlank(req.loaiDiem())
                ? d.getLoaiDiem() : normalizeGradeType(req.loaiDiem());
        if (req.diemSo() != null) checkValidScore(req.diemSo());

        checkScoreOwner(d.getMaGv(), role, maUser,
                "Separation of Duties: Bạn chỉ có thể sửa phiếu điểm do chính mình chấm (ADMIN/QUAN_LY không được can thiệp điểm).");
        DeTaiClientDTO topic = fetchTopicInfo(d.getMaDeTai());
        checkCouncilMember(topic, targetLoai, role, maUser, false);
        kiemTraHanChamDiem(topic, targetLoai);
        if (!targetLoai.equals(d.getLoaiDiem())) {
            kiemTraDaNopHoSo(d.getMaDeTai(), targetLoai);
        }

        if (!targetLoai.equals(d.getLoaiDiem())
                && repo.existsByMaDeTaiAndMaGvAndLoaiDiem(d.getMaDeTai(), d.getMaGv(), targetLoai)) {
            throw new IllegalArgumentException(
                    "Giảng viên " + d.getMaGv() + " đã chấm điểm " + targetLoai + " cho đề tài " + d.getMaDeTai());
        }
        if (req.diemSo() != null) d.setDiemSo(req.diemSo());
        if (req.nhanXet() != null) d.setNhanXet(req.nhanXet());
        d.setLoaiDiem(targetLoai);
        return d;
    }

    public Diem prepareDeletedScore(Long id, String role, String maUser, DiemRepository repo) {
        Diem d = repo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy bản ghi điểm: " + id));
        checkScoreOwner(d.getMaGv(), role, maUser,
                "Separation of Duties: Bạn chỉ có thể xóa phiếu điểm do chính mình chấm (ADMIN/QUAN_LY không được xóa điểm giảng viên).");
        DeTaiClientDTO topic = fetchTopicInfo(d.getMaDeTai());
        checkCouncilMember(topic, d.getLoaiDiem(), role, maUser, false);
        kiemTraHanChamDiem(topic, d.getLoaiDiem());
        return d;
    }

    public DiemTrungBinhDTO computeAverage(String maDeTai, List<Diem> list, String loaiDiem) {
        if (list.isEmpty()) return new DiemTrungBinhDTO(maDeTai, 0.0, 0, "CHUA_CHAM");
        List<Diem> target = filterTargetScores(list, loaiDiem);
        if (target.isEmpty()) return new DiemTrungBinhDTO(maDeTai, 0.0, 0, "CHUA_CHAM");
        double sum = target.stream().mapToDouble(Diem::getDiemSo).sum();
        double avg = Math.round((sum / target.size()) * 100.0) / 100.0;
        return new DiemTrungBinhDTO(maDeTai, avg, target.size(), rankScore(avg));
    }

    private List<Diem> filterTargetScores(List<Diem> list, String loaiDiem) {
        if (loaiDiem != null && !loaiDiem.isBlank()) {
            String type = normalizeGradeType(loaiDiem);
            return list.stream().filter(d -> type.equalsIgnoreCase(d.getLoaiDiem())).toList();
        }
        List<Diem> defense = list.stream().filter(d -> "BAO_VE".equalsIgnoreCase(d.getLoaiDiem())).toList();
        return defense.isEmpty() ? list : defense;
    }
}
