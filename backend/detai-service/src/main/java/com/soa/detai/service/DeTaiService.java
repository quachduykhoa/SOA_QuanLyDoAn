package com.soa.detai.service;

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
import jakarta.persistence.criteria.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class DeTaiService {

    private static final Logger log = LoggerFactory.getLogger(DeTaiService.class);
    private static final Set<String> OPEN_FOR_REGISTRATION = Set.of("CHO_DUYET", "DA_DUYET", "DANG_THUC_HIEN");
    private static final Set<String> FINISHED_STATUSES = Set.of("DA_NGHIEM_THU", "DA_HUY", "TU_CHOI");
    private static final int MIN_COUNCIL_QUORUM = 2;
    private static final int MAX_MEMBERS_QNU = 5;
    private static final int MAX_SV_TOPICS_PER_GVHD = 2;

    private final DeTaiRepository deTaiRepository;
    private final DangKyRepository dangKyRepository;
    private final UserClient userClient;
    private final GradingClient gradingClient;
    private final StorageClient storageClient;
    private final CouncilClient councilClient;
    private final DotNghienCuuRepository dotRepository;
    private final AuditLogService auditLogService;
    private final NotificationEventPublisher notificationPublisher;

    @Autowired(required = false)
    private CacheManager cacheManager;

    @Autowired
    public DeTaiService(DeTaiRepository deTaiRepository,
                        DangKyRepository dangKyRepository,
                        UserClient userClient,
                        GradingClient gradingClient,
                        StorageClient storageClient,
                        CouncilClient councilClient,
                        @Autowired(required = false) DotNghienCuuRepository dotRepository,
                        @Autowired(required = false) AuditLogService auditLogService,
                        @Autowired(required = false) NotificationEventPublisher notificationPublisher) {
        this.deTaiRepository = deTaiRepository;
        this.dangKyRepository = dangKyRepository;
        this.userClient = userClient;
        this.gradingClient = gradingClient;
        this.storageClient = storageClient;
        this.councilClient = councilClient;
        this.dotRepository = dotRepository;
        this.auditLogService = auditLogService;
        this.notificationPublisher = notificationPublisher;
    }


    @Cacheable(value = "danhSachDeTai", key = "(#trangThai != null ? #trangThai.trim().toUpperCase() : 'ALL') + '_' + (#maKhoa != null && !#maKhoa.isBlank() ? #maKhoa.trim().toUpperCase() : 'ALL') + '_' + (#authRole != null && !#authRole.isBlank() ? 'AUTH' : 'PUB')")
    public List<DeTaiDTO> getAllDeTai(String trangThai, String maKhoa, String authRole) {
        String khoa = (maKhoa != null && !maKhoa.isBlank()) ? maKhoa.trim().toUpperCase(Locale.ROOT) : null;
        List<DeTai> list;
        if (trangThai != null && !trangThai.trim().isEmpty()) {
            list = deTaiRepository.findByTrangThai(trangThai);
            if (khoa != null) list = list.stream().filter(dt -> khoa.equalsIgnoreCase(dt.getMaKhoa())).toList();
        } else if (khoa != null) {
            list = deTaiRepository.findByMaKhoa(khoa);
        } else {
            list = deTaiRepository.findAll();
        }
        return toDtoList(list, authRole != null && !authRole.isBlank());
    }

    public PageResult<DeTaiDTO> timKiemDeTai(String q, String trangThai, String linhVuc, String maKhoa,
                                             int page, int size, String authRole) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        String khoa = (maKhoa != null && !maKhoa.isBlank()) ? maKhoa.trim().toUpperCase(Locale.ROOT) : null;

        Specification<DeTai> spec = (root, query, cb) -> {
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

        Page<DeTai> dbPage = deTaiRepository.findAll(spec, PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "ngayTao")));
        return new PageResult<>(toDtoList(dbPage.getContent(), authRole != null && !authRole.isBlank()),
                safePage, safeSize, dbPage.getTotalElements(), dbPage.getTotalPages());
    }

    public DeTaiDTO getDeTaiByMa(String maDeTai) {
        return toDto(findDeTaiOrThrow(maDeTai));
    }

    public List<ThanhVienDeTaiDTO> getThanhVienDeTai(String maDeTai) {
        findDeTaiOrThrow(maDeTai);
        return mapMembers(dangKyRepository.findByMaDeTai(maDeTai), "XAC_NHAN", null);
    }

    public List<DeTaiDTO> getDeTaiCuaToi(String maDinhDanh, String role) {
        if ("ADMIN".equals(role) || "QUAN_LY".equals(role)) return getAllDeTai(null, null, role);
        if (maDinhDanh == null || maDinhDanh.isBlank()) return List.of();
        if ("GIANG_VIEN".equals(role)) return toDtoList(deTaiRepository.findByMaGvhd(maDinhDanh), true);

        Set<String> myCodes = dangKyRepository.findByMaSv(maDinhDanh).stream()
                .filter(dk -> "XAC_NHAN".equals(dk.getTrangThai()))
                .map(DangKy::getMaDeTai)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        return myCodes.isEmpty() ? List.of() : toDtoList(deTaiRepository.findByMaDeTaiIn(myCodes), true);
    }

    public List<ThanhVienDeTaiDTO> getDanhSachChoDuyet(String maDeTai, String q, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        if (!isRepresentativeOrAdvisorOrManager(dt, authRole, authMaDinhDanh)) {
            throw new SecurityException("Chỉ giảng viên hướng dẫn hoặc người đại diện nhóm mới có quyền xem danh sách chờ duyệt");
        }
        List<ThanhVienDeTaiDTO> pending = mapMembers(dangKyRepository.findByMaDeTai(maDeTai), "CHO_DUYET", null);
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


    public Map<String, Object> getNhanSuKhaDung(String loaiDeTai, String authRole) {
        boolean isGvTopic = "GIANG_VIEN".equalsIgnoreCase(loaiDeTai);
        DotNghienCuu dot = dotRepository != null ? dotRepository.findFirstByTrangThaiOrderByNgayTaoDesc("DANG_MO").orElse(null) : null;
        String activeDot = dot != null ? dot.getMaDot() : null;

        List<DeTai> activeTopics = deTaiRepository.findAll().stream()
                .filter(t -> !FINISHED_STATUSES.contains(t.getTrangThai())).toList();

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
                        .filter(g -> g.maGv() != null && (isGvTopic || gvCount.getOrDefault(g.maGv().trim(), 0L) < MAX_SV_TOPICS_PER_GVHD))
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

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO createDeTai(TaoDeTaiRequest req, String authRole, String authMaDinhDanh, String authMaKhoa) {
        if ("ADMIN".equals(authRole)) {
            throw new SecurityException("Separation of Duties: Quản trị viên IT (ADMIN) không được tạo đề tài NCKH");
        }
        if (req == null || req.tenDeTai() == null || req.tenDeTai().isBlank()) {
            throw new IllegalArgumentException("Tên đề tài không được để trống");
        }
        String maSv = req.maSvChuNhiem();
        if ("SINH_VIEN".equals(authRole) && authMaDinhDanh != null && !authMaDinhDanh.isBlank()) {
            if (maSv != null && !maSv.isBlank() && !authMaDinhDanh.equals(maSv.trim())) {
                throw new SecurityException("Không được phép tạo đề tài mạo danh mã sinh viên khác");
            }
            maSv = authMaDinhDanh.trim();
        }
        String maGvhd = ("GIANG_VIEN".equals(authRole) && authMaDinhDanh != null && !authMaDinhDanh.isBlank())
                ? authMaDinhDanh.trim() : req.maGvhd();

        int maxMembers = req.soLuongToiDa() != null ? req.soLuongToiDa() : MAX_MEMBERS_QNU;
        double budget = req.kinhPhiDuKien() != null ? req.kinhPhiDuKien() : 15000000.0;
        validateCreateTopicRequest(req, maGvhd, budget, maxMembers);

        String maDeTai = (req.maDeTai() != null && !req.maDeTai().isBlank())
                ? req.maDeTai().trim().toUpperCase(Locale.ROOT)
                : TopicAuthUtils.nextCode("DT", deTaiRepository.findAll().stream().map(DeTai::getMaDeTai).toList());
        if (deTaiRepository.existsByMaDeTai(maDeTai)) {
            throw new IllegalArgumentException("Mã đề tài đã tồn tại: " + maDeTai);
        }

        String resolvedMaDot = resolveOpenCycleCode(req);

        String loaiDeTai = "SINH_VIEN";
        if (!"SINH_VIEN".equals(authRole) && req.loaiDeTai() != null && !req.loaiDeTai().isBlank()) {
            loaiDeTai = req.loaiDeTai().trim().toUpperCase(Locale.ROOT);
        }
        if (!"SINH_VIEN".equals(loaiDeTai) && !"GIANG_VIEN".equals(loaiDeTai)) {
            throw new IllegalArgumentException("Loại đề tài chỉ hỗ trợ SINH_VIEN hoặc GIANG_VIEN");
        }
        checkDinhMucGvhd(maGvhd, loaiDeTai, resolvedMaDot, null);

        boolean hasLeader = maSv != null && !maSv.isBlank();
        if (hasLeader) {
            String leader = maSv.trim();
            verifyActiveStudent(leader);
            DeTai activeTopic = findUnfinishedTopicForStudent(leader, null);
            if (activeTopic != null) {
                throw new IllegalStateException("Sinh viên " + leader + " đang tham gia đề tài " + activeTopic.getMaDeTai()
                        + " (" + activeTopic.getTrangThai() + "), chỉ được tạo hoặc đăng ký đề tài mới sau khi nghiệm thu đề tài cũ");
            }
        }

        String resolvedKhoa = "CNTT";
        if (req.maKhoa() != null && !req.maKhoa().isBlank()) {
            resolvedKhoa = req.maKhoa().trim().toUpperCase(Locale.ROOT);
        } else if (authMaKhoa != null && !authMaKhoa.isBlank()) {
            resolvedKhoa = authMaKhoa.trim().toUpperCase(Locale.ROOT);
        }

        DeTai dt = new DeTai();
        dt.setMaDeTai(maDeTai);
        dt.setTenDeTai(req.tenDeTai().trim());
        dt.setMoTa(req.moTa());
        dt.setLinhVuc(req.linhVuc());
        dt.setKinhPhiDuKien(budget);
        dt.setMaSvChuNhiem(hasLeader ? maSv.trim() : null);
        dt.setMaGvhd(maGvhd);
        dt.setTenGvhd(req.tenGvhd());
        dt.setMaDot(resolvedMaDot);
        dt.setMaKhoa(resolvedKhoa);
        dt.setLoaiDeTai(loaiDeTai);
        dt.setSoLuongHienTai(hasLeader ? 1 : 0);
        dt.setSoLuongToiDa(maxMembers);
        dt.setTrangThai("CHO_DUYET");
        DeTai saved = deTaiRepository.save(dt);

        if (hasLeader) {
            DangKy dk = new DangKy();
            dk.setMaDeTai(saved.getMaDeTai());
            dk.setMaSv(maSv.trim());
            dk.setVaiTroThanhVien("CHU_NHIEM");
            dk.setTrangThai("XAC_NHAN");
            dangKyRepository.save(dk);
        }
        if (auditLogService != null) {
            auditLogService.record(authMaDinhDanh, authRole, resolvedKhoa, "TAO_DE_TAI", saved.getMaDeTai(), "Tạo đề tài mới thuộc khoa " + resolvedKhoa);
        }
        return toDto(saved);
    }

    private void validateCreateTopicRequest(TaoDeTaiRequest req, String maGvhd, double budget, int maxMembers) {
        if (req.linhVuc() == null || req.linhVuc().isBlank()) throw new IllegalArgumentException("Vui lòng chọn lĩnh vực nghiên cứu cho đề tài");
        if (req.moTa() == null || req.moTa().isBlank()) throw new IllegalArgumentException("Vui lòng nhập mô tả đề tài đầy đủ trước khi đăng ký");
        if (maGvhd == null || maGvhd.isBlank()) throw new IllegalArgumentException("Vui lòng chọn giảng viên hướng dẫn cho đề tài");
        if (budget <= 0) throw new IllegalArgumentException("Kinh phí dự kiến phải lớn hơn 0");
        if (maxMembers < 1 || maxMembers > MAX_MEMBERS_QNU) {
            throw new IllegalArgumentException("Số lượng thành viên tối đa phải từ 1 đến " + MAX_MEMBERS_QNU + " (theo TT 26/2021/TT-BGDĐT)");
        }
        assertTitleNotDuplicated(req.tenDeTai(), null);
    }

    private void assertTitleNotDuplicated(String tenDeTai, String excludeMaDeTai) {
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

    private String resolveOpenCycleCode(TaoDeTaiRequest req) {
        if (dotRepository == null) return null;
        DotNghienCuu cycle = (req.maDot() != null && !req.maDot().isBlank())
                ? dotRepository.findByMaDot(req.maDot().trim())
                        .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy Đợt NCKH: " + req.maDot()))
                : dotRepository.findFirstByTrangThaiOrderByNgayTaoDesc("DANG_MO")
                        .orElseThrow(() -> new IllegalStateException("Hiện chưa có Đợt NCKH nào đang mở."));
        verifyCycleWindow(cycle, "DANG_KY");
        return cycle.getMaDot();
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO updateDeTai(String maDeTai, TaoDeTaiRequest req, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        if (!isRepresentativeOrAdvisorOrManager(dt, authRole, authMaDinhDanh)) {
            throw new SecurityException("Chỉ chủ nhiệm/đại diện đề tài, GVHD của đề tài hoặc quản lý mới được sửa thông tin đề tài");
        }
        if (FINISHED_STATUSES.contains(dt.getTrangThai())) {
            throw new IllegalStateException("Không thể sửa đề tài đã nghiệm thu hoặc đã hủy");
        }

        if (req.tenDeTai() != null && !req.tenDeTai().isBlank() && !req.tenDeTai().trim().equals(dt.getTenDeTai())) {
            assertTitleNotDuplicated(req.tenDeTai(), maDeTai);
        }

        if (req.tenDeTai() != null && !req.tenDeTai().isBlank()) dt.setTenDeTai(req.tenDeTai().trim());
        if (req.moTa() != null) dt.setMoTa(req.moTa().trim());
        if (req.linhVuc() != null && !req.linhVuc().isBlank()) dt.setLinhVuc(req.linhVuc().trim());
        if (req.maKhoa() != null && !req.maKhoa().isBlank()) dt.setMaKhoa(req.maKhoa().trim().toUpperCase(Locale.ROOT));
        if (req.kinhPhiDuKien() != null && req.kinhPhiDuKien() > 0) dt.setKinhPhiDuKien(req.kinhPhiDuKien());
        if (req.soLuongToiDa() != null) {
            int minAllowed = Math.max(1, dt.getSoLuongHienTai() != null ? dt.getSoLuongHienTai() : 1);
            if (req.soLuongToiDa() < minAllowed || req.soLuongToiDa() > MAX_MEMBERS_QNU) {
                throw new IllegalArgumentException("Số lượng thành viên tối đa phải từ " + minAllowed + " đến " + MAX_MEMBERS_QNU);
            }
            dt.setSoLuongToiDa(req.soLuongToiDa());
        }
        if ("CHO_DUYET".equals(dt.getTrangThai()) && req.maGvhd() != null && !req.maGvhd().isBlank()) {
            String newGvhd = req.maGvhd().trim();
            if (!newGvhd.equals(dt.getMaGvhd()) && dt.getMaDot() != null) {
                checkDinhMucGvhd(newGvhd, dt.getLoaiDeTai(), dt.getMaDot(), maDeTai);
            }
            dt.setMaGvhd(newGvhd);
            if (req.tenGvhd() != null && !req.tenGvhd().isBlank()) dt.setTenGvhd(req.tenGvhd().trim());
        }

        DeTai saved = deTaiRepository.save(dt);
        if (auditLogService != null) auditLogService.record(authMaDinhDanh, authRole, saved.getMaKhoa(), "CAP_NHAT_DE_TAI", maDeTai, "Cập nhật thông tin đề tài");
        return toDto(saved);
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public void deleteDeTai(String maDeTai, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        if (!isRepresentativeOrAdvisorOrManager(dt, authRole, authMaDinhDanh)) {
            throw new SecurityException("Chỉ giảng viên hướng dẫn, quản lý hoặc SV chủ nhiệm/đại diện mới có quyền xóa đề tài này");
        }
        if (!"QUAN_LY".equals(authRole) && !"DA_HUY".equals(dt.getTrangThai()) && !"TU_CHOI".equals(dt.getTrangThai())) {
            throw new IllegalStateException("Chỉ có thể xóa vĩnh viễn đề tài sau khi đã hủy (DA_HUY) hoặc không được chấp nhận (TU_CHOI)");
        }
        dangKyRepository.deleteByMaDeTai(maDeTai);
        deTaiRepository.delete(dt);
        if (auditLogService != null) auditLogService.record(authMaDinhDanh, authRole, dt.getMaKhoa(), "XOA_DE_TAI", maDeTai, "Xóa vĩnh viễn đề tài");
    }


    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO xetDuyetThuyetMinh(String maDeTai, boolean chapNhan, String lyDo,
                                       String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        double avg = verifyCouncilReviewGate(dt, "CHAM_DE_CUONG", "DE_CUONG", "DE_CUONG", "Đề cương", authRole, authMaDinhDanh);
        if (chapNhan) {
            if (avg < 5.0) throw new IllegalStateException("Điểm trung bình Đề cương đạt " + avg + " (< 5.0 — KHÔNG ĐẠT) nên không thể duyệt đề tài.");
            dt.setTrangThai("DA_DUYET");
            dt.setLyDoTuChoi(null);
        } else {
            if (avg >= 5.0) throw new IllegalStateException("Điểm trung bình Đề cương đạt " + avg + " (>= 5.0 — ĐẠT) nên chỉ Không chấp nhận khi ĐTB < 5.0.");
            dt.setTrangThai("TU_CHOI");
            dt.setLyDoTuChoi((lyDo != null && !lyDo.isBlank()) ? lyDo.trim() : "ĐTB Đề cương đạt " + avg + " (< 5.0) — Hội đồng thuyết minh không chấp nhận");
        }
        DeTai saved = deTaiRepository.save(dt);
        if (auditLogService != null) {
            auditLogService.record(authMaDinhDanh, authRole, dt.getMaKhoa(),
                    chapNhan ? "DUYET_DE_TAI" : "TU_CHOI_DE_TAI", maDeTai, "ĐTB Đề cương=" + avg + " -> " + saved.getTrangThai());
        }
        if (notificationPublisher != null && dt.getMaSvChuNhiem() != null && !dt.getMaSvChuNhiem().isBlank()) {
            notificationPublisher.publish(dt.getMaSvChuNhiem(),
                    chapNhan ? "Đề tài " + maDeTai + " đã được duyệt triển khai" : "Đề tài " + maDeTai + " chưa đạt duyệt thuyết minh",
                    chapNhan ? "Hội đồng đã chấp nhận đề tài (ĐTB: " + avg + "). Bạn đã có thể mở bảng Công việc & Chat nhóm." : "Lý do: " + saved.getLyDoTuChoi());
        }
        return toDto(saved);
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO nopBaoCaoNghiemThu(String maDeTai, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        verifyCycleWindow(resolveCycleForTopic(dt), "NOP_BAO_CAO");
        if (!isRepresentativeOrAdvisorOrManager(dt, authRole, authMaDinhDanh)) {
            throw new SecurityException("Chỉ SV chủ nhiệm/đại diện, GVHD hoặc quản lý mới được gửi báo cáo hoàn thành đề tài");
        }
        if (!"DA_DUYET".equals(dt.getTrangThai()) && !"DANG_THUC_HIEN".equals(dt.getTrangThai())) {
            throw new IllegalStateException("Chỉ đề tài đang ở trạng thái DA_DUYET hoặc DANG_THUC_HIEN mới có thể nộp báo cáo nghiệm thu");
        }
        HoSoStatusClientDTO hoSo = fetchHoSoStatus(maDeTai);
        if (!hoSo.hasBaoCaoNghiemThu()) {
            throw new IllegalStateException("Đề tài " + maDeTai + " chưa có tệp Báo cáo nghiệm thu (BAO_CAO_NGHIEM_THU). Vui lòng upload ở mục Tài liệu trước.");
        }
        dt.setTrangThai("CHO_NGHIEM_THU");
        return toDto(deTaiRepository.save(dt));
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO nghiemThuDeTai(String maDeTai, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        double avg = verifyCouncilReviewGate(dt, "CHAM_NGHIEM_THU", "BAO_VE_CHINH_THUC", "BAO_VE", "Bảo vệ", authRole, authMaDinhDanh);
        if (avg < 5.0) {
            throw new IllegalStateException("Điểm trung bình Bảo vệ đạt " + avg + " (< 5.0 — KHÔNG ĐẠT) nên không thể xác nhận nghiệm thu hoàn thành.");
        }
        dt.setTrangThai("DA_NGHIEM_THU");
        DeTai saved = deTaiRepository.save(dt);
        if (auditLogService != null) {
            auditLogService.record(authMaDinhDanh, authRole, dt.getMaKhoa(), "NGHIEM_THU_DE_TAI", maDeTai, "Nghiệm thu hoàn thành (ĐTB Bảo vệ=" + avg + ")");
        }
        if (notificationPublisher != null && dt.getMaSvChuNhiem() != null && !dt.getMaSvChuNhiem().isBlank()) {
            notificationPublisher.publish(dt.getMaSvChuNhiem(), "Đề tài " + maDeTai + " đã hoàn thành nghiệm thu",
                    "Chúc mừng! Đề tài đã được nghiệm thu thành công với ĐTB Bảo vệ " + avg + ".");
        }
        return toDto(saved);
    }


    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO huyDeTai(String maDeTai, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        boolean isPendingLeader = "CHO_DUYET".equals(dt.getTrangThai()) && isRepresentativeOrAdvisorOrManager(dt, authRole, authMaDinhDanh);
        if (!isPendingLeader) {
            verifyAdvisorOrManager(dt, authRole, authMaDinhDanh,
                    "Chỉ giảng viên hướng dẫn, quản lý hoặc SV chủ nhiệm (khi đề tài đang chờ duyệt) mới có quyền hủy đề tài này");
        }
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
            DeTai saved = deTaiRepository.save(dt);
            if (auditLogService != null) auditLogService.record(authMaDinhDanh, authRole, dt.getMaKhoa(), "HUY_DE_TAI", maDeTai, "Hủy ngay đề tài CHO_DUYET");
            return toDto(saved);
        }
        dt.setTrangThaiTruocHuy(dt.getTrangThai());
        dt.setTrangThai("CHO_HUY");
        dt.setHuyHenLuc(LocalDateTime.now().plusHours(24));
        DeTai saved = deTaiRepository.save(dt);
        if (auditLogService != null) auditLogService.record(authMaDinhDanh, authRole, dt.getMaKhoa(), "DAT_LICH_HUY", maDeTai, "Đặt lịch hủy sau 24h");
        return toDto(saved);
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO boHuyDeTai(String maDeTai, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        verifyAdvisorOrManager(dt, authRole, authMaDinhDanh,
                "Chỉ giảng viên hướng dẫn hoặc cán bộ Quản lý mới có quyền bỏ lịch hủy 24h của đề tài này");
        if (!"CHO_HUY".equals(dt.getTrangThai())) {
            throw new IllegalStateException("Đề tài hiện không nằm trong trạng thái chờ hủy 24 giờ");
        }
        String restored = (dt.getTrangThaiTruocHuy() != null && !dt.getTrangThaiTruocHuy().isBlank()) ? dt.getTrangThaiTruocHuy() : "CHO_DUYET";
        dt.setTrangThai(restored);
        dt.setTrangThaiTruocHuy(null);
        dt.setHuyHenLuc(null);
        DeTai saved = deTaiRepository.save(dt);
        if (auditLogService != null) auditLogService.record(authMaDinhDanh, authRole, dt.getMaKhoa(), "BO_HUY_DE_TAI", maDeTai, "Khôi phục trạng thái " + restored);
        return toDto(saved);
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO giaHanDeTai(String maDeTai, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        if (!"QUAN_LY".equals(authRole)) {
            throw new SecurityException("Chỉ cán bộ Quản lý NCKH (QUAN_LY) mới có quyền gia hạn đề tài");
        }
        if (!"DA_DUYET".equals(dt.getTrangThai()) && !"DANG_THUC_HIEN".equals(dt.getTrangThai())) {
            throw new IllegalStateException("Chỉ có thể gia hạn đề tài đang triển khai hoặc đã duyệt");
        }
        dt.setTrangThai("DANG_THUC_HIEN");
        DeTai saved = deTaiRepository.save(dt);
        if (auditLogService != null) auditLogService.record(authMaDinhDanh, authRole, dt.getMaKhoa(), "GIA_HAN_DE_TAI", maDeTai, "Gia hạn thực hiện đề tài");
        return toDto(saved);
    }

    @Scheduled(fixedDelay = 60000)
    @Transactional
    public void xuLyHuyDeTaiTheoLich() {
        List<DeTai> dueTopics = deTaiRepository.findByTrangThaiAndHuyHenLucLessThanEqual("CHO_HUY", LocalDateTime.now());
        if (dueTopics.isEmpty()) return;
        for (DeTai dt : dueTopics) {
            dt.setTrangThai("DA_HUY");
            dt.setHuyHenLuc(null);
            deTaiRepository.save(dt);
            log.info("Đã tự động hoàn tất hủy đề tài {} sau 24h", dt.getMaDeTai());
        }
        evictTopicCacheAfterCommit();
    }

    private void evictTopicCacheAfterCommit() {
        if (cacheManager == null) return;
        Cache cache = cacheManager.getCache("danhSachDeTai");
        if (cache == null) return;
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    cache.clear();
                }
            });
        } else {
            cache.clear();
        }
    }


    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO phanCongDaiDien(String maDeTai, String maSv, String authRole, String authMaDinhDanh) {
        if (maSv == null || maSv.isBlank()) throw new IllegalArgumentException("Vui lòng chọn mã sinh viên làm đại diện nhóm");
        DeTai dt = findDeTaiOrThrow(maDeTai);
        if (FINISHED_STATUSES.contains(dt.getTrangThai())) {
            throw new IllegalStateException("Không thể đổi đại diện cho đề tài đã kết thúc (" + dt.getTrangThai() + ")");
        }
        verifyAdvisorOrManager(dt, authRole, authMaDinhDanh,
                "Chỉ giảng viên hướng dẫn của đề tài hoặc quản lý mới được phân công người đại diện nhóm");

        List<DangKy> members = dangKyRepository.findByMaDeTai(maDeTai);
        DangKy target = members.stream()
                .filter(m -> maSv.trim().equals(m.getMaSv()) && "XAC_NHAN".equals(m.getTrangThai()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Sinh viên " + maSv + " chưa phải thành viên chính thức của đề tài " + maDeTai));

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
        return toDto(deTaiRepository.save(dt));
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DangKyDTO dangKyDeTai(DangKyRequest req) {
        if (req == null || req.maDeTai() == null || req.maDeTai().isBlank() || req.maSv() == null || req.maSv().isBlank()) {
            throw new IllegalArgumentException("Mã đề tài và mã sinh viên không được để trống");
        }
        String maDeTai = req.maDeTai().trim();
        String maSv = req.maSv().trim();
        DeTai dt = findDeTaiOrThrow(maDeTai);
        verifyCycleWindow(resolveCycleForTopic(dt), "DANG_KY");

        if (!OPEN_FOR_REGISTRATION.contains(dt.getTrangThai())) {
            throw new IllegalStateException("Đề tài hiện không mở đăng ký (trạng thái: " + dt.getTrangThai() + ")");
        }
        boolean incomplete = dt.getTenDeTai() == null || dt.getTenDeTai().isBlank()
                || dt.getLinhVuc() == null || dt.getLinhVuc().isBlank()
                || dt.getMoTa() == null || dt.getMoTa().isBlank()
                || dt.getMaGvhd() == null || dt.getMaGvhd().isBlank()
                || dt.getTenGvhd() == null || dt.getTenGvhd().isBlank()
                || dt.getKinhPhiDuKien() == null || dt.getKinhPhiDuKien() <= 0
                || dt.getSoLuongToiDa() == null || dt.getSoLuongToiDa() < 1;
        if (incomplete) {
            throw new IllegalStateException("Đề tài chưa có đầy đủ thông tin nên chưa thể đăng ký tham gia");
        }
        if (dt.getSoLuongHienTai() >= dt.getSoLuongToiDa()) {
            throw new IllegalStateException("Đề tài đã đủ số lượng thành viên tối đa");
        }

        Optional<DangKy> existingOpt = dangKyRepository.findByMaSvAndMaDeTai(maSv, maDeTai);
        if (existingOpt.isPresent()) {
            String st = existingOpt.get().getTrangThai();
            if ("XAC_NHAN".equals(st)) throw new IllegalStateException("Sinh viên đã là thành viên của đề tài này rồi");
            if ("CHO_DUYET".equals(st)) throw new IllegalStateException("Sinh viên đã gửi yêu cầu tham gia đề tài này và đang chờ duyệt");
        }
        DeTai unfinished = findUnfinishedTopicForStudent(maSv, maDeTai);
        if (unfinished != null) {
            throw new IllegalStateException("Bạn đã đăng ký tham gia đề tài " + unfinished.getMaDeTai()
                    + " (" + unfinished.getTrangThai() + "). Chỉ được đăng ký đề tài mới sau khi nghiệm thu đề tài cũ!");
        }
        verifyActiveStudent(maSv);

        DangKy dk = existingOpt.orElseGet(DangKy::new);
        dk.setMaDeTai(maDeTai);
        dk.setMaSv(maSv);
        dk.setVaiTroThanhVien("THANH_VIEN");
        dk.setTrangThai("CHO_DUYET");
        dk.setNgayDangKy(LocalDateTime.now());
        DangKy saved = dangKyRepository.save(dk);
        return new DangKyDTO(saved.getId(), saved.getMaDeTai(), saved.getMaSv(), saved.getVaiTroThanhVien(), saved.getTrangThai(), saved.getNgayDangKy());
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO duyetThanhVien(String maDeTai, Long dangKyId, boolean chapNhan, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        verifyCycleWindow(resolveCycleForTopic(dt), "DANG_KY");
        if (!isRepresentativeOrAdvisorOrManager(dt, authRole, authMaDinhDanh)) {
            throw new SecurityException("Chỉ giảng viên hướng dẫn hoặc người đại diện nhóm mới có quyền duyệt thành viên vào nhóm");
        }
        DangKy dk = dangKyRepository.findById(dangKyId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy yêu cầu đăng ký: " + dangKyId));
        if (!maDeTai.equals(dk.getMaDeTai())) throw new IllegalArgumentException("Yêu cầu đăng ký không thuộc đề tài " + maDeTai);
        if (!"CHO_DUYET".equals(dk.getTrangThai())) throw new IllegalStateException("Yêu cầu này đã được xử lý trước đó (" + dk.getTrangThai() + ")");

        if (chapNhan) {
            if (dt.getSoLuongHienTai() >= dt.getSoLuongToiDa()) {
                throw new IllegalStateException("Đề tài đã đủ số lượng thành viên tối đa, không thể duyệt thêm");
            }
            DeTai activeOther = findUnfinishedTopicForStudent(dk.getMaSv(), maDeTai);
            if (activeOther != null) {
                throw new IllegalStateException("Sinh viên " + dk.getMaSv() + " đã tham gia đề tài khác (" + activeOther.getMaDeTai() + ")");
            }
            dk.setTrangThai("XAC_NHAN");
            if (dt.getMaSvChuNhiem() == null || dt.getMaSvChuNhiem().isBlank()) {
                dk.setVaiTroThanhVien("CHU_NHIEM");
                dt.setMaSvChuNhiem(dk.getMaSv());
            }
            dt.setSoLuongHienTai((dt.getSoLuongHienTai() != null ? dt.getSoLuongHienTai() : 0) + 1);
            deTaiRepository.save(dt);
        } else {
            dk.setTrangThai("TU_CHOI");
        }
        dangKyRepository.save(dk);
        return toDto(dt);
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO kickThanhVien(String maDeTai, Long dangKyId, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        if (!isRepresentativeOrAdvisorOrManager(dt, authRole, authMaDinhDanh)) {
            throw new SecurityException("Chỉ giảng viên hướng dẫn hoặc người đại diện nhóm mới có quyền xóa thành viên khỏi nhóm");
        }
        DangKy dk = dangKyRepository.findById(dangKyId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thành viên đăng ký: " + dangKyId));
        if (!maDeTai.equals(dk.getMaDeTai())) throw new IllegalArgumentException("Thành viên không thuộc đề tài " + maDeTai);
        if ("CHU_NHIEM".equals(dk.getVaiTroThanhVien()) || "DAI_DIEN".equals(dk.getVaiTroThanhVien())) {
            throw new IllegalStateException("Không thể kick người đại diện / chủ nhiệm nhóm; GVHD hãy chuyển quyền đại diện trước");
        }
        if ("XAC_NHAN".equals(dk.getTrangThai()) && dt.getSoLuongHienTai() != null && dt.getSoLuongHienTai() > 0) {
            dt.setSoLuongHienTai(dt.getSoLuongHienTai() - 1);
            deTaiRepository.save(dt);
        }
        dangKyRepository.delete(dk);
        return toDto(dt);
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public void huyDangKy(Long id, String authRole, String authMaSv) {
        DangKy dk = dangKyRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy lượt đăng ký: " + id));
        DeTai dt = deTaiRepository.findByMaDeTai(dk.getMaDeTai()).orElse(null);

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
        if ("XAC_NHAN".equals(dk.getTrangThai()) && dt != null && dt.getSoLuongHienTai() != null && dt.getSoLuongHienTai() > 0) {
            dt.setSoLuongHienTai(dt.getSoLuongHienTai() - 1);
            deTaiRepository.save(dt);
        }
        dangKyRepository.delete(dk);
    }


    private DeTai findDeTaiOrThrow(String maDeTai) {
        return deTaiRepository.findByMaDeTai(maDeTai)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đề tài: " + maDeTai));
    }

    private double verifyCouncilReviewGate(DeTai dt, String cycleStage, String councilType,
                                           String gradeType, String gradeLabel,
                                           String authRole, String authMaDinhDanh) {
        verifyCycleWindow(resolveCycleForTopic(dt), cycleStage);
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

        verifyTopicEligibleForReview(dt, councilType);
        if (councils.isEmpty()) {
            throw new IllegalStateException("Đề tài " + dt.getMaDeTai() + " chưa được gán vào Hội đồng (" + councilType + ").");
        }
        return calculateIndependentCouncilAverage(dt, gradeType, gradeLabel);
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

    private void verifyTopicEligibleForReview(DeTai dt, String councilType) {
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

        HoSoStatusClientDTO hoSo = fetchHoSoStatus(dt.getMaDeTai());
        if (isProposal && !hoSo.hasThuyetMinh()) {
            throw new IllegalStateException("Đề tài " + dt.getMaDeTai() + " chưa nộp bản thuyết minh (THUYET_MINH).");
        }
        if (!isProposal && !hoSo.hasBaoCaoNghiemThu()) {
            throw new IllegalStateException("Đề tài " + dt.getMaDeTai() + " chưa nộp báo cáo nghiệm thu (BAO_CAO_NGHIEM_THU).");
        }
    }

    private double calculateIndependentCouncilAverage(DeTai dt, String gradeType, String gradeLabel) {
        ApiResponse<List<DiemClientDTO>> diemRes;
        try {
            diemRes = gradingClient.getDiemByDeTai(dt.getMaDeTai());
        } catch (Exception e) {
            throw new IllegalStateException("Không thể kiểm tra điểm " + gradeLabel + " từ grading-service: " + e.getMessage());
        }
        List<DiemClientDTO> valid = (diemRes != null && diemRes.data() != null ? diemRes.data() : List.<DiemClientDTO>of()).stream()
                .filter(s -> gradeType.equalsIgnoreCase(s.loaiDiem()) && s.diemSo() != null)
                .filter(s -> s.maGv() != null && !s.maGv().isBlank() && !s.maGv().equals(dt.getMaGvhd()))
                .toList();
        long distinctGraders = valid.stream().map(DiemClientDTO::maGv).distinct().count();
        if (distinctGraders < MIN_COUNCIL_QUORUM) {
            throw new IllegalStateException("Đề tài " + dt.getMaDeTai() + " cần tối thiểu " + MIN_COUNCIL_QUORUM
                    + " phiếu chấm " + gradeLabel + " độc lập từ Hội đồng (hiện có " + distinctGraders + " phiếu hợp lệ).");
        }
        double rawAvg = valid.stream().mapToDouble(DiemClientDTO::diemSo).average().orElse(0.0);
        return Math.round(rawAvg * 100.0) / 100.0;
    }

    private HoSoStatusClientDTO fetchHoSoStatus(String maDeTai) {
        try {
            ApiResponse<HoSoStatusClientDTO> res = storageClient.getHoSoStatus(maDeTai);
            return (res != null && res.data() != null) ? res.data() : new HoSoStatusClientDTO(maDeTai, false, false, false, 0, 0, 0);
        } catch (Exception e) {
            throw new IllegalStateException("Không thể kiểm tra hồ sơ tài liệu từ storage-service: " + e.getMessage());
        }
    }

    private void checkDinhMucGvhd(String maGvhd, String loaiDeTai, String maDot, String excludeMaDeTai) {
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

    private DotNghienCuu resolveCycleForTopic(DeTai dt) {
        if (dotRepository == null) return null;
        if (dt != null && dt.getMaDot() != null && !dt.getMaDot().isBlank()) {
            return dotRepository.findByMaDot(dt.getMaDot()).orElse(null);
        }
        return dotRepository.findFirstByTrangThaiOrderByNgayTaoDesc("DANG_MO").orElse(null);
    }

    private void verifyCycleWindow(DotNghienCuu dot, String stage) {
        if (dot == null) return;
        if ("DONG".equalsIgnoreCase(dot.getTrangThai())) {
            throw new IllegalStateException("Đợt NCKH " + dot.getMaDot() + " (" + dot.getTenDot() + ") đã đóng.");
        }
        if (!"DANG_MO".equalsIgnoreCase(dot.getTrangThai())) {
            throw new IllegalStateException("Đợt NCKH " + dot.getMaDot() + " hiện chưa mở (" + dot.getTrangThai() + ").");
        }
        LocalDate today = LocalDate.now();
        switch (stage) {
            case "DANG_KY" -> requireWithinWindow(today, dot.getNgayMoDangKy(), dot.getHanDangKy(),
                    "Ngoài thời gian đăng ký Đợt " + dot.getMaDot()
                            + " (" + dot.getNgayMoDangKy() + " → " + dot.getHanDangKy() + ").");
            case "CHAM_DE_CUONG" -> requireWithinWindow(today, dot.getTuNgayChamDeCuong(), dot.getHanChamDeCuong(),
                    "Ngoài thời gian chấm Đề cương Đợt " + dot.getMaDot()
                            + " (" + dot.getTuNgayChamDeCuong() + " → " + dot.getHanChamDeCuong() + ").");
            case "NOP_BAO_CAO" -> requireWithinWindow(today, dot.getNgayMoDangKy(), dot.getHanNopBaoCao(),
                    "Ngoài thời gian nộp Báo cáo hoàn thành Đợt " + dot.getMaDot()
                            + " (" + dot.getNgayMoDangKy() + " → " + dot.getHanNopBaoCao() + ").");
            case "CHAM_NGHIEM_THU" -> requireWithinWindow(today, dot.getTuNgayChamNghiemThu(), dot.getHanChamNghiemThu(),
                    "Ngoài thời gian chấm Nghiệm thu Đợt " + dot.getMaDot()
                            + " (" + dot.getTuNgayChamNghiemThu() + " → " + dot.getHanChamNghiemThu() + ").");
            default -> {}
        }
    }

    private void requireWithinWindow(LocalDate today, LocalDate start, LocalDate end, String message) {
        if (today.isBefore(start) || today.isAfter(end)) {
            throw new IllegalStateException(message);
        }
    }

    private void verifyActiveStudent(String maSv) {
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

    private DeTai findUnfinishedTopicForStudent(String maSv, String excludeMaDeTai) {
        if (maSv == null || maSv.isBlank()) return null;
        List<DangKy> regs = dangKyRepository.findByMaSv(maSv.trim());
        if (regs == null || regs.isEmpty()) return null;
        Set<String> candidateCodes = regs.stream()
                .filter(dk -> "XAC_NHAN".equals(dk.getTrangThai()) || "CHO_DUYET".equals(dk.getTrangThai()))
                .map(DangKy::getMaDeTai)
                .filter(code -> code != null && (excludeMaDeTai == null || !excludeMaDeTai.equals(code)))
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (candidateCodes.isEmpty()) return null;
        return deTaiRepository.findByMaDeTaiIn(candidateCodes).stream()
                .filter(dt -> !FINISHED_STATUSES.contains(dt.getTrangThai()))
                .findFirst()
                .orElse(null);
    }

    private void verifyAdvisorOrManager(DeTai dt, String authRole, String authMaDinhDanh, String errorMessage) {
        if ("QUAN_LY".equals(authRole)) return;
        if ("GIANG_VIEN".equals(authRole) && authMaDinhDanh != null && authMaDinhDanh.equals(dt.getMaGvhd())) return;
        throw new SecurityException(errorMessage);
    }

    private boolean isRepresentativeOrAdvisorOrManager(DeTai dt, String authRole, String authMaDinhDanh) {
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


    private List<DeTaiDTO> toDtoList(List<DeTai> topics, boolean includeSensitive) {
        if (topics == null || topics.isEmpty()) return new ArrayList<>();

        Map<String, SinhVienClientDTO> svMap = null;
        try {
            ApiResponse<List<SinhVienClientDTO>> res = userClient.getAllSinhVien();
            if (res != null && res.data() != null) {
                svMap = res.data().stream().filter(sv -> sv.maSv() != null)
                        .collect(Collectors.toMap(SinhVienClientDTO::maSv, sv -> sv, (a, b) -> a));
            }
        } catch (Exception e) {
            log.debug("Fallback batch students: {}", e.getMessage());
        }

        Map<String, String> gvKhoaMap = null;
        try {
            ApiResponse<List<GiangVienClientDTO>> res = userClient.getAllGiangVien();
            if (res != null && res.data() != null) {
                gvKhoaMap = res.data().stream().filter(gv -> gv.maGv() != null && gv.khoa() != null)
                        .collect(Collectors.toMap(GiangVienClientDTO::maGv, GiangVienClientDTO::khoa, (a, b) -> a));
            }
        } catch (Exception e) {
            log.debug("Fallback batch lecturers: {}", e.getMessage());
        }

        Map<String, String> dotNameMap = dotRepository == null ? Map.of()
                : dotRepository.findAll().stream().filter(d -> d.getMaDot() != null && d.getTenDot() != null)
                        .collect(Collectors.toMap(DotNghienCuu::getMaDot, DotNghienCuu::getTenDot, (a, b) -> a));

        List<DangKy> allRegs = dangKyRepository.findByMaDeTaiIn(topics.stream().map(DeTai::getMaDeTai).toList());
        Map<String, List<DangKy>> regByTopic = (allRegs != null ? allRegs : List.<DangKy>of()).stream()
                .collect(Collectors.groupingBy(DangKy::getMaDeTai));

        Map<String, SinhVienClientDTO> finalSvMap = svMap;
        Map<String, String> finalGvKhoaMap = gvKhoaMap;
        return topics.stream().map(dt -> {
            DeTaiDTO dto = toDto(dt, finalSvMap, finalGvKhoaMap, dotNameMap, regByTopic.getOrDefault(dt.getMaDeTai(), List.of()));
            if (!includeSensitive) {
                dto.dangKyChoDuyetList = new ArrayList<>();
                dto.thanhVienList.forEach(tv -> tv.email = null);
            }
            return dto;
        }).collect(Collectors.toCollection(ArrayList::new));
    }

    private DeTaiDTO toDto(DeTai dt) {
        return toDto(dt, null, null, null, null);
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

        if (gvKhoaMap != null) {
            dto.khoaGvhd = gvKhoaMap.get(dt.getMaGvhd());
        } else if (dt.getMaGvhd() != null && !dt.getMaGvhd().isBlank()) {
            try {
                ApiResponse<GiangVienClientDTO> res = userClient.getGiangVienByMa(dt.getMaGvhd());
                if (res != null && res.data() != null) dto.khoaGvhd = res.data().khoa();
            } catch (Exception ignored) {}
        }
        if (dt.getMaDot() != null) {
            if (dotNameMap != null) {
                dto.tenDot = dotNameMap.get(dt.getMaDot());
            } else if (dotRepository != null) {
                dotRepository.findByMaDot(dt.getMaDot()).ifPresent(dot -> dto.tenDot = dot.getTenDot());
            }
        }

        List<DangKy> regs = preloadedRegs != null ? preloadedRegs : dangKyRepository.findByMaDeTai(dt.getMaDeTai());
        dto.thanhVienList = mapMembers(regs, "XAC_NHAN", svMap);
        dto.dangKyChoDuyetList = mapMembers(regs, "CHO_DUYET", svMap);
        return dto;
    }

    private List<ThanhVienDeTaiDTO> mapMembers(List<DangKy> regs, String status, Map<String, SinhVienClientDTO> svMap) {
        if (regs == null || regs.isEmpty()) return new ArrayList<>();
        return regs.stream()
                .filter(dk -> status.equals(dk.getTrangThai()))
                .map(dk -> {
                    SinhVienClientDTO sv = svMap != null ? svMap.get(dk.getMaSv()) : null;
                    if (sv == null && svMap == null && dk.getMaSv() != null && !dk.getMaSv().isBlank()) {
                        try {
                            ApiResponse<SinhVienClientDTO> res = userClient.getSinhVienByMa(dk.getMaSv());
                            if (res != null) sv = res.data();
                        } catch (Exception ignored) {}
                    }
                    String hoTen = (sv != null && sv.hoTen() != null) ? sv.hoTen() : dk.getMaSv();
                    return new ThanhVienDeTaiDTO(dk.getId(), dk.getMaSv(), hoTen,
                            sv != null ? sv.lop() : null, sv != null ? sv.khoa() : null, sv != null ? sv.email() : null,
                            dk.getVaiTroThanhVien(), dk.getTrangThai(), dk.getNgayDangKy());
                })
                .collect(Collectors.toCollection(ArrayList::new));
    }
}
