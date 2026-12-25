package com.soa.council.service;

import com.soa.common.dto.ApiResponse;
import com.soa.common.util.TopicAuthUtils;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class CouncilService {

    private static final Set<String> UNIQUE_ROLES = Set.of("CHU_TICH", "THU_KY", "PHAN_BIEN_1", "PHAN_BIEN_2");
    private static final Set<String> ALLOWED_ROLES = Set.of("CHU_TICH", "THU_KY", "PHAN_BIEN_1", "PHAN_BIEN_2", "UY_VIEN");
    private static final Set<String> DEFENSE_ELIGIBLE = Set.of("DA_DUYET", "DANG_THUC_HIEN", "CHO_NGHIEM_THU");
    private static final Set<String> ALLOWED_TYPES = Set.of("DE_CUONG", "BAO_VE_CHINH_THUC");

    private final HoiDongRepository hoiDongRepo;
    private final ThanhVienHoiDongRepository thanhVienRepo;
    private final PhanCongDeTaiRepository phanCongRepo;
    private final DeTaiClient deTaiClient;
    private final StorageClient storageClient;

    public CouncilService(HoiDongRepository hoiDongRepo,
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

    private HoiDong findHoiDong(String maHoiDong) {
        return hoiDongRepo.findByMaHoiDong(maHoiDong)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hội đồng: " + maHoiDong));
    }

    private void requireManager(String authRole) {
        if (!"QUAN_LY".equals(authRole)) {
            throw new SecurityException("Chỉ cán bộ Quản lý NCKH (QUAN_LY) mới có quyền quản trị Hội đồng");
        }
    }

    private HoiDongDTO toDto(HoiDong hd, List<ThanhVienHoiDong> members, List<PhanCongDeTai> topics) {
        List<ThanhVienHoiDongDTO> tvList = members.stream()
                .map(tv -> new ThanhVienHoiDongDTO(tv.getId(), tv.getMaHoiDong(), tv.getMaGv(), tv.getTenGv(), tv.getVaiTro()))
                .toList();
        List<PhanCongDeTaiDTO> dtList = topics.stream()
                .map(pc -> new PhanCongDeTaiDTO(pc.getId(), pc.getMaHoiDong(), pc.getMaDeTai(), pc.getTenDeTai()))
                .toList();
        return new HoiDongDTO(hd.getMaHoiDong(), hd.getTenHoiDong(), hd.getLoaiHoiDong(),
                hd.getMaDot(), hd.getMaKhoa(), hd.getNgayHop(), hd.getDiaDiem(), hd.getTrangThai(), tvList, dtList);
    }

    private Optional<DeTaiClient.TopicSummary> fetchTopic(String maDeTai) {
        try {
            ApiResponse<DeTaiClient.TopicSummary> res = deTaiClient.getDeTai(maDeTai);
            return res != null && res.data() != null ? Optional.of(res.data()) : Optional.empty();
        } catch (FeignException.NotFound e) {
            return Optional.empty();
        } catch (Exception e) {
            throw new IllegalStateException("Không thể kết nối đến dịch vụ đề tài để xác thực trạng thái đề tài.", e);
        }
    }

    private StorageClient.DocumentStatus fetchDocumentStatus(String maDeTai) {
        try {
            ApiResponse<StorageClient.DocumentStatus> res = storageClient.getDocumentStatus(maDeTai);
            return res != null && res.data() != null ? res.data() : new StorageClient.DocumentStatus(false, false, false);
        } catch (Exception e) {
            throw new IllegalStateException("Không thể kết nối đến dịch vụ tài liệu để kiểm tra bản thuyết minh / báo cáo hoàn thành.", e);
        }
    }

    private String fetchActiveCycleCode() {
        try {
            ApiResponse<DeTaiClient.DotSummary> res = deTaiClient.getActiveDot();
            String code = res != null && res.data() != null ? res.data().maDot() : null;
            return (code != null && !code.isBlank()) ? code : null;
        } catch (Exception ignored) {
            return null;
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

    @Transactional
    public HoiDongDTO taoHoiDong(TaoHoiDongRequest req, String authRole) {
        requireManager(authRole);
        if (req == null || req.tenHoiDong() == null || req.tenHoiDong().isBlank()) {
            throw new IllegalArgumentException("Tên hội đồng không được để trống");
        }
        String maHoiDong = (req.maHoiDong() != null && !req.maHoiDong().isBlank())
                ? req.maHoiDong().trim().toUpperCase(Locale.ROOT)
                : TopicAuthUtils.nextCode("HD", hoiDongRepo.findAll().stream().map(HoiDong::getMaHoiDong).toList());
        if (hoiDongRepo.existsByMaHoiDong(maHoiDong)) {
            throw new IllegalArgumentException("Mã hội đồng đã tồn tại: " + maHoiDong);
        }
        String loaiHoiDong = (req.loaiHoiDong() != null && !req.loaiHoiDong().isBlank())
                ? req.loaiHoiDong().trim().toUpperCase(Locale.ROOT) : "BAO_VE_CHINH_THUC";
        if (!ALLOWED_TYPES.contains(loaiHoiDong)) {
            throw new IllegalArgumentException("Loại hội đồng chỉ hỗ trợ DE_CUONG hoặc BAO_VE_CHINH_THUC");
        }
        String maDot = (req.maDot() != null && !req.maDot().isBlank())
                ? req.maDot().trim().toUpperCase(Locale.ROOT) : fetchActiveCycleCode();
        String maKhoa = (req.maKhoa() != null && !req.maKhoa().isBlank())
                ? req.maKhoa().trim().toUpperCase(Locale.ROOT) : null;

        HoiDong hd = new HoiDong();
        hd.setMaHoiDong(maHoiDong);
        hd.setTenHoiDong(req.tenHoiDong().trim());
        hd.setLoaiHoiDong(loaiHoiDong);
        hd.setMaDot(maDot);
        hd.setMaKhoa(maKhoa);
        hd.setNgayHop(req.ngayHop());
        hd.setDiaDiem(req.diaDiem() != null ? req.diaDiem().trim() : null);
        hd.setTrangThai("DANG_HOAT_DONG");

        return toDto(hoiDongRepo.save(hd), List.of(), List.of());
    }

    public List<HoiDongDTO> getAllHoiDong() {
        List<HoiDong> hoiDongs = hoiDongRepo.findAll();
        if (hoiDongs.isEmpty()) return List.of();

        List<String> maList = hoiDongs.stream().map(HoiDong::getMaHoiDong).toList();
        Map<String, List<ThanhVienHoiDong>> tvByHd = thanhVienRepo.findByMaHoiDongIn(maList).stream()
                .collect(Collectors.groupingBy(ThanhVienHoiDong::getMaHoiDong));
        Map<String, List<PhanCongDeTai>> dtByHd = phanCongRepo.findByMaHoiDongIn(maList).stream()
                .collect(Collectors.groupingBy(PhanCongDeTai::getMaHoiDong));

        return hoiDongs.stream()
                .map(hd -> toDto(hd, tvByHd.getOrDefault(hd.getMaHoiDong(), List.of()), dtByHd.getOrDefault(hd.getMaHoiDong(), List.of())))
                .toList();
    }

    public HoiDongDTO getHoiDongByMa(String maHoiDong) {
        HoiDong hd = findHoiDong(maHoiDong);
        return toDto(hd, thanhVienRepo.findByMaHoiDong(maHoiDong), phanCongRepo.findByMaHoiDong(maHoiDong));
    }

    @Transactional
    public ThanhVienHoiDongDTO phanCongGiangVien(String maHoiDong, PhanCongGVRequest req, String authRole) {
        requireManager(authRole);
        findHoiDong(maHoiDong);
        if (req == null || req.maGv() == null || req.maGv().isBlank() || req.tenGv() == null || req.tenGv().isBlank()) {
            throw new IllegalArgumentException("Vui lòng chọn giảng viên hợp lệ từ danh sách");
        }
        String maGv = req.maGv().trim();
        String vaiTro = (req.vaiTro() != null && !req.vaiTro().isBlank())
                ? req.vaiTro().trim().toUpperCase(Locale.ROOT) : "UY_VIEN";
        if (!ALLOWED_ROLES.contains(vaiTro)) {
            throw new IllegalArgumentException("Vai trò hội đồng không hợp lệ. Chỉ chấp nhận: " + ALLOWED_ROLES);
        }
        if (thanhVienRepo.existsByMaHoiDongAndMaGv(maHoiDong, maGv)) {
            throw new IllegalArgumentException("Giảng viên " + maGv + " đã thuộc hội đồng " + maHoiDong);
        }
        if (UNIQUE_ROLES.contains(vaiTro) && thanhVienRepo.existsByMaHoiDongAndVaiTro(maHoiDong, vaiTro)) {
            throw new IllegalStateException("Hội đồng " + maHoiDong + " đã có giảng viên giữ vai trò " + vaiTro + " rồi");
        }
        Map<String, Optional<DeTaiClient.TopicSummary>> topicCache = new HashMap<>();
        for (PhanCongDeTai assigned : phanCongRepo.findByMaHoiDong(maHoiDong)) {
            topicCache.computeIfAbsent(assigned.getMaDeTai(), this::fetchTopic).ifPresent(topic -> {
                if (maGv.equals(topic.maGvhd())) {
                    throw new IllegalStateException("Vi phạm xung đột lợi ích (COI): Giảng viên " + maGv
                            + " là GVHD của đề tài " + topic.maDeTai() + " đã gán vào hội đồng " + maHoiDong + ".");
                }
            });
        }

        ThanhVienHoiDong tv = new ThanhVienHoiDong();
        tv.setMaHoiDong(maHoiDong);
        tv.setMaGv(maGv);
        tv.setTenGv(req.tenGv().trim());
        tv.setVaiTro(vaiTro);
        ThanhVienHoiDong saved = thanhVienRepo.save(tv);
        return new ThanhVienHoiDongDTO(saved.getId(), saved.getMaHoiDong(), saved.getMaGv(), saved.getTenGv(), saved.getVaiTro());
    }

    @Transactional
    public PhanCongDeTaiDTO ganDeTai(String maHoiDong, GanDeTaiRequest req, String authRole) {
        requireManager(authRole);
        HoiDong hd = findHoiDong(maHoiDong);
        if (req == null || req.maDeTai() == null || req.maDeTai().isBlank()) {
            throw new IllegalArgumentException("Vui lòng chọn đề tài hợp lệ từ danh sách");
        }
        String maDeTai = req.maDeTai().trim();
        if (phanCongRepo.existsByMaHoiDongAndMaDeTai(maHoiDong, maDeTai)) {
            throw new IllegalArgumentException("Đề tài " + maDeTai + " đã được gán cho hội đồng " + maHoiDong);
        }

        DeTaiClient.TopicSummary topic = fetchTopic(maDeTai)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đề tài " + maDeTai + " trong hệ thống"));
        String loaiHd = hd.getLoaiHoiDong() != null ? hd.getLoaiHoiDong() : "";

        validateTopicEligibility(hd, loaiHd, topic, maDeTai);
        checkDuplicateCouncilAndCoi(maHoiDong, loaiHd, topic, maDeTai);

        String tenDeTai = maDeTai;
        if (topic.tenDeTai() != null && !topic.tenDeTai().isBlank()) {
            tenDeTai = topic.tenDeTai();
        } else if (req.tenDeTai() != null && !req.tenDeTai().isBlank()) {
            tenDeTai = req.tenDeTai().trim();
        }
        PhanCongDeTai pc = new PhanCongDeTai();
        pc.setMaHoiDong(maHoiDong);
        pc.setMaDeTai(maDeTai);
        pc.setTenDeTai(tenDeTai);
        PhanCongDeTai saved = phanCongRepo.save(pc);
        return new PhanCongDeTaiDTO(saved.getId(), saved.getMaHoiDong(), saved.getMaDeTai(), saved.getTenDeTai());
    }

    private void validateTopicEligibility(HoiDong hd, String loaiHd, DeTaiClient.TopicSummary topic, String maDeTai) {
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

    private void checkDuplicateCouncilAndCoi(String maHoiDong, String loaiHd, DeTaiClient.TopicSummary topic, String maDeTai) {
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
        if (topic.maGvhd() != null && !topic.maGvhd().isBlank()
                && thanhVienRepo.findByMaHoiDong(maHoiDong).stream().anyMatch(tv -> topic.maGvhd().equals(tv.getMaGv()))) {
            throw new IllegalStateException("Vi phạm xung đột lợi ích (COI): GVHD " + topic.maGvhd()
                    + " của đề tài " + maDeTai + " đang là thành viên hội đồng " + maHoiDong + ".");
        }
    }

    @Transactional
    public void xoaHoiDong(String maHoiDong, String authRole) {
        requireManager(authRole);
        HoiDong hd = findHoiDong(maHoiDong);
        thanhVienRepo.deleteByMaHoiDong(maHoiDong);
        phanCongRepo.deleteByMaHoiDong(maHoiDong);
        hoiDongRepo.delete(hd);
    }

    @Transactional
    public void xoaThanhVien(String maHoiDong, Long thanhVienId, String authRole) {
        requireManager(authRole);
        findHoiDong(maHoiDong);
        ThanhVienHoiDong tv = thanhVienRepo.findById(thanhVienId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thành viên hội đồng: " + thanhVienId));
        if (!maHoiDong.equals(tv.getMaHoiDong())) {
            throw new IllegalArgumentException("Thành viên không thuộc hội đồng " + maHoiDong);
        }
        thanhVienRepo.delete(tv);
    }

    @Transactional
    public void goDeTai(String maHoiDong, Long phanCongId, String authRole) {
        requireManager(authRole);
        findHoiDong(maHoiDong);
        PhanCongDeTai pc = phanCongRepo.findById(phanCongId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phân công đề tài: " + phanCongId));
        if (!maHoiDong.equals(pc.getMaHoiDong())) {
            throw new IllegalArgumentException("Đề tài phân công không thuộc hội đồng " + maHoiDong);
        }
        phanCongRepo.delete(pc);
    }
}
