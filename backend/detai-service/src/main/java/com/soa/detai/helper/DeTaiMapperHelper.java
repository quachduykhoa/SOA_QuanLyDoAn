package com.soa.detai.helper;

import com.soa.common.dto.ApiResponse;
import com.soa.common.util.TextNormalizer;
import com.soa.detai.client.UserClient;
import com.soa.detai.dto.DeTaiDTOs.*;
import com.soa.detai.entity.DangKy;
import com.soa.detai.entity.DeTai;
import com.soa.detai.entity.DotNghienCuu;
import com.soa.detai.repository.DangKyRepository;
import com.soa.detai.repository.DotNghienCuuRepository;
import jakarta.persistence.criteria.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Component
public class DeTaiMapperHelper {

    private static final Logger log = LoggerFactory.getLogger(DeTaiMapperHelper.class);

    private final DangKyRepository dangKyRepository;
    private final UserClient userClient;
    private final DotNghienCuuRepository dotRepository;

    @Autowired
    public DeTaiMapperHelper(DangKyRepository dangKyRepository,
                             UserClient userClient,
                             @Autowired(required = false) DotNghienCuuRepository dotRepository) {
        this.dangKyRepository = dangKyRepository;
        this.userClient = userClient;
        this.dotRepository = dotRepository;
    }

    public List<DeTaiDTO> toDtoList(List<DeTai> topics, boolean includeSensitive) {
        if (topics == null || topics.isEmpty()) return new ArrayList<>();

        Map<String, SinhVienClientDTO> svMap = loadStudentMap();
        Map<String, String> gvKhoaMap = loadLecturerFacultyMap();
        Map<String, String> dotNameMap = loadCycleNameMap();

        List<DangKy> allRegs = dangKyRepository.findByMaDeTaiIn(topics.stream().map(DeTai::getMaDeTai).toList());
        Map<String, List<DangKy>> regByTopic = (allRegs != null ? allRegs : List.<DangKy>of()).stream()
                .collect(Collectors.groupingBy(DangKy::getMaDeTai));

        return topics.stream().map(dt -> {
            DeTaiDTO dto = toDto(dt, svMap, gvKhoaMap, dotNameMap, regByTopic.getOrDefault(dt.getMaDeTai(), List.of()));
            if (!includeSensitive) {
                dto.dangKyChoDuyetList = new ArrayList<>();
                dto.thanhVienList.forEach(tv -> tv.email = null);
            }
            return dto;
        }).collect(Collectors.toCollection(ArrayList::new));
    }

    public DeTaiDTO toDto(DeTai dt) {
        return toDto(dt, null, null, null, null);
    }

    public List<ThanhVienDeTaiDTO> mapMembers(List<DangKy> regs, String status, Map<String, SinhVienClientDTO> svMap) {
        if (regs == null || regs.isEmpty()) return new ArrayList<>();
        return regs.stream()
                .filter(dk -> status.equals(dk.getTrangThai()))
                .map(dk -> {
                    SinhVienClientDTO sv = svMap != null ? svMap.get(dk.getMaSv()) : fetchSingleStudent(dk.getMaSv());
                    String hoTen = (sv != null && sv.hoTen() != null) ? sv.hoTen() : dk.getMaSv();
                    return new ThanhVienDeTaiDTO(dk.getId(), dk.getMaSv(), hoTen,
                            sv != null ? sv.lop() : null, sv != null ? sv.khoa() : null, sv != null ? sv.email() : null,
                            dk.getVaiTroThanhVien(), dk.getTrangThai(), dk.getNgayDangKy());
                })
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private DeTaiDTO toDto(DeTai dt, Map<String, SinhVienClientDTO> svMap, Map<String, String> gvKhoaMap,
                           Map<String, String> dotNameMap, List<DangKy> preloadedRegs) {
        DeTaiDTO dto = new DeTaiDTO();
        dto.maDeTai = dt.getMaDeTai();
        dto.tenDeTai = dt.getTenDeTai();
        dto.moTa = dt.getMoTa();
        dto.linhVuc = dt.getLinhVuc();
        dto.kinhPhiDuKien = dt.getKinhPhiDuKien();
        dto.maSvChuNhiem = dt.getMaSvChuNhiem();
        dto.maGvhd = dt.getMaGvhd();
        dto.tenGvhd = dt.getTenGvhd();
        dto.maDot = dt.getMaDot();
        dto.maKhoa = dt.getMaKhoa();
        dto.loaiDeTai = dt.getLoaiDeTai();
        dto.soLuongHienTai = dt.getSoLuongHienTai();
        dto.soLuongToiDa = dt.getSoLuongToiDa();
        dto.trangThai = dt.getTrangThai();
        dto.lyDoTuChoi = dt.getLyDoTuChoi();
        dto.trangThaiTruocHuy = dt.getTrangThaiTruocHuy();
        dto.huyHenLuc = dt.getHuyHenLuc();
        dto.ngayTao = dt.getNgayTao();

        dto.khoaGvhd = resolveAdvisorFaculty(dt.getMaGvhd(), gvKhoaMap);
        dto.tenDot = resolveCycleName(dt.getMaDot(), dotNameMap);

        List<DangKy> regs = preloadedRegs != null ? preloadedRegs : dangKyRepository.findByMaDeTai(dt.getMaDeTai());
        dto.thanhVienList = mapMembers(regs, "XAC_NHAN", svMap);
        dto.dangKyChoDuyetList = mapMembers(regs, "CHO_DUYET", svMap);
        return dto;
    }

    private Map<String, SinhVienClientDTO> loadStudentMap() {
        try {
            ApiResponse<List<SinhVienClientDTO>> res = userClient.getAllSinhVien();
            if (res != null && res.data() != null) {
                return res.data().stream().filter(sv -> sv.maSv() != null)
                        .collect(Collectors.toMap(SinhVienClientDTO::maSv, sv -> sv, (a, b) -> a));
            }
        } catch (Exception e) {
            log.debug("Fallback batch students: {}", e.getMessage());
        }
        return null;
    }

    private Map<String, String> loadLecturerFacultyMap() {
        try {
            ApiResponse<List<GiangVienClientDTO>> res = userClient.getAllGiangVien();
            if (res != null && res.data() != null) {
                return res.data().stream().filter(gv -> gv.maGv() != null && gv.khoa() != null)
                        .collect(Collectors.toMap(GiangVienClientDTO::maGv, GiangVienClientDTO::khoa, (a, b) -> a));
            }
        } catch (Exception e) {
            log.debug("Fallback batch lecturers: {}", e.getMessage());
        }
        return null;
    }

    private Map<String, String> loadCycleNameMap() {
        if (dotRepository == null) return Map.of();
        return dotRepository.findAll().stream()
                .filter(d -> d.getMaDot() != null && d.getTenDot() != null)
                .collect(Collectors.toMap(DotNghienCuu::getMaDot, DotNghienCuu::getTenDot, (a, b) -> a));
    }

    private String resolveAdvisorFaculty(String maGvhd, Map<String, String> gvKhoaMap) {
        if (gvKhoaMap != null) return gvKhoaMap.get(maGvhd);
        if (maGvhd == null || maGvhd.isBlank()) return null;
        try {
            ApiResponse<GiangVienClientDTO> res = userClient.getGiangVienByMa(maGvhd);
            return (res != null && res.data() != null) ? res.data().khoa() : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    private String resolveCycleName(String maDot, Map<String, String> dotNameMap) {
        if (maDot == null) return null;
        if (dotNameMap != null) return dotNameMap.get(maDot);
        if (dotRepository == null) return null;
        return dotRepository.findByMaDot(maDot).map(DotNghienCuu::getTenDot).orElse(null);
    }

    private SinhVienClientDTO fetchSingleStudent(String maSv) {
        if (maSv == null || maSv.isBlank()) return null;
        try {
            ApiResponse<SinhVienClientDTO> res = userClient.getSinhVienByMa(maSv);
            return res != null ? res.data() : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    public Specification<DeTai> buildSearchSpec(String q, String trangThai, String linhVuc, String maKhoa) {
        String khoa = (maKhoa != null && !maKhoa.isBlank()) ? maKhoa.trim().toUpperCase(Locale.ROOT) : null;
        return (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (trangThai != null && !trangThai.isBlank()) p.add(cb.equal(root.get("trangThai"), trangThai.trim()));
            if (linhVuc != null && !linhVuc.isBlank()) p.add(cb.like(cb.lower(root.get("linhVuc")), "%" + linhVuc.trim().toLowerCase(Locale.ROOT) + "%"));
            if (khoa != null) p.add(cb.equal(cb.upper(root.get("maKhoa")), khoa));
            if (q != null && !q.isBlank()) {
                String kw = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
                p.add(cb.or(
                        cb.like(cb.lower(root.get("maDeTai")), kw), cb.like(cb.lower(root.get("tenDeTai")), kw),
                        cb.like(cb.lower(root.get("moTa")), kw), cb.like(cb.lower(root.get("linhVuc")), kw),
                        cb.like(cb.lower(root.get("tenGvhd")), kw), cb.like(cb.lower(root.get("maSvChuNhiem")), kw)));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
    }

    public List<ThanhVienDeTaiDTO> filterPendingMembers(List<ThanhVienDeTaiDTO> pending, String q) {
        if (q == null || q.isBlank()) return pending;
        String kw = TextNormalizer.normalizeVietnamese(q).trim();
        return pending.stream()
                .filter(tv -> TextNormalizer.normalizeVietnamese(tv.maSv).contains(kw)
                        || TextNormalizer.normalizeVietnamese(tv.hoTen).contains(kw)
                        || TextNormalizer.normalizeVietnamese(tv.lop).contains(kw)
                        || TextNormalizer.normalizeVietnamese(tv.khoa).contains(kw)
                        || TextNormalizer.normalizeVietnamese(tv.email).contains(kw))
                .toList();
    }

    public Map<String, Object> findAvailablePeople(String loaiDeTai, String authRole, List<DeTai> allTopics) {
        boolean isGvTopic = "GIANG_VIEN".equalsIgnoreCase(loaiDeTai);
        DotNghienCuu dot = dotRepository != null ? dotRepository.findFirstByTrangThaiOrderByNgayTaoDesc("DANG_MO").orElse(null) : null;
        String activeDot = dot != null ? dot.getMaDot() : null;
        List<DeTai> activeTopics = allTopics.stream()
                .filter(t -> !DeTaiRuleHelper.FINISHED_STATUSES.contains(t.getTrangThai())).toList();

        Map<String, Long> gvCount = new HashMap<>();
        Set<String> busySv = new HashSet<>();
        for (DeTai t : activeTopics) {
            if (!"GIANG_VIEN".equalsIgnoreCase(t.getLoaiDeTai())
                    && (activeDot == null || activeDot.equalsIgnoreCase(t.getMaDot()))
                    && t.getMaGvhd() != null && !t.getMaGvhd().isBlank()) {
                gvCount.merge(t.getMaGvhd().trim(), 1L, Long::sum);
            }
            if (t.getMaSvChuNhiem() != null && !t.getMaSvChuNhiem().isBlank()) busySv.add(t.getMaSvChuNhiem().trim());
        }

        List<GiangVienClientDTO> gvList = List.of();
        try {
            ApiResponse<List<GiangVienClientDTO>> res = userClient.getAllGiangVien();
            if (res != null && res.data() != null) {
                gvList = res.data().stream()
                        .filter(g -> g.maGv() != null && (isGvTopic || gvCount.getOrDefault(g.maGv().trim(), 0L) < DeTaiRuleHelper.MAX_SV_TOPICS_PER_GVHD))
                        .toList();
            }
        } catch (Exception ignored) {}

        List<SinhVienClientDTO> svList = List.of();
        if (!isGvTopic && ("GIANG_VIEN".equals(authRole) || "QUAN_LY".equals(authRole))) {
            List<String> codes = activeTopics.stream().map(DeTai::getMaDeTai).toList();
            if (!codes.isEmpty()) {
                for (DangKy dk : dangKyRepository.findByMaDeTaiIn(codes)) {
                    if (("XAC_NHAN".equals(dk.getTrangThai()) || "CHO_DUYET".equals(dk.getTrangThai())) && dk.getMaSv() != null) {
                        busySv.add(dk.getMaSv().trim());
                    }
                }
            }
            try {
                ApiResponse<List<SinhVienClientDTO>> res = userClient.getAllSinhVien();
                if (res != null && res.data() != null) {
                    svList = res.data().stream()
                            .filter(s -> s.maSv() != null && "DANG_HOC".equalsIgnoreCase(s.trangThai()) && !busySv.contains(s.maSv().trim()))
                            .toList();
                }
            } catch (Exception ignored) {}
        }
        return Map.of("giangVien", gvList, "sinhVien", svList);
    }

    public DeTai buildNewTopic(String maDeTai, String maDot, String loaiDeTai, String maSv,
                               String maGvhd, String khoa, double budget, int maxMembers, TaoDeTaiRequest req) {
        DeTai dt = new DeTai();
        dt.setMaDeTai(maDeTai);
        dt.setTenDeTai(req.tenDeTai().trim());
        dt.setMoTa(req.moTa());
        dt.setLinhVuc(req.linhVuc());
        dt.setKinhPhiDuKien(budget);
        dt.setMaSvChuNhiem(maSv);
        dt.setMaGvhd(maGvhd);
        dt.setTenGvhd(req.tenGvhd());
        dt.setMaDot(maDot);
        dt.setMaKhoa(khoa);
        dt.setLoaiDeTai(loaiDeTai);
        dt.setSoLuongHienTai(maSv != null ? 1 : 0);
        dt.setSoLuongToiDa(maxMembers);
        dt.setTrangThai("CHO_DUYET");
        return dt;
    }

    public DangKy buildRegistration(DangKy existing, String maDeTai, String maSv, String role, String status) {
        DangKy dk = existing != null ? existing : new DangKy();
        dk.setMaDeTai(maDeTai);
        dk.setMaSv(maSv);
        dk.setVaiTroThanhVien(role);
        dk.setTrangThai(status);
        dk.setNgayDangKy(LocalDateTime.now());
        return dk;
    }

    public void applyTopicUpdates(DeTai dt, TaoDeTaiRequest req, DeTaiRuleHelper ruleHelper) {
        if (req.tenDeTai() != null && !req.tenDeTai().isBlank() && !req.tenDeTai().trim().equals(dt.getTenDeTai())) {
            ruleHelper.kiemTraTrungTenDeTai(req.tenDeTai(), dt.getMaDeTai());
            dt.setTenDeTai(req.tenDeTai().trim());
        }
        if (req.moTa() != null) dt.setMoTa(req.moTa().trim());
        if (req.linhVuc() != null && !req.linhVuc().isBlank()) dt.setLinhVuc(req.linhVuc().trim());
        if (req.maKhoa() != null && !req.maKhoa().isBlank()) dt.setMaKhoa(req.maKhoa().trim().toUpperCase(Locale.ROOT));
        if (req.kinhPhiDuKien() != null && req.kinhPhiDuKien() > 0) dt.setKinhPhiDuKien(req.kinhPhiDuKien());
        if (req.soLuongToiDa() != null) {
            int minAllowed = Math.max(1, dt.getSoLuongHienTai() != null ? dt.getSoLuongHienTai() : 1);
            if (req.soLuongToiDa() < minAllowed || req.soLuongToiDa() > DeTaiRuleHelper.MAX_MEMBERS_QNU) {
                throw new IllegalArgumentException("Số lượng thành viên tối đa phải từ " + minAllowed + " đến " + DeTaiRuleHelper.MAX_MEMBERS_QNU);
            }
            dt.setSoLuongToiDa(req.soLuongToiDa());
        }
        if ("CHO_DUYET".equals(dt.getTrangThai()) && req.maGvhd() != null && !req.maGvhd().isBlank()) {
            String newGvhd = req.maGvhd().trim();
            if (!newGvhd.equals(dt.getMaGvhd()) && dt.getMaDot() != null) {
                ruleHelper.checkAdvisorQuota(newGvhd, dt.getLoaiDeTai(), dt.getMaDot(), dt.getMaDeTai());
            }
            dt.setMaGvhd(newGvhd);
            if (req.tenGvhd() != null && !req.tenGvhd().isBlank()) dt.setTenGvhd(req.tenGvhd().trim());
        }
    }
}
