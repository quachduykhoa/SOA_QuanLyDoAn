package com.soa.council.helper;

import com.soa.common.dto.ApiResponse;
import com.soa.council.client.DeTaiClient;
import com.soa.council.client.StorageClient;
import com.soa.council.dto.CouncilDTOs.*;
import com.soa.council.entity.HoiDong;
import com.soa.council.entity.PhanCongDeTai;
import com.soa.council.entity.ThanhVienHoiDong;
import com.soa.council.repository.HoiDongRepository;
import com.soa.council.repository.PhanCongDeTaiRepository;
import com.soa.council.repository.ThanhVienHoiDongRepository;
import feign.FeignException;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
public class CouncilHelper {

    private static final int MAX_TOPICS_PER_LECTURER_PER_CYCLE = 4;
    public static final Set<String> UNIQUE_ROLES = Set.of("CHU_TICH", "THU_KY", "PHAN_BIEN_1", "PHAN_BIEN_2");
    public static final Set<String> ALLOWED_ROLES = Set.of("CHU_TICH", "THU_KY", "PHAN_BIEN_1", "PHAN_BIEN_2", "UY_VIEN");
    public static final Set<String> DEFENSE_ELIGIBLE = Set.of("DA_DUYET", "DANG_THUC_HIEN", "CHO_NGHIEM_THU");
    public static final Set<String> ALLOWED_TYPES = Set.of("DE_CUONG", "BAO_VE_CHINH_THUC");

    private final HoiDongRepository hoiDongRepo;
    private final ThanhVienHoiDongRepository thanhVienRepo;
    private final PhanCongDeTaiRepository phanCongRepo;
    private final DeTaiClient deTaiClient;
    private final StorageClient storageClient;

    public CouncilHelper(HoiDongRepository hoiDongRepo,
                         ThanhVienHoiDongRepository thanhVienRepo,
                         PhanCongDeTaiRepository phanCongRepo,
                         DeTaiClient deTaiClient,
                         StorageClient storageClient) {
        this.hoiDongRepo = hoiDongRepo;
        this.thanhVienRepo = thanhVienRepo;
        this.phanCongRepo = phanCongRepo;
        this.deTaiClient = deTaiClient;
        this.storageClient = storageClient;
    }

    public HoiDong findCouncilOrThrow(String maHoiDong) {
        return hoiDongRepo.findByMaHoiDong(maHoiDong)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hội đồng: " + maHoiDong));
    }

    public ThanhVienHoiDong timThanhVienHoiDong(String maHoiDong, Long thanhVienId) {
        findCouncilOrThrow(maHoiDong);
        ThanhVienHoiDong tv = thanhVienRepo.findById(thanhVienId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thành viên hội đồng: " + thanhVienId));
        if (!maHoiDong.equals(tv.getMaHoiDong())) {
            throw new IllegalArgumentException("Thành viên không thuộc hội đồng " + maHoiDong);
        }
        return tv;
    }

    public PhanCongDeTai timPhanCongDeTai(String maHoiDong, Long phanCongId) {
        findCouncilOrThrow(maHoiDong);
        PhanCongDeTai pc = phanCongRepo.findById(phanCongId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phân công đề tài: " + phanCongId));
        if (!maHoiDong.equals(pc.getMaHoiDong())) {
            throw new IllegalArgumentException("Đề tài phân công không thuộc hội đồng " + maHoiDong);
        }
        return pc;
    }

    public List<HoiDongDTO> buildAllCouncilDtos(List<HoiDong> hoiDongs) {
        if (hoiDongs.isEmpty()) return List.of();
        List<String> maList = hoiDongs.stream().map(HoiDong::getMaHoiDong).toList();
        var tvByHd = thanhVienRepo.findByMaHoiDongIn(maList).stream()
                .collect(java.util.stream.Collectors.groupingBy(ThanhVienHoiDong::getMaHoiDong));
        var dtByHd = phanCongRepo.findByMaHoiDongIn(maList).stream()
                .collect(java.util.stream.Collectors.groupingBy(PhanCongDeTai::getMaHoiDong));
        return hoiDongs.stream()
                .map(hd -> toDto(hd,
                        tvByHd.getOrDefault(hd.getMaHoiDong(), List.of()),
                        dtByHd.getOrDefault(hd.getMaHoiDong(), List.of())))
                .toList();
    }

    public ThanhVienHoiDongDTO toMemberDto(ThanhVienHoiDong tv) {
        return new ThanhVienHoiDongDTO(tv.getId(), tv.getMaHoiDong(), tv.getMaGv(), tv.getTenGv(), tv.getVaiTro());
    }

    public PhanCongDeTaiDTO toAssignmentDto(PhanCongDeTai pc) {
        return new PhanCongDeTaiDTO(pc.getId(), pc.getMaHoiDong(), pc.getMaDeTai(), pc.getTenDeTai());
    }

    public HoiDongDTO toDto(HoiDong hd, List<ThanhVienHoiDong> members, List<PhanCongDeTai> topics) {
        List<ThanhVienHoiDongDTO> tvList = members.stream()
                .map(tv -> new ThanhVienHoiDongDTO(tv.getId(), tv.getMaHoiDong(), tv.getMaGv(), tv.getTenGv(), tv.getVaiTro()))
                .toList();
        List<PhanCongDeTaiDTO> dtList = topics.stream()
                .map(pc -> new PhanCongDeTaiDTO(pc.getId(), pc.getMaHoiDong(), pc.getMaDeTai(), pc.getTenDeTai()))
                .toList();
        return new HoiDongDTO(hd.getMaHoiDong(), hd.getTenHoiDong(), hd.getLoaiHoiDong(),
                hd.getMaDot(), hd.getMaKhoa(), hd.getNgayHop(), hd.getDiaDiem(), hd.getTrangThai(), tvList, dtList);
    }

    public Optional<DeTaiClient.TopicSummary> fetchTopic(String maDeTai) {
        try {
            ApiResponse<DeTaiClient.TopicSummary> res = deTaiClient.getDeTai(maDeTai);
            return res != null && res.data() != null ? Optional.of(res.data()) : Optional.empty();
        } catch (FeignException.NotFound e) {
            return Optional.empty();
        } catch (Exception e) {
            throw new IllegalStateException("Không thể kết nối đến dịch vụ đề tài để xác thực trạng thái đề tài.", e);
        }
    }

    public String fetchActiveCycleCode() {
        try {
            ApiResponse<DeTaiClient.DotSummary> res = deTaiClient.getActiveDot();
            String code = res != null && res.data() != null ? res.data().maDot() : null;
            return (code != null && !code.isBlank()) ? code : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    private void kiemTraGioiHanDeTai(List<String> cycle, Collection<String> lecturers,
                                     Collection<String> newCodes) {
        if (lecturers.isEmpty() || newCodes.isEmpty()) return;
        Map<String, Set<String>> byLecturer = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (String lecturer : lecturers) {
            byLecturer.put(lecturer, new TreeSet<>(String.CASE_INSENSITIVE_ORDER));
        }
        Map<String, List<String>> byCouncil = new HashMap<>();
        for (var assignment : phanCongRepo.findByMaHoiDongIn(cycle)) {
            byCouncil.computeIfAbsent(assignment.getMaHoiDong(), key -> new ArrayList<>())
                    .add(assignment.getMaDeTai());
        }
        for (var member : thanhVienRepo.findByMaHoiDongIn(cycle)) {
            var codes = byLecturer.get(member.getMaGv());
            if (codes != null) codes.addAll(byCouncil.getOrDefault(member.getMaHoiDong(), List.of()));
        }
        for (var entry : byLecturer.entrySet()) {
            var codes = entry.getValue();
            // Một mã qua hai vòng chỉ tính một lần, kể cả với phân công cũ vượt hạn mức.
            if (codes.addAll(newCodes) && codes.size() > MAX_TOPICS_PER_LECTURER_PER_CYCLE) {
                throw new IllegalStateException("Giảng viên " + entry.getKey() + " chỉ được phân công tối đa "
                        + MAX_TOPICS_PER_LECTURER_PER_CYCLE + " mã đề tài trong mỗi đợt.");
            }
        }
    }

    private void kiemTraTrungGvhd(String maHoiDong, String maGv, List<String> codes) {
        for (String code : codes) {
            fetchTopic(code).ifPresent(topic -> {
                if (maGv.equals(topic.maGvhd())) {
                    throw new IllegalStateException("Vi phạm xung đột lợi ích (COI): Giảng viên " + maGv
                            + " là GVHD của đề tài " + topic.maDeTai() + " đã gán vào hội đồng " + maHoiDong + ".");
                }
            });
        }
    }

    public void kiemTraDieuKienDeTai(HoiDong hd, String loaiHd, DeTaiClient.TopicSummary topic, String maDeTai) {
        String councilCycle = hd.getMaDot() != null ? hd.getMaDot().trim() : "";
        String topicCycle = topic.maDot() != null ? topic.maDot().trim() : "";
        if (!councilCycle.isBlank() && !topicCycle.isBlank() && !councilCycle.equalsIgnoreCase(topicCycle)) {
            throw new IllegalStateException("Đề tài " + maDeTai + " thuộc Đợt " + topicCycle
                    + ", không thể gán vào Hội đồng " + hd.getMaHoiDong() + " của Đợt " + councilCycle + ".");
        }
        String effectiveCycle = !councilCycle.isBlank() ? councilCycle : topicCycle;
        if (!effectiveCycle.isBlank() && "DONG".equalsIgnoreCase(fetchCycleStatus(effectiveCycle))) {
            throw new IllegalStateException("Đợt NCKH " + effectiveCycle + " đã đóng, không thể gán thêm đề tài vào hội đồng.");
        }

        String trangThai = topic.trangThai() != null ? topic.trangThai() : "";
        StorageClient.DocumentStatus docStatus = fetchDocumentStatus(maDeTai);
        if ("DE_CUONG".equals(loaiHd)) {
            if (!"CHO_DUYET".equals(trangThai)) {
                throw new IllegalStateException("Hội đồng Thuyết minh chỉ được gán đề tài CHO_DUYET (hiện tại: " + trangThai + ")");
            }
            if (!docStatus.hasThuyetMinh()) {
                throw new IllegalStateException("Đề tài " + maDeTai + " chưa nộp bản thuyết minh (THUYET_MINH).");
            }
        } else if ("BAO_VE_CHINH_THUC".equals(loaiHd)) {
            if (!DEFENSE_ELIGIBLE.contains(trangThai)) {
                throw new IllegalStateException("Hội đồng Nghiệm thu chỉ được gán đề tài đã duyệt triển khai (hiện tại: " + trangThai + ")");
            }
            if (!docStatus.hasBaoCaoNghiemThu()) {
                throw new IllegalStateException("Đề tài " + maDeTai + " chưa nộp báo cáo nghiệm thu (BAO_CAO_NGHIEM_THU).");
            }
        }
    }

    private void kiemTraGanDeTai(String maHoiDong, String loaiHd, DeTaiClient.TopicSummary topic,
                                String maDeTai, List<String> cycle) {
        List<PhanCongDeTai> existingAssignments = phanCongRepo.findByMaDeTai(maDeTai);
        if (!existingAssignments.isEmpty()) {
            List<String> otherCodes = existingAssignments.stream().map(PhanCongDeTai::getMaHoiDong).distinct().toList();
            for (HoiDong otherHd : hoiDongRepo.findByMaHoiDongIn(otherCodes)) {
                if (loaiHd.equals(otherHd.getLoaiHoiDong())) {
                    throw new IllegalStateException("Đề tài " + maDeTai + " đã được gán vào hội đồng "
                            + otherHd.getMaHoiDong() + " cùng loại (" + loaiHd + ") rồi");
                }
            }
        }
        var lecturers = thanhVienRepo.findByMaHoiDong(maHoiDong).stream()
                .map(ThanhVienHoiDong::getMaGv).toList();
        if (topic.maGvhd() != null && !topic.maGvhd().isBlank() && lecturers.contains(topic.maGvhd())) {
            throw new IllegalStateException("Vi phạm xung đột lợi ích (COI): GVHD " + topic.maGvhd()
                    + " của đề tài " + maDeTai + " đang là thành viên hội đồng " + maHoiDong + ".");
        }
        kiemTraGioiHanDeTai(cycle, lecturers, List.of(maDeTai));
    }

    private StorageClient.DocumentStatus fetchDocumentStatus(String maDeTai) {
        try {
            ApiResponse<StorageClient.DocumentStatus> res = storageClient.getDocumentStatus(maDeTai);
            return res != null && res.data() != null ? res.data() : new StorageClient.DocumentStatus(false, false, false);
        } catch (Exception e) {
            throw new IllegalStateException("Không thể kết nối đến dịch vụ tài liệu để kiểm tra bản thuyết minh / báo cáo hoàn thành.", e);
        }
    }

    private String fetchCycleStatus(String maDot) {
        try {
            ApiResponse<DeTaiClient.DotSummary> res = deTaiClient.getDot(maDot);
            return res != null && res.data() != null ? res.data().trangThai() : null;
        } catch (Exception e) {
            throw new IllegalStateException("Không thể kết nối đến dịch vụ đề tài để kiểm tra trạng thái đợt NCKH.", e);
        }
    }

    public HoiDong buildNewCouncil(TaoHoiDongRequest req) {
        if (req == null || com.soa.common.util.TopicAuthUtils.isBlank(req.tenHoiDong())) {
            throw new IllegalArgumentException("Tên hội đồng không được để trống");
        }
        String maHoiDong = !com.soa.common.util.TopicAuthUtils.isBlank(req.maHoiDong())
                ? req.maHoiDong().trim().toUpperCase(Locale.ROOT)
                : com.soa.common.util.TopicAuthUtils.nextCode("HD", hoiDongRepo.findAll().stream().map(HoiDong::getMaHoiDong).toList());
        if (hoiDongRepo.existsByMaHoiDong(maHoiDong)) {
            throw new IllegalArgumentException("Mã hội đồng đã tồn tại: " + maHoiDong);
        }
        String loai = com.soa.common.util.TopicAuthUtils.upperOrDefault(req.loaiHoiDong(), "BAO_VE_CHINH_THUC");
        if (!ALLOWED_TYPES.contains(loai)) {
            throw new IllegalArgumentException("Loại hội đồng chỉ hỗ trợ DE_CUONG hoặc BAO_VE_CHINH_THUC");
        }
        String maDot = com.soa.common.util.TopicAuthUtils.upperOrDefault(req.maDot(), fetchActiveCycleCode());
        String maKhoa = com.soa.common.util.TopicAuthUtils.upperOrDefault(req.maKhoa(), null);

        HoiDong hd = new HoiDong();
        hd.setMaHoiDong(maHoiDong);
        hd.setTenHoiDong(req.tenHoiDong().trim());
        hd.setLoaiHoiDong(loai);
        hd.setMaDot(maDot);
        hd.setMaKhoa(maKhoa);
        hd.setNgayHop(req.ngayHop());
        hd.setDiaDiem(req.diaDiem() != null ? req.diaDiem().trim() : null);
        hd.setTrangThai("DANG_HOAT_DONG");
        return hd;
    }

    public ThanhVienHoiDong buildCouncilMember(HoiDong hd, PhanCongGVRequest req, List<String> cycle) {
        String maHoiDong = hd.getMaHoiDong();
        if (req == null || com.soa.common.util.TopicAuthUtils.isBlank(req.maGv()) || com.soa.common.util.TopicAuthUtils.isBlank(req.tenGv())) {
            throw new IllegalArgumentException("Vui lòng chọn giảng viên hợp lệ từ danh sách");
        }
        String maGv = req.maGv().trim();
        String vaiTro = com.soa.common.util.TopicAuthUtils.upperOrDefault(req.vaiTro(), "UY_VIEN");
        if (!ALLOWED_ROLES.contains(vaiTro)) {
            throw new IllegalArgumentException("Vai trò hội đồng không hợp lệ. Chỉ chấp nhận: " + ALLOWED_ROLES);
        }
        if (thanhVienRepo.existsByMaHoiDongAndMaGv(maHoiDong, maGv)) {
            throw new IllegalArgumentException("Giảng viên " + maGv + " đã thuộc hội đồng " + maHoiDong);
        }
        if (UNIQUE_ROLES.contains(vaiTro) && thanhVienRepo.existsByMaHoiDongAndVaiTro(maHoiDong, vaiTro)) {
            throw new IllegalStateException("Hội đồng " + maHoiDong + " đã có giảng viên giữ vai trò " + vaiTro + " rồi");
        }
        var codes = phanCongRepo.findByMaHoiDong(maHoiDong).stream()
                .map(PhanCongDeTai::getMaDeTai).distinct().toList();
        kiemTraGioiHanDeTai(cycle, List.of(maGv), codes);
        kiemTraTrungGvhd(maHoiDong, maGv, codes);

        ThanhVienHoiDong tv = new ThanhVienHoiDong();
        tv.setMaHoiDong(maHoiDong);
        tv.setMaGv(maGv);
        tv.setTenGv(req.tenGv().trim());
        tv.setVaiTro(vaiTro);
        return tv;
    }

    public PhanCongDeTai buildTopicAssignment(HoiDong hd, GanDeTaiRequest req, List<String> cycle) {
        if (req == null || com.soa.common.util.TopicAuthUtils.isBlank(req.maDeTai())) {
            throw new IllegalArgumentException("Vui lòng chọn đề tài hợp lệ từ danh sách");
        }
        String maDeTai = req.maDeTai().trim();
        if (phanCongRepo.existsByMaHoiDongAndMaDeTai(hd.getMaHoiDong(), maDeTai)) {
            throw new IllegalArgumentException("Đề tài " + maDeTai + " đã được gán cho hội đồng " + hd.getMaHoiDong());
        }
        DeTaiClient.TopicSummary topic = fetchTopic(maDeTai)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đề tài " + maDeTai + " trong hệ thống"));
        String loaiHd = hd.getLoaiHoiDong() != null ? hd.getLoaiHoiDong() : "";
        kiemTraDieuKienDeTai(hd, loaiHd, topic, maDeTai);
        kiemTraGanDeTai(hd.getMaHoiDong(), loaiHd, topic, maDeTai, cycle);

        String tenDeTai = !com.soa.common.util.TopicAuthUtils.isBlank(topic.tenDeTai())
                ? topic.tenDeTai()
                : (!com.soa.common.util.TopicAuthUtils.isBlank(req.tenDeTai()) ? req.tenDeTai().trim() : maDeTai);
        PhanCongDeTai pc = new PhanCongDeTai();
        pc.setMaHoiDong(hd.getMaHoiDong());
        pc.setMaDeTai(maDeTai);
        pc.setTenDeTai(tenDeTai);
        return pc;
    }
}
