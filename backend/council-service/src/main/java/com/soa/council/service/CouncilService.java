package com.soa.council.service;

import com.soa.council.client.DeTaiLookupClient;
import com.soa.council.client.StorageLookupClient;
import com.soa.council.dto.CouncilDTOs.*;
import com.soa.council.entity.*;
import com.soa.council.repository.*;
import com.soa.council.service.interfaces.ICouncilService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class CouncilService implements ICouncilService {

    private static final Set<String> UNIQUE_COUNCIL_ROLES = Set.of("CHU_TICH", "THU_KY", "PHAN_BIEN_1", "PHAN_BIEN_2");
    private static final Set<String> ALLOWED_COUNCIL_ROLES = Set.of("CHU_TICH", "THU_KY", "PHAN_BIEN_1", "PHAN_BIEN_2", "UY_VIEN");
    private static final Set<String> DEFENSE_ELIGIBLE_STATUSES = Set.of("DA_DUYET", "DANG_THUC_HIEN", "CHO_NGHIEM_THU");
    private static final Set<String> ALLOWED_COUNCIL_TYPES = Set.of("DE_CUONG", "BAO_VE_CHINH_THUC");

    private final HoiDongRepository hoiDongRepository;
    private final ThanhVienHoiDongRepository thanhVienHoiDongRepository;
    private final PhanCongDeTaiRepository phanCongDeTaiRepository;
    private final DeTaiLookupClient deTaiLookupClient;
    private final StorageLookupClient storageLookupClient;

    @Autowired
    public CouncilService(HoiDongRepository hoiDongRepository,
                          ThanhVienHoiDongRepository thanhVienHoiDongRepository,
                          PhanCongDeTaiRepository phanCongDeTaiRepository,
                          DeTaiLookupClient deTaiLookupClient,
                          StorageLookupClient storageLookupClient) {
        this.hoiDongRepository = hoiDongRepository;
        this.thanhVienHoiDongRepository = thanhVienHoiDongRepository;
        this.phanCongDeTaiRepository = phanCongDeTaiRepository;
        this.deTaiLookupClient = deTaiLookupClient;
        this.storageLookupClient = storageLookupClient;
    }

    private HoiDongDTO toDto(HoiDong hd) {
        List<ThanhVienHoiDongDTO> tvList = thanhVienHoiDongRepository.findByMaHoiDong(hd.getMaHoiDong()).stream()
                .map(tv -> new ThanhVienHoiDongDTO(tv.getId(), tv.getMaHoiDong(), tv.getMaGv(), tv.getTenGv(), tv.getVaiTro()))
                .collect(Collectors.toList());

        List<PhanCongDeTaiDTO> dtList = phanCongDeTaiRepository.findByMaHoiDong(hd.getMaHoiDong()).stream()
                .map(pc -> new PhanCongDeTaiDTO(pc.getId(), pc.getMaHoiDong(), pc.getMaDeTai(), pc.getTenDeTai()))
                .collect(Collectors.toList());

        HoiDongDTO dto = new HoiDongDTO(hd.getMaHoiDong(), hd.getTenHoiDong(), hd.getLoaiHoiDong(), hd.getNgayHop(), hd.getDiaDiem(), hd.getTrangThai(), tvList, dtList);
        dto.setMaDot(hd.getMaDot());
        dto.setMaKhoa(hd.getMaKhoa());
        return dto;
    }

    private String generateNextMaHoiDong() {
        int maxNum = 0;
        for (HoiDong existing : hoiDongRepository.findAll()) {
            String code = existing.getMaHoiDong();
            if (code != null && code.toUpperCase(Locale.ROOT).matches("^HD\\d+$")) {
                try {
                    int n = Integer.parseInt(code.substring(2));
                    if (n > maxNum) maxNum = n;
                } catch (NumberFormatException ignored) {}
            }
        }
        int next = maxNum + 1;
        String candidate = next < 10 ? "HD0" + next : "HD" + next;
        while (hoiDongRepository.existsByMaHoiDong(candidate)) {
            next++;
            candidate = next < 10 ? "HD0" + next : "HD" + next;
        }
        return candidate;
    }

    private void requireManager(String authRole) {
        if (!"QUAN_LY".equals(authRole)) {
            throw new SecurityException("Chỉ cán bộ Quản lý NCKH (QUAN_LY) mới có quyền quản trị Hội đồng");
        }
    }

    @Override
    @Transactional
    public HoiDongDTO taoHoiDong(TaoHoiDongRequest req, String authRole) {
        requireManager(authRole);
        if (req == null || req.getTenHoiDong() == null || req.getTenHoiDong().isBlank()) {
            throw new IllegalArgumentException("Tên hội đồng không được để trống");
        }
        String maHoiDong = resolveMaHoiDong(req);
        String loaiHoiDong = resolveLoaiHoiDong(req);
        String maDot = (req.getMaDot() != null && !req.getMaDot().isBlank())
                ? req.getMaDot().trim().toUpperCase(Locale.ROOT)
                : deTaiLookupClient.getActiveCycleCode().orElse(null);
        String resolvedKhoa = (req.getMaKhoa() != null && !req.getMaKhoa().isBlank())
                ? req.getMaKhoa().trim().toUpperCase(Locale.ROOT)
                : null;

        HoiDong hd = new HoiDong();
        hd.setMaHoiDong(maHoiDong);
        hd.setTenHoiDong(req.getTenHoiDong().trim());
        hd.setLoaiHoiDong(loaiHoiDong);
        hd.setMaDot(maDot);
        hd.setMaKhoa(resolvedKhoa);
        hd.setNgayHop(req.getNgayHop());
        hd.setDiaDiem(req.getDiaDiem() != null ? req.getDiaDiem().trim() : null);
        hd.setTrangThai("DANG_HOAT_DONG");

        return toDto(hoiDongRepository.save(hd));
    }

    private String resolveMaHoiDong(TaoHoiDongRequest req) {
        String maHoiDong = (req.getMaHoiDong() != null && !req.getMaHoiDong().isBlank())
                ? req.getMaHoiDong().trim().toUpperCase(Locale.ROOT)
                : generateNextMaHoiDong();
        if (hoiDongRepository.existsByMaHoiDong(maHoiDong)) {
            throw new IllegalArgumentException("Mã hội đồng đã tồn tại: " + maHoiDong);
        }
        return maHoiDong;
    }

    private String resolveLoaiHoiDong(TaoHoiDongRequest req) {
        String loaiHoiDong = (req.getLoaiHoiDong() != null && !req.getLoaiHoiDong().isBlank())
                ? req.getLoaiHoiDong().trim().toUpperCase(Locale.ROOT)
                : "BAO_VE_CHINH_THUC";
        if (!ALLOWED_COUNCIL_TYPES.contains(loaiHoiDong)) {
            throw new IllegalArgumentException("Loại hội đồng chỉ hỗ trợ DE_CUONG (Thu bản thuyết minh) hoặc BAO_VE_CHINH_THUC (Thu bản hoàn thành & nghiệm thu)");
        }
        return loaiHoiDong;
    }

    @Override
    public List<HoiDongDTO> getAllHoiDong() {
        List<HoiDong> hoiDongs = hoiDongRepository.findAll();
        if (hoiDongs.isEmpty()) {
            return Collections.emptyList();
        }

        List<String> maList = hoiDongs.stream().map(HoiDong::getMaHoiDong).collect(Collectors.toList());

        Map<String, List<ThanhVienHoiDongDTO>> tvByHd = thanhVienHoiDongRepository.findByMaHoiDongIn(maList).stream()
                .map(tv -> new ThanhVienHoiDongDTO(tv.getId(), tv.getMaHoiDong(), tv.getMaGv(), tv.getTenGv(), tv.getVaiTro()))
                .collect(Collectors.groupingBy(ThanhVienHoiDongDTO::getMaHoiDong));

        Map<String, List<PhanCongDeTaiDTO>> dtByHd = phanCongDeTaiRepository.findByMaHoiDongIn(maList).stream()
                .map(pc -> new PhanCongDeTaiDTO(pc.getId(), pc.getMaHoiDong(), pc.getMaDeTai(), pc.getTenDeTai()))
                .collect(Collectors.groupingBy(PhanCongDeTaiDTO::getMaHoiDong));

        return hoiDongs.stream()
                .map(hd -> {
                    HoiDongDTO dto = new HoiDongDTO(
                            hd.getMaHoiDong(),
                            hd.getTenHoiDong(),
                            hd.getLoaiHoiDong(),
                            hd.getNgayHop(),
                            hd.getDiaDiem(),
                            hd.getTrangThai(),
                            tvByHd.getOrDefault(hd.getMaHoiDong(), Collections.emptyList()),
                            dtByHd.getOrDefault(hd.getMaHoiDong(), Collections.emptyList())
                    );
                    dto.setMaDot(hd.getMaDot());
                    dto.setMaKhoa(hd.getMaKhoa());
                    return dto;
                })
                .collect(Collectors.toList());
    }

    @Override
    public HoiDongDTO getHoiDongByMa(String maHoiDong) {
        return hoiDongRepository.findByMaHoiDong(maHoiDong)
                .map(this::toDto)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hội đồng có mã: " + maHoiDong));
    }

    @Override
    @Transactional
    public ThanhVienHoiDongDTO phanCongGiangVien(String maHoiDong, PhanCongGVRequest req, String authRole) {
        requireManager(authRole);
        hoiDongRepository.findByMaHoiDong(maHoiDong)
                .orElseThrow(() -> new IllegalArgumentException("Hội đồng không tồn tại: " + maHoiDong));
        if (req == null || req.getMaGv() == null || req.getMaGv().isBlank()
                || req.getTenGv() == null || req.getTenGv().isBlank()) {
            throw new IllegalArgumentException("Vui lòng chọn giảng viên hợp lệ từ danh sách");
        }
        String maGv = req.getMaGv().trim();
        String vaiTro = req.getVaiTro() != null && !req.getVaiTro().isBlank()
                ? req.getVaiTro().trim().toUpperCase(Locale.ROOT)
                : "UY_VIEN";
        if (!ALLOWED_COUNCIL_ROLES.contains(vaiTro)) {
            throw new IllegalArgumentException("Vai trò hội đồng không hợp lệ. Chỉ chấp nhận: " + ALLOWED_COUNCIL_ROLES);
        }

        if (thanhVienHoiDongRepository.existsByMaHoiDongAndMaGv(maHoiDong, maGv)) {
            throw new IllegalArgumentException("Giảng viên " + maGv + " đã thuộc hội đồng " + maHoiDong);
        }
        if (UNIQUE_COUNCIL_ROLES.contains(vaiTro)
                && thanhVienHoiDongRepository.existsByMaHoiDongAndVaiTro(maHoiDong, vaiTro)) {
            throw new IllegalStateException("Hội đồng " + maHoiDong + " đã có giảng viên giữ vai trò " + vaiTro + " rồi");
        }
        checkGvhdTrungTrongHoiDong(maHoiDong, maGv);

        ThanhVienHoiDong tv = new ThanhVienHoiDong();
        tv.setMaHoiDong(maHoiDong);
        tv.setMaGv(maGv);
        tv.setTenGv(req.getTenGv().trim());
        tv.setVaiTro(vaiTro);

        ThanhVienHoiDong saved = thanhVienHoiDongRepository.save(tv);
        return new ThanhVienHoiDongDTO(saved.getId(), saved.getMaHoiDong(), saved.getMaGv(), saved.getTenGv(), saved.getVaiTro());
    }

    private void checkGvhdTrungTrongHoiDong(String maHoiDong, String maGv) {
        for (PhanCongDeTai assignedTopic : phanCongDeTaiRepository.findByMaHoiDong(maHoiDong)) {
            deTaiLookupClient.getTopicSummary(assignedTopic.getMaDeTai()).ifPresent(topic -> {
                if (maGv.equals(topic.maGvhd())) {
                    throw new IllegalStateException("Vi phạm xung đột lợi ích (COI): Giảng viên " + maGv
                            + " là GVHD của đề tài " + topic.maDeTai() + " đã gán vào hội đồng " + maHoiDong + ".");
                }
            });
        }
    }

    @Override
    @Transactional
    public PhanCongDeTaiDTO ganDeTai(String maHoiDong, GanDeTaiRequest req, String authRole) {
        requireManager(authRole);
        HoiDong hd = hoiDongRepository.findByMaHoiDong(maHoiDong)
                .orElseThrow(() -> new IllegalArgumentException("Hội đồng không tồn tại: " + maHoiDong));
        if (req == null || req.getMaDeTai() == null || req.getMaDeTai().isBlank()) {
            throw new IllegalArgumentException("Vui lòng chọn đề tài hợp lệ từ danh sách");
        }
        String maDeTai = req.getMaDeTai().trim();
        if (phanCongDeTaiRepository.existsByMaHoiDongAndMaDeTai(maHoiDong, maDeTai)) {
            throw new IllegalArgumentException("Đề tài " + maDeTai + " đã được gán cho hội đồng " + maHoiDong);
        }

        DeTaiLookupClient.TopicSummary topic = deTaiLookupClient.getTopicSummary(maDeTai)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đề tài " + maDeTai + " trong hệ thống"));

        String loaiHd = hd.getLoaiHoiDong() != null ? hd.getLoaiHoiDong() : "";
        checkDotHopLe(hd, topic, maHoiDong, maDeTai);
        checkHoSoTheoLoaiHoiDong(loaiHd, topic.trangThai() != null ? topic.trangThai() : "", maDeTai);
        checkChuaGanHoiDongCungLoai(maDeTai, loaiHd);
        checkGvhdKhongTrongHoiDong(maHoiDong, topic, maDeTai);

        PhanCongDeTai pc = new PhanCongDeTai();
        pc.setMaHoiDong(maHoiDong);
        pc.setMaDeTai(maDeTai);
        pc.setTenDeTai(topic.tenDeTai() != null && !topic.tenDeTai().isBlank() ? topic.tenDeTai() : req.getTenDeTai().trim());

        PhanCongDeTai saved = phanCongDeTaiRepository.save(pc);
        return new PhanCongDeTaiDTO(saved.getId(), saved.getMaHoiDong(), saved.getMaDeTai(), saved.getTenDeTai());
    }

    private void checkDotHopLe(HoiDong hd, DeTaiLookupClient.TopicSummary topic, String maHoiDong, String maDeTai) {
        String councilCycle = hd.getMaDot() != null ? hd.getMaDot().trim() : "";
        String topicCycle = topic.maDot() != null ? topic.maDot().trim() : "";
        if (!councilCycle.isBlank() && !topicCycle.isBlank() && !councilCycle.equalsIgnoreCase(topicCycle)) {
            throw new IllegalStateException("Đề tài " + maDeTai + " thuộc Đợt " + topicCycle
                    + ", không thể gán vào Hội đồng " + maHoiDong + " của Đợt " + councilCycle + ".");
        }
        String effectiveCycle = !councilCycle.isBlank() ? councilCycle : topicCycle;
        if (!effectiveCycle.isBlank()) {
            deTaiLookupClient.getCycleStatus(effectiveCycle).ifPresent(st -> {
                if ("DONG".equalsIgnoreCase(st)) {
                    throw new IllegalStateException("Đợt NCKH " + effectiveCycle + " đã đóng, không thể gán thêm đề tài vào hội đồng.");
                }
            });
        }
    }

    private void checkHoSoTheoLoaiHoiDong(String loaiHd, String trangThai, String maDeTai) {
        StorageLookupClient.DocumentStatus docStatus = storageLookupClient.getDocumentStatus(maDeTai);
        if ("DE_CUONG".equals(loaiHd)) {
            if (!"CHO_DUYET".equals(trangThai)) {
                throw new IllegalStateException("Hội đồng Thu bản thuyết minh chỉ được gán đề tài đang ở trạng thái CHO_DUYET (đề tài "
                        + maDeTai + " hiện đang ở trạng thái: " + trangThai + ")");
            }
            if (!docStatus.hasThuyetMinh()) {
                throw new IllegalStateException("Đề tài " + maDeTai + " chưa nộp bản thuyết minh (THUYET_MINH). Vui lòng upload bản thuyết minh trước khi đưa vào Hội đồng.");
            }
        } else if ("BAO_VE_CHINH_THUC".equals(loaiHd)) {
            if (!DEFENSE_ELIGIBLE_STATUSES.contains(trangThai)) {
                throw new IllegalStateException("Hội đồng Thu bản hoàn thành & Nghiệm thu chỉ được gán đề tài đã duyệt triển khai (đề tài "
                        + maDeTai + " hiện đang ở trạng thái: " + trangThai + ")");
            }
            if (!docStatus.hasBaoCaoNghiemThu()) {
                throw new IllegalStateException("Đề tài " + maDeTai + " chưa nộp bản báo cáo đã hoàn thành (BAO_CAO_NGHIEM_THU). Vui lòng upload báo cáo nghiệm thu trước khi lập hội đồng nghiệm thu.");
            }
        }
    }

    private void checkChuaGanHoiDongCungLoai(String maDeTai, String loaiHd) {
        for (PhanCongDeTai existing : phanCongDeTaiRepository.findByMaDeTai(maDeTai)) {
            hoiDongRepository.findByMaHoiDong(existing.getMaHoiDong()).ifPresent(otherHd -> {
                if (loaiHd.equals(otherHd.getLoaiHoiDong())) {
                    throw new IllegalStateException("Đề tài " + maDeTai + " đã được gán vào hội đồng "
                            + otherHd.getMaHoiDong() + " cùng loại (" + loaiHd + ") rồi");
                }
            });
        }
    }

    private void checkGvhdKhongTrongHoiDong(String maHoiDong, DeTaiLookupClient.TopicSummary topic, String maDeTai) {
        if (topic.maGvhd() == null || topic.maGvhd().isBlank()) {
            return;
        }
        boolean gvhdInCouncil = thanhVienHoiDongRepository.findByMaHoiDong(maHoiDong).stream()
                .anyMatch(tv -> topic.maGvhd().equals(tv.getMaGv()));
        if (gvhdInCouncil) {
            throw new IllegalStateException("Vi phạm xung đột lợi ích (COI): GVHD " + topic.maGvhd()
                    + " của đề tài " + maDeTai + " đang là thành viên hội đồng " + maHoiDong + ".");
        }
    }

    @Override
    @Transactional
    public void xoaHoiDong(String maHoiDong, String authRole) {
        requireManager(authRole);
        HoiDong hd = hoiDongRepository.findByMaHoiDong(maHoiDong)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hội đồng: " + maHoiDong));
        thanhVienHoiDongRepository.deleteByMaHoiDong(maHoiDong);
        phanCongDeTaiRepository.deleteByMaHoiDong(maHoiDong);
        hoiDongRepository.delete(hd);
    }

    @Override
    @Transactional
    public void xoaThanhVien(String maHoiDong, Long thanhVienId, String authRole) {
        requireManager(authRole);
        hoiDongRepository.findByMaHoiDong(maHoiDong)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hội đồng: " + maHoiDong));
        ThanhVienHoiDong tv = thanhVienHoiDongRepository.findById(thanhVienId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thành viên hội đồng: " + thanhVienId));
        if (!maHoiDong.equals(tv.getMaHoiDong())) {
            throw new IllegalArgumentException("Thành viên không thuộc hội đồng " + maHoiDong);
        }
        thanhVienHoiDongRepository.delete(tv);
    }

    @Override
    @Transactional
    public void goDeTai(String maHoiDong, Long phanCongId, String authRole) {
        requireManager(authRole);
        hoiDongRepository.findByMaHoiDong(maHoiDong)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hội đồng: " + maHoiDong));
        PhanCongDeTai pc = phanCongDeTaiRepository.findById(phanCongId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phân công đề tài: " + phanCongId));
        if (!maHoiDong.equals(pc.getMaHoiDong())) {
            throw new IllegalArgumentException("Đề tài phân công không thuộc hội đồng " + maHoiDong);
        }
        phanCongDeTaiRepository.delete(pc);
    }
}
