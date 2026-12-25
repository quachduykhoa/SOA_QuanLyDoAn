package com.soa.grading.service;

import com.soa.common.dto.ApiResponse;
import com.soa.grading.client.CouncilClient;
import com.soa.grading.client.DeTaiClient;
import com.soa.grading.client.StorageClient;
import com.soa.grading.dto.GradingDTOs.*;
import com.soa.grading.entity.Diem;
import com.soa.grading.repository.DiemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
public class GradingService {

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

    private void validateScore(Double diemSo) {
        if (diemSo == null || Double.isNaN(diemSo) || Double.isInfinite(diemSo) || diemSo < 0.0 || diemSo > 10.0) {
            throw new IllegalArgumentException("Điểm số phải nằm trong khoảng từ 0.0 đến 10.0");
        }
    }

    private String rankScore(double avg) {
        if (avg >= 9.0) return "XUAT_SAC";
        if (avg >= 8.0) return "GIOI";
        if (avg >= 7.0) return "KHA";
        if (avg >= 5.0) return "DAT";
        return "KHONG_DAT";
    }

    private DiemDTO toDto(Diem d) {
        return new DiemDTO(d.getId(), d.getMaDeTai(), d.getMaGv(), d.getTenGv(),
                d.getLoaiDiem(), d.getDiemSo(), d.getNhanXet(), d.getNgayCham());
    }

    private String normalizeLoaiDiem(String raw) {
        String normalized = (raw != null && !raw.isBlank()) ? raw.trim().toUpperCase() : "DE_CUONG";
        if (!"DE_CUONG".equals(normalized) && !"BAO_VE".equals(normalized)) {
            throw new IllegalArgumentException("Loại điểm chỉ hỗ trợ DE_CUONG hoặc BAO_VE");
        }
        return normalized;
    }

    private DeTaiClientDTO fetchTopicInfo(String maDeTai) {
        try {
            ApiResponse<DeTaiClientDTO> res = deTaiClient.getDeTaiByMa(maDeTai);
            if (res != null && res.data() != null) return res.data();
        } catch (Exception e) {
            log.warn("Không thể lấy thông tin đề tài {}: {}", maDeTai, e.getMessage());
            throw new IllegalStateException("Không thể kết nối đến detai-service để kiểm tra trạng thái đề tài.");
        }
        throw new IllegalArgumentException("Không tìm thấy đề tài: " + maDeTai);
    }

    private void verifyTopicAndWindow(DeTaiClientDTO dt, String loaiDiem) {
        String status = dt.trangThai();
        if (status != null && !status.isBlank()) {
            if ("DA_HUY".equals(status) || "CHO_HUY".equals(status) || "DA_NGHIEM_THU".equals(status)) {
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

    private void verifyOwner(String ownerMaGv, String authRole, String authMaDinhDanh, String errMsg) {
        if (!"GIANG_VIEN".equals(authRole) || authMaDinhDanh == null || !authMaDinhDanh.trim().equals(ownerMaGv)) {
            throw new SecurityException(errMsg);
        }
    }

    private void verifyCouncilMember(DeTaiClientDTO topic, String loaiDiem, String authRole,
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

    public DiemDTO nhapDiem(NhapDiemRequest req, String authRole, String authMaDinhDanh, String authName) {
        if (req == null || req.maDeTai() == null || req.maDeTai().isBlank()) {
            throw new IllegalArgumentException("Mã đề tài không được để trống");
        }
        validateScore(req.diemSo());
        String maDeTai = req.maDeTai().trim();
        String loaiDiem = normalizeLoaiDiem(req.loaiDiem());
        DeTaiClientDTO topic = fetchTopicInfo(maDeTai);
        verifyCouncilMember(topic, loaiDiem, authRole, authMaDinhDanh, true);
        verifyTopicAndWindow(topic, loaiDiem);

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

        String effectiveMaGv = authMaDinhDanh.trim();
        String effectiveTenGv = (authName != null && !authName.isBlank()) ? authName.trim() : req.tenGv();

        if (diemRepository.existsByMaDeTaiAndMaGvAndLoaiDiem(maDeTai, effectiveMaGv, loaiDiem)) {
            throw new IllegalArgumentException("Giảng viên " + effectiveMaGv + " đã chấm điểm " + loaiDiem + " cho đề tài " + maDeTai);
        }
        return toDto(diemRepository.save(new Diem(maDeTai, effectiveMaGv, effectiveTenGv, loaiDiem, req.diemSo(), req.nhanXet())));
    }

    public DiemDTO suaDiem(Long id, NhapDiemRequest req, String authRole, String authMaDinhDanh) {
        if (req == null) throw new IllegalArgumentException("Dữ liệu cập nhật điểm không được để trống");
        Diem d = diemRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy bản ghi điểm: " + id));
        String targetLoaiDiem = (req.loaiDiem() != null && !req.loaiDiem().isBlank()) ? normalizeLoaiDiem(req.loaiDiem()) : d.getLoaiDiem();
        if (req.diemSo() != null) {
            validateScore(req.diemSo());
        }
        verifyOwner(d.getMaGv(), authRole, authMaDinhDanh,
                "Separation of Duties: Bạn chỉ có thể sửa phiếu điểm do chính mình chấm (ADMIN/QUAN_LY không được can thiệp điểm).");
        DeTaiClientDTO topic = fetchTopicInfo(d.getMaDeTai());
        verifyCouncilMember(topic, targetLoaiDiem, authRole, authMaDinhDanh, false);
        verifyTopicAndWindow(topic, targetLoaiDiem);

        if (!targetLoaiDiem.equals(d.getLoaiDiem())
                && diemRepository.existsByMaDeTaiAndMaGvAndLoaiDiem(d.getMaDeTai(), d.getMaGv(), targetLoaiDiem)) {
            throw new IllegalArgumentException("Giảng viên " + d.getMaGv() + " đã chấm điểm " + targetLoaiDiem + " cho đề tài " + d.getMaDeTai());
        }
        if (req.diemSo() != null) d.setDiemSo(req.diemSo());
        if (req.nhanXet() != null) d.setNhanXet(req.nhanXet());
        d.setLoaiDiem(targetLoaiDiem);
        return toDto(diemRepository.save(d));
    }

    public void xoaDiem(Long id, String authRole, String authMaDinhDanh) {
        Diem d = diemRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy bản ghi điểm: " + id));
        verifyOwner(d.getMaGv(), authRole, authMaDinhDanh,
                "Separation of Duties: Bạn chỉ có thể xóa phiếu điểm do chính mình chấm (ADMIN/QUAN_LY không được xóa điểm giảng viên).");
        DeTaiClientDTO topic = fetchTopicInfo(d.getMaDeTai());
        verifyCouncilMember(topic, d.getLoaiDiem(), authRole, authMaDinhDanh, false);
        verifyTopicAndWindow(topic, d.getLoaiDiem());
        diemRepository.delete(d);
    }

    public List<DiemDTO> getDiemByDeTai(String maDeTai) {
        return diemRepository.findByMaDeTai(maDeTai).stream().map(this::toDto).toList();
    }

    public DiemTrungBinhDTO tinhDiemTrungBinh(String maDeTai, String loaiDiem) {
        List<Diem> list = diemRepository.findByMaDeTai(maDeTai);
        if (list.isEmpty()) return new DiemTrungBinhDTO(maDeTai, 0.0, 0, "CHUA_CHAM");

        List<Diem> targetScores;
        if (loaiDiem != null && !loaiDiem.isBlank()) {
            String normalizedType = normalizeLoaiDiem(loaiDiem);
            targetScores = list.stream().filter(d -> normalizedType.equalsIgnoreCase(d.getLoaiDiem())).toList();
        } else {
            List<Diem> defenseScores = list.stream().filter(d -> "BAO_VE".equalsIgnoreCase(d.getLoaiDiem())).toList();
            targetScores = !defenseScores.isEmpty() ? defenseScores : list;
        }
        if (targetScores.isEmpty()) return new DiemTrungBinhDTO(maDeTai, 0.0, 0, "CHUA_CHAM");

        double avg = Math.round((targetScores.stream().mapToDouble(Diem::getDiemSo).sum() / targetScores.size()) * 100.0) / 100.0;
        return new DiemTrungBinhDTO(maDeTai, avg, targetScores.size(), rankScore(avg));
    }
}
