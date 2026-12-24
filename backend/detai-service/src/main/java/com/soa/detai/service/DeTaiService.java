package com.soa.detai.service;

import com.soa.common.util.TextNormalizer;
import com.soa.detai.client.CouncilClient;
import com.soa.detai.client.GradingClient;
import com.soa.detai.client.StorageClient;
import com.soa.detai.client.UserClient;
import com.soa.detai.dto.ApiResponse;
import com.soa.detai.dto.DeTaiDTOs.*;
import com.soa.detai.entity.DangKy;
import com.soa.detai.entity.DeTai;
import com.soa.detai.entity.DotNghienCuu;
import com.soa.detai.repository.DangKyRepository;
import com.soa.detai.repository.DeTaiRepository;
import com.soa.detai.repository.DotNghienCuuRepository;
import com.soa.detai.service.interfaces.IDeTaiService;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class DeTaiService implements IDeTaiService {

    private static final Logger log = LoggerFactory.getLogger(DeTaiService.class);
    private static final Set<String> OPEN_FOR_REGISTRATION = Set.of("CHO_DUYET", "DA_DUYET", "DANG_THUC_HIEN");
    private static final Set<String> FINISHED_STATUSES = Set.of("DA_NGHIEM_THU", "DA_HUY", "TU_CHOI");
    private static final Set<String> MANAGER_ROLES = Set.of("QUAN_LY");
    private static final int MIN_COUNCIL_QUORUM = 2;
    private static final int MAX_MEMBERS_QNU = 5;
    private static final int MAX_SV_TOPICS_PER_GVHD = 2;

    private final DeTaiRepository deTaiRepository;
    private final DangKyRepository dangKyRepository;
    private final UserClient userClient;
    private final GradingClient gradingClient;
    private final StorageClient storageClient;
    private final CouncilClient councilClient;
    private final DotNghienCuuRepository dotNghienCuuRepository;
    private final AuditLogService auditLogService;
    private final NotificationEventPublisher notificationEventPublisher;
    private final TopicDuplicateService topicDuplicateService;

    @Autowired(required = false)
    private CacheManager cacheManager;

    private record NguoiTao(String maSv, String maGvhd) {}

    public DeTaiService(DeTaiRepository deTaiRepository,
                        DangKyRepository dangKyRepository,
                        UserClient userClient,
                        GradingClient gradingClient,
                        StorageClient storageClient,
                        CouncilClient councilClient) {
        this(deTaiRepository, dangKyRepository, userClient, gradingClient, storageClient, councilClient, null, null, null, null);
    }

    public DeTaiService(DeTaiRepository deTaiRepository,
                        DangKyRepository dangKyRepository,
                        UserClient userClient,
                        GradingClient gradingClient,
                        StorageClient storageClient,
                        CouncilClient councilClient,
                        DotNghienCuuRepository dotNghienCuuRepository) {
        this(deTaiRepository, dangKyRepository, userClient, gradingClient, storageClient, councilClient, dotNghienCuuRepository, null, null, null);
    }

    @Autowired
    public DeTaiService(DeTaiRepository deTaiRepository,
                        DangKyRepository dangKyRepository,
                        UserClient userClient,
                        GradingClient gradingClient,
                        StorageClient storageClient,
                        CouncilClient councilClient,
                        DotNghienCuuRepository dotNghienCuuRepository,
                        @Autowired(required = false) AuditLogService auditLogService,
                        @Autowired(required = false) NotificationEventPublisher notificationEventPublisher,
                        @Autowired(required = false) TopicDuplicateService topicDuplicateService) {
        this.deTaiRepository = deTaiRepository;
        this.dangKyRepository = dangKyRepository;
        this.userClient = userClient;
        this.gradingClient = gradingClient;
        this.storageClient = storageClient;
        this.councilClient = councilClient;
        this.dotNghienCuuRepository = dotNghienCuuRepository;
        this.auditLogService = auditLogService;
        this.notificationEventPublisher = notificationEventPublisher;
        this.topicDuplicateService = topicDuplicateService;
    }

    private void recordAudit(String actorUser, String actorRole, String actorMaKhoa, String action, String resourceId, String detail) {
        if (auditLogService != null) {
            auditLogService.record(actorUser, actorRole, actorMaKhoa, action, resourceId, detail);
        }
    }

    private void notifySafe(String maNguoiNhan, String tieuDe, String noiDung) {
        if (maNguoiNhan == null || maNguoiNhan.isBlank() || notificationEventPublisher == null) return;
        notificationEventPublisher.publish(maNguoiNhan, tieuDe, noiDung);
    }

    private String resolveEffectiveKhoaFilter(String requestedMaKhoa) {
        return (requestedMaKhoa != null && !requestedMaKhoa.isBlank()) ? requestedMaKhoa.trim().toUpperCase(Locale.ROOT) : null;
    }

    private SinhVienClientDTO resolveStudentInfo(String maSv) {
        if (maSv == null || maSv.isBlank()) return null;
        try {
            ApiResponse<SinhVienClientDTO> res = userClient.getSinhVienByMa(maSv);
            return res != null ? res.getData() : null;
        } catch (Exception e) {
            log.debug("Fallback student info for {}: {}", maSv, e.getMessage());
            return null;
        }
    }

    private String resolveLecturerKhoa(String maGv) {
        if (maGv == null || maGv.isBlank()) return null;
        try {
            ApiResponse<GiangVienClientDTO> res = userClient.getGiangVienByMa(maGv);
            return (res != null && res.getData() != null) ? res.getData().getKhoa() : null;
        } catch (Exception e) {
            log.debug("Fallback lecturer khoa for {}: {}", maGv, e.getMessage());
            return null;
        }
    }

    private List<ThanhVienDeTaiDTO> buildMemberListByStatus(String maDeTai, String expectedStatus) {
        List<DangKy> registrations = dangKyRepository.findByMaDeTai(maDeTai);
        if (registrations == null || registrations.isEmpty()) {
            return List.of();
        }
        return mapMembers(registrations, expectedStatus, loadStudentMapSafe());
    }

    private List<ThanhVienDeTaiDTO> buildMemberList(String maDeTai) {
        return buildMemberListByStatus(maDeTai, "XAC_NHAN");
    }

    private List<ThanhVienDeTaiDTO> buildPendingList(String maDeTai) {
        return buildMemberListByStatus(maDeTai, "CHO_DUYET");
    }

    private DeTaiDTO toDto(DeTai dt) {
        return toDto(dt, null, null, null, null);
    }

    private List<DeTaiDTO> toDtoList(List<DeTai> topics) {
        return toDtoList(topics, true);
    }

    private List<DeTaiDTO> toDtoList(List<DeTai> topics, boolean includeSensitive) {
        if (topics == null || topics.isEmpty()) return new ArrayList<>();

        Map<String, SinhVienClientDTO> svMap = loadStudentMapSafe();
        Map<String, String> gvKhoaMap = loadLecturerKhoaMapSafe();
        Map<String, String> dotNameMap = loadDotNameMapSafe();

        List<String> codes = topics.stream().map(DeTai::getMaDeTai).toList();
        List<DangKy> allRegs = dangKyRepository.findByMaDeTaiIn(codes);
        Map<String, List<DangKy>> regByTopic = (allRegs != null ? allRegs : List.<DangKy>of()).stream()
                .collect(Collectors.groupingBy(DangKy::getMaDeTai));

        return topics.stream()
                .map(dt -> {
                    DeTaiDTO dto = toDto(dt, svMap, gvKhoaMap, dotNameMap, regByTopic.getOrDefault(dt.getMaDeTai(), List.of()));
                    if (!includeSensitive) {
                        dto.setDangKyChoDuyetList(new ArrayList<>());
                        if (dto.getThanhVienList() != null) {
                            dto.getThanhVienList().forEach(tv -> tv.setEmail(null));
                        }
                    }
                    return dto;
                })
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private Map<String, SinhVienClientDTO> loadStudentMapSafe() {
        try {
            ApiResponse<List<SinhVienClientDTO>> res = userClient.getAllSinhVien();
            if (res == null || res.getData() == null) return null;
            return res.getData().stream()
                    .filter(sv -> sv.getMaSv() != null)
                    .collect(Collectors.toMap(SinhVienClientDTO::getMaSv, sv -> sv, (a, b) -> a));
        } catch (Exception e) {
            log.debug("Fallback batch students: {}", e.getMessage());
            return null;
        }
    }

    private Map<String, String> loadLecturerKhoaMapSafe() {
        try {
            ApiResponse<List<GiangVienClientDTO>> res = userClient.getAllGiangVien();
            if (res == null || res.getData() == null) return null;
            Map<String, String> map = new HashMap<>();
            for (GiangVienClientDTO gv : res.getData()) {
                if (gv.getMaGv() != null && gv.getKhoa() != null) {
                    map.put(gv.getMaGv(), gv.getKhoa());
                }
            }
            return map;
        } catch (Exception e) {
            log.debug("Fallback batch lecturers: {}", e.getMessage());
            return null;
        }
    }

    private Map<String, String> loadDotNameMapSafe() {
        if (dotNghienCuuRepository == null) return Map.of();
        Map<String, String> map = new HashMap<>();
        for (DotNghienCuu dot : dotNghienCuuRepository.findAll()) {
            if (dot.getMaDot() != null) map.put(dot.getMaDot(), dot.getTenDot());
        }
        return map;
    }

    private List<ThanhVienDeTaiDTO> mapMembers(List<DangKy> registrations, String expectedStatus, Map<String, SinhVienClientDTO> svMap) {
        if (registrations == null || registrations.isEmpty()) return List.of();
        return registrations.stream()
                .filter(dk -> expectedStatus.equals(dk.getTrangThai()))
                .map(dk -> {
                    SinhVienClientDTO sv = svMap != null ? svMap.get(dk.getMaSv()) : resolveStudentInfo(dk.getMaSv());
                    String hoTen = (sv != null && sv.getHoTen() != null) ? sv.getHoTen() : dk.getMaSv();
                    ThanhVienDeTaiDTO tv = new ThanhVienDeTaiDTO(
                            dk.getId(), dk.getMaSv(), hoTen,
                            dk.getVaiTroThanhVien(), dk.getTrangThai(), dk.getNgayDangKy(), dk.getRutHenLuc());
                    if (sv != null) {
                        tv.setLop(sv.getLop());
                        tv.setKhoa(sv.getKhoa());
                        tv.setEmail(sv.getEmail());
                    }
                    return tv;
                })
                .collect(Collectors.toList());
    }

    private DeTaiDTO toDto(DeTai dt,
                           Map<String, SinhVienClientDTO> svMap,
                           Map<String, String> gvKhoaMap,
                           Map<String, String> dotNameMap,
                           List<DangKy> preloadedRegs) {
        DeTaiDTO dto = new DeTaiDTO(
                dt.getMaDeTai(), dt.getTenDeTai(), dt.getMoTa(), dt.getLinhVuc(), dt.getKinhPhiDuKien(),
                dt.getMaSvChuNhiem(), dt.getMaGvhd(), dt.getTenGvhd(), dt.getSoLuongHienTai(), dt.getSoLuongToiDa(),
                dt.getTrangThai(), dt.getNgayTao()
        );
        dto.setMaDot(dt.getMaDot());
        dto.setMaKhoa(dt.getMaKhoa());
        dto.setLoaiDeTai(dt.getLoaiDeTai());
        dto.setKhoaGvhd(gvKhoaMap != null ? gvKhoaMap.get(dt.getMaGvhd()) : resolveLecturerKhoa(dt.getMaGvhd()));
        if (dt.getMaDot() != null) {
            if (dotNameMap != null) {
                dto.setTenDot(dotNameMap.get(dt.getMaDot()));
            } else if (dotNghienCuuRepository != null) {
                dotNghienCuuRepository.findByMaDot(dt.getMaDot())
                        .ifPresent(dot -> dto.setTenDot(dot.getTenDot()));
            }
        }
        dto.setLyDoTuChoi(dt.getLyDoTuChoi());
        dto.setTrangThaiTruocHuy(dt.getTrangThaiTruocHuy());
        dto.setHuyHenLuc(dt.getHuyHenLuc());
        List<DangKy> regs = preloadedRegs != null ? preloadedRegs : dangKyRepository.findByMaDeTai(dt.getMaDeTai());
        dto.setThanhVienList(mapMembers(regs, "XAC_NHAN", svMap));
        dto.setDangKyChoDuyetList(mapMembers(regs, "CHO_DUYET", svMap));
        return dto;
    }

    private DotNghienCuu resolveCycleForTopic(DeTai dt) {
        if (dotNghienCuuRepository == null) {
            return null;
        }
        if (dt != null && dt.getMaDot() != null && !dt.getMaDot().isBlank()) {
            return dotNghienCuuRepository.findByMaDot(dt.getMaDot()).orElse(null);
        }
        return dotNghienCuuRepository.findFirstByTrangThaiOrderByNgayTaoDesc("DANG_MO").orElse(null);
    }

    private void verifyCycleWindow(DotNghienCuu dot, String stage) {
        if (dot == null) {
            return;
        }
        if ("DONG".equalsIgnoreCase(dot.getTrangThai())) {
            throw new IllegalStateException("Đợt NCKH " + dot.getMaDot() + " (" + dot.getTenDot() + ") đã đóng, không thể thực hiện thao tác này.");
        }
        if (!"DANG_MO".equalsIgnoreCase(dot.getTrangThai())) {
            throw new IllegalStateException("Đợt NCKH " + dot.getMaDot() + " hiện chưa được kích hoạt mở (" + dot.getTrangThai() + ").");
        }
        LocalDate today = LocalDate.now();
        switch (stage) {
            case "DANG_KY" -> {
                if (today.isBefore(dot.getNgayMoDangKy())) {
                    throw new IllegalStateException("Chưa đến thời gian mở đăng ký Đợt " + dot.getMaDot()
                            + " (mở từ ngày " + dot.getNgayMoDangKy() + ").");
                }
                if (today.isAfter(dot.getHanDangKy())) {
                    throw new IllegalStateException("Đã quá hạn đăng ký / chốt nhóm Đợt " + dot.getMaDot()
                            + " (hạn chót: " + dot.getHanDangKy() + ").");
                }
            }
            case "CHAM_DE_CUONG" -> checkTrongKhoangNgay(today, dot.getTuNgayChamDeCuong(), dot.getHanChamDeCuong(),
                    "Ngoài thời gian chấm & xét duyệt Đề cương của Đợt " + dot.getMaDot()
                            + " (quy định: " + dot.getTuNgayChamDeCuong() + " → " + dot.getHanChamDeCuong() + ").");
            case "NOP_BAO_CAO" -> {
                if (today.isAfter(dot.getHanNopBaoCao())) {
                    throw new IllegalStateException("Đã quá hạn nộp Báo cáo hoàn thành của Đợt " + dot.getMaDot()
                            + " (hạn chót: " + dot.getHanNopBaoCao() + ").");
                }
            }
            case "CHAM_NGHIEM_THU" -> checkTrongKhoangNgay(today, dot.getTuNgayChamNghiemThu(), dot.getHanChamNghiemThu(),
                    "Ngoài thời gian chấm Bảo vệ & Nghiệm thu của Đợt " + dot.getMaDot()
                            + " (quy định: " + dot.getTuNgayChamNghiemThu() + " → " + dot.getHanChamNghiemThu() + ").");
            default -> {}
        }
    }

    private void checkTrongKhoangNgay(LocalDate today, LocalDate from, LocalDate to, String msg) {
        if (today.isBefore(from) || today.isAfter(to)) {
            throw new IllegalStateException(msg);
        }
    }

    private DeTai findDeTaiOrThrow(String maDeTai) {
        return deTaiRepository.findByMaDeTai(maDeTai)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đề tài: " + maDeTai));
    }

    private void verifyActiveStudent(String maSv) {
        try {
            ApiResponse<SinhVienClientDTO> svRes = userClient.getSinhVienByMa(maSv);
            if (svRes == null || svRes.getData() == null || !"DANG_HOC".equals(svRes.getData().getTrangThai())) {
                throw new IllegalArgumentException("Sinh viên không hợp lệ hoặc đã bị khóa");
            }
        } catch (feign.FeignException.NotFound e) {
            throw new IllegalArgumentException("Không tìm thấy sinh viên trong hệ thống: " + maSv);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Không thể kết nối đến user-service để xác thực sinh viên: " + e.getMessage());
        }
    }

    @Override
    @Cacheable(value = "danhSachDeTai", key = "(#trangThai != null ? #trangThai.trim().toUpperCase() : 'ALL') + '_' + (#maKhoa != null && !#maKhoa.isBlank() ? #maKhoa.trim().toUpperCase() : 'ALL') + '_' + (#authRole != null && !#authRole.isBlank() ? 'AUTH' : 'PUB')")
    public List<DeTaiDTO> getAllDeTai(String trangThai, String maKhoa, String authRole) {
        String effectiveKhoa = resolveEffectiveKhoaFilter(maKhoa);
        boolean hasTrangThai = trangThai != null && !trangThai.trim().isEmpty();
        List<DeTai> list;
        if (hasTrangThai) {
            list = deTaiRepository.findByTrangThai(trangThai);
            if (effectiveKhoa != null) {
                list = list.stream().filter(dt -> effectiveKhoa.equalsIgnoreCase(dt.getMaKhoa())).toList();
            }
        } else if (effectiveKhoa != null) {
            list = deTaiRepository.findByMaKhoa(effectiveKhoa);
        } else {
            list = deTaiRepository.findAll();
        }
        boolean isAuthenticated = authRole != null && !authRole.isBlank();
        return toDtoList(list, isAuthenticated);
    }

    @Override
    public PageResult<DeTaiDTO> timKiemDeTai(String q, String trangThai, String linhVuc, String maKhoa,
                                             int page, int size, String authRole) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        Specification<DeTai> spec = buildSearchSpec(q, trangThai, linhVuc, resolveEffectiveKhoaFilter(maKhoa));

        Page<DeTai> dbPage = deTaiRepository.findAll(spec, PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "ngayTao")));
        boolean isAuthenticated = authRole != null && !authRole.isBlank();
        List<DeTaiDTO> pageContent = toDtoList(dbPage.getContent(), isAuthenticated);
        return new PageResult<>(pageContent, safePage, safeSize, dbPage.getTotalElements(), dbPage.getTotalPages());
    }

    private Specification<DeTai> buildSearchSpec(String q, String trangThai, String linhVuc, String effectiveKhoa) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (trangThai != null && !trangThai.isBlank()) {
                predicates.add(cb.equal(root.get("trangThai"), trangThai.trim()));
            }
            if (linhVuc != null && !linhVuc.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("linhVuc")), "%" + linhVuc.trim().toLowerCase(Locale.ROOT) + "%"));
            }
            if (effectiveKhoa != null) {
                predicates.add(cb.equal(cb.upper(root.get("maKhoa")), effectiveKhoa));
            }
            if (q != null && !q.isBlank()) {
                String pattern = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("maDeTai")), pattern),
                        cb.like(cb.lower(root.get("tenDeTai")), pattern),
                        cb.like(cb.lower(root.get("moTa")), pattern),
                        cb.like(cb.lower(root.get("linhVuc")), pattern),
                        cb.like(cb.lower(root.get("tenGvhd")), pattern),
                        cb.like(cb.lower(root.get("maSvChuNhiem")), pattern)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    @Override
    public DeTaiDTO getDeTaiByMa(String maDeTai) {
        return toDto(findDeTaiOrThrow(maDeTai));
    }

    @Override
    public List<ThanhVienDeTaiDTO> getThanhVienDeTai(String maDeTai) {
        findDeTaiOrThrow(maDeTai);
        return buildMemberList(maDeTai);
    }

    @Override
    public List<DeTaiDTO> getDeTaiCuaToi(String maDinhDanh, String role) {
        if ("ADMIN".equals(role) || "QUAN_LY".equals(role)) {
            return getAllDeTai(null, null, role);
        }
        if (maDinhDanh == null || maDinhDanh.isBlank()) {
            return List.of();
        }
        if ("GIANG_VIEN".equals(role)) {
            return toDtoList(deTaiRepository.findByMaGvhd(maDinhDanh));
        }
        Set<String> myCodes = dangKyRepository.findByMaSv(maDinhDanh).stream()
                .filter(dk -> "XAC_NHAN".equals(dk.getTrangThai()))
                .map(DangKy::getMaDeTai)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        List<DeTai> results = myCodes.isEmpty() ? List.of() : deTaiRepository.findByMaDeTaiIn(myCodes);
        return toDtoList(results);
    }

    private String generateNextMaDeTai() {
        int maxNum = 0;
        for (DeTai existing : deTaiRepository.findAll()) {
            String code = existing.getMaDeTai();
            if (code != null && code.toUpperCase(Locale.ROOT).matches("^DT\\d+$")) {
                try {
                    int n = Integer.parseInt(code.substring(2));
                    if (n > maxNum) maxNum = n;
                } catch (NumberFormatException ignored) {}
            }
        }
        int next = maxNum + 1;
        String candidate = next < 10 ? "DT0" + next : "DT" + next;
        while (deTaiRepository.existsByMaDeTai(candidate)) {
            next++;
            candidate = next < 10 ? "DT0" + next : "DT" + next;
        }
        return candidate;
    }

    private void validateCompleteTopicRequest(TaoDeTaiRequest req, int maxMembers, double budget) {
        if (req.getLinhVuc() == null || req.getLinhVuc().isBlank()) {
            throw new IllegalArgumentException("Vui lòng chọn lĩnh vực nghiên cứu cho đề tài");
        }
        if (req.getMoTa() == null || req.getMoTa().isBlank()) {
            throw new IllegalArgumentException("Vui lòng nhập mô tả đề tài đầy đủ trước khi đăng ký");
        }
        if (req.getMaGvhd() == null || req.getMaGvhd().isBlank()) {
            throw new IllegalArgumentException("Vui lòng chọn giảng viên hướng dẫn cho đề tài");
        }
        if (budget <= 0) {
            throw new IllegalArgumentException("Kinh phí dự kiến phải lớn hơn 0");
        }
        if (maxMembers < 1 || maxMembers > MAX_MEMBERS_QNU) {
            throw new IllegalArgumentException("Số lượng thành viên tối đa phải từ 1 đến " + MAX_MEMBERS_QNU + " (theo TT 26/2021/TT-BGDĐT)");
        }
    }

    private void verifyTopicCompleteForRegistration(DeTai dt) {
        boolean missing = dt.getTenDeTai() == null || dt.getTenDeTai().isBlank()
                || dt.getLinhVuc() == null || dt.getLinhVuc().isBlank()
                || dt.getMoTa() == null || dt.getMoTa().isBlank()
                || dt.getMaGvhd() == null || dt.getMaGvhd().isBlank()
                || dt.getTenGvhd() == null || dt.getTenGvhd().isBlank()
                || dt.getKinhPhiDuKien() == null || dt.getKinhPhiDuKien() <= 0
                || dt.getSoLuongToiDa() == null || dt.getSoLuongToiDa() < 1;
        if (missing) {
            throw new IllegalStateException("Đề tài chưa có đầy đủ thông tin (tên, lĩnh vực, mô tả, GVHD, kinh phí, sĩ số) nên chưa thể đăng ký tham gia");
        }
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO createDeTai(TaoDeTaiRequest req, String authRole, String authMaDinhDanh, String authMaKhoa) {
        NguoiTao nguoiTao = checkQuyenVaNguoiTao(req, authRole, authMaDinhDanh);
        int maxMembers = req.getSoLuongToiDa() != null ? req.getSoLuongToiDa() : MAX_MEMBERS_QNU;
        double budget = req.getKinhPhiDuKien() != null ? req.getKinhPhiDuKien() : 15000000.0;
        validateCompleteTopicRequest(req, maxMembers, budget);

        if (topicDuplicateService != null) {
            DuplicateCheckResult dup = topicDuplicateService.checkDuplicate(req.getTenDeTai(), req.getMoTa(), null);
            if (dup.isBiChan()) {
                throw new IllegalStateException(dup.getThongDiep());
            }
        }

        String maDeTai = (req.getMaDeTai() != null && !req.getMaDeTai().isBlank())
                ? req.getMaDeTai().trim().toUpperCase(Locale.ROOT)
                : generateNextMaDeTai();
        if (deTaiRepository.existsByMaDeTai(maDeTai)) {
            throw new IllegalArgumentException("Mã đề tài đã tồn tại: " + maDeTai);
        }

        String resolvedMaDot = findDotDangMo(req);
        String loaiDeTai = "SINH_VIEN".equals(authRole)
                ? "SINH_VIEN"
                : ((req.getLoaiDeTai() != null && !req.getLoaiDeTai().isBlank())
                        ? req.getLoaiDeTai().trim().toUpperCase(Locale.ROOT)
                        : "SINH_VIEN");
        if (!"SINH_VIEN".equals(loaiDeTai) && !"GIANG_VIEN".equals(loaiDeTai)) {
            throw new IllegalArgumentException("Loại đề tài chỉ hỗ trợ SINH_VIEN hoặc GIANG_VIEN");
        }
        checkDinhMucGvhd(nguoiTao.maGvhd(), loaiDeTai, resolvedMaDot, null);
        checkChuNhiemHopLe(nguoiTao.maSv());

        String resolvedKhoa = (req.getMaKhoa() != null && !req.getMaKhoa().isBlank())
                ? req.getMaKhoa().trim().toUpperCase(Locale.ROOT)
                : (authMaKhoa != null && !authMaKhoa.isBlank() ? authMaKhoa.trim().toUpperCase(Locale.ROOT) : "CNTT");

        DeTai saved = deTaiRepository.save(buildNewDeTai(maDeTai, req, nguoiTao, resolvedMaDot, resolvedKhoa, loaiDeTai, budget, maxMembers));
        if (nguoiTao.maSv() != null && !nguoiTao.maSv().isBlank()) {
            DangKy dk = new DangKy();
            dk.setMaDeTai(saved.getMaDeTai());
            dk.setMaSv(nguoiTao.maSv().trim());
            dk.setVaiTroThanhVien("CHU_NHIEM");
            dk.setTrangThai("XAC_NHAN");
            dangKyRepository.save(dk);
        }

        recordAudit(authMaDinhDanh, authRole, resolvedKhoa, "TAO_DE_TAI", saved.getMaDeTai(),
                "Tạo đề tài mới thuộc khoa " + resolvedKhoa);
        return toDto(saved);
    }

    private NguoiTao checkQuyenVaNguoiTao(TaoDeTaiRequest req, String authRole, String authMaDinhDanh) {
        if ("ADMIN".equals(authRole)) {
            throw new SecurityException("Separation of Duties: Quản trị viên IT (ADMIN) không được tạo đề tài NCKH");
        }
        if (req == null || req.getTenDeTai() == null || req.getTenDeTai().isBlank()) {
            throw new IllegalArgumentException("Tên đề tài không được để trống");
        }
        String maSv = req.getMaSvChuNhiem();
        if ("SINH_VIEN".equals(authRole) && authMaDinhDanh != null && !authMaDinhDanh.isBlank()) {
            if (maSv != null && !maSv.isBlank() && !authMaDinhDanh.equals(maSv.trim())) {
                throw new SecurityException("Không được phép tạo đề tài mạo danh mã sinh viên khác");
            }
            maSv = authMaDinhDanh.trim();
        }
        String maGvhd = req.getMaGvhd();
        if ("GIANG_VIEN".equals(authRole) && authMaDinhDanh != null && !authMaDinhDanh.isBlank()) {
            maGvhd = authMaDinhDanh.trim();
            req.setMaGvhd(maGvhd);
        }
        return new NguoiTao(maSv, maGvhd);
    }

    private String findDotDangMo(TaoDeTaiRequest req) {
        if (dotNghienCuuRepository == null) {
            return null;
        }
        DotNghienCuu cycle = (req.getMaDot() != null && !req.getMaDot().isBlank())
                ? dotNghienCuuRepository.findByMaDot(req.getMaDot().trim())
                        .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy Đợt NCKH: " + req.getMaDot()))
                : dotNghienCuuRepository.findFirstByTrangThaiOrderByNgayTaoDesc("DANG_MO")
                        .orElseThrow(() -> new IllegalStateException(
                                "Hiện chưa có Đợt NCKH nào đang mở. Quản lý vui lòng tạo hoặc kích hoạt Đợt NCKH trước khi mở đăng ký đề tài."));
        verifyCycleWindow(cycle, "DANG_KY");
        return cycle.getMaDot();
    }

    private void checkDinhMucGvhd(String maGvhd, String loaiDeTai, String maDot, String excludeMaDeTai) {
        if ("GIANG_VIEN".equalsIgnoreCase(loaiDeTai) || maGvhd == null || maGvhd.isBlank()) {
            return;
        }
        String gvhd = maGvhd.trim();
        long activeGuided = deTaiRepository.findByMaGvhd(gvhd).stream()
                .filter(t -> excludeMaDeTai == null || !excludeMaDeTai.equals(t.getMaDeTai()))
                .filter(t -> !"GIANG_VIEN".equalsIgnoreCase(t.getLoaiDeTai()))
                .filter(t -> !FINISHED_STATUSES.contains(t.getTrangThai()))
                .filter(t -> maDot == null || maDot.equalsIgnoreCase(t.getMaDot()))
                .count();
        if (activeGuided >= MAX_SV_TOPICS_PER_GVHD) {
            throw new IllegalStateException("Giảng viên " + gvhd + " đã đạt định mức tối đa "
                    + MAX_SV_TOPICS_PER_GVHD + " đề tài SV trong đợt này (theo TT 26/2021/TT-BGDĐT).");
        }
    }

    private void checkChuNhiemHopLe(String maSv) {
        if (maSv == null || maSv.isBlank()) {
            return;
        }
        String trimmed = maSv.trim();
        verifyActiveStudent(trimmed);
        DeTai activeTopic = findUnfinishedTopicForStudent(trimmed, null);
        if (activeTopic != null) {
            throw new IllegalStateException("Sinh viên " + trimmed + " đang tham gia đề tài " + activeTopic.getMaDeTai()
                    + " (" + activeTopic.getTrangThai() + "), chỉ được tạo hoặc đăng ký đề tài mới sau khi hoàn thành bảo vệ và nghiệm thu đề tài cũ");
        }
    }

    private DeTai buildNewDeTai(String maDeTai, TaoDeTaiRequest req, NguoiTao nguoiTao,
                                String maDot, String maKhoa, String loaiDeTai, double budget, int maxMembers) {
        boolean hasLeader = nguoiTao.maSv() != null && !nguoiTao.maSv().isBlank();
        DeTai dt = new DeTai();
        dt.setMaDeTai(maDeTai);
        dt.setTenDeTai(req.getTenDeTai().trim());
        dt.setMoTa(req.getMoTa());
        dt.setLinhVuc(req.getLinhVuc());
        dt.setKinhPhiDuKien(budget);
        dt.setMaSvChuNhiem(hasLeader ? nguoiTao.maSv().trim() : null);
        dt.setMaGvhd(nguoiTao.maGvhd());
        dt.setTenGvhd(req.getTenGvhd());
        dt.setMaDot(maDot);
        dt.setMaKhoa(maKhoa);
        dt.setLoaiDeTai(loaiDeTai);
        dt.setSoLuongHienTai(hasLeader ? 1 : 0);
        dt.setSoLuongToiDa(maxMembers);
        dt.setTrangThai("CHO_DUYET");
        return dt;
    }

    private void verifyAdvisorOrManager(DeTai dt, String authRole, String authMaDinhDanh, String errorMessage) {
        if (MANAGER_ROLES.contains(authRole)) {
            return;
        }
        boolean isAssignedAdvisor = "GIANG_VIEN".equals(authRole)
                && authMaDinhDanh != null
                && authMaDinhDanh.equals(dt.getMaGvhd());
        if (!isAssignedAdvisor) {
            throw new SecurityException(errorMessage);
        }
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO updateDeTai(String maDeTai, TaoDeTaiRequest req, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        if (!isTopicRepresentativeOrAdvisorOrManager(dt, authRole, authMaDinhDanh)) {
            throw new SecurityException("Chỉ chủ nhiệm/đại diện đề tài, GVHD của đề tài hoặc quản lý mới được sửa thông tin đề tài");
        }
        if (FINISHED_STATUSES.contains(dt.getTrangThai())) {
            throw new IllegalStateException("Không thể sửa đề tài đã nghiệm thu hoặc đã hủy");
        }
        checkTrungKhiSua(dt, req, maDeTai);
        copyFieldsToEntity(dt, req);
        updateGvhd(dt, req, maDeTai);

        DeTai saved = deTaiRepository.save(dt);
        recordAudit(authMaDinhDanh, authRole, saved.getMaKhoa(), "CAP_NHAT_DE_TAI", maDeTai, "Cập nhật thông tin đề tài");
        return toDto(saved);
    }

    private void checkTrungKhiSua(DeTai dt, TaoDeTaiRequest req, String maDeTai) {
        boolean textChanged = (req.getTenDeTai() != null && !req.getTenDeTai().isBlank() && !req.getTenDeTai().trim().equals(dt.getTenDeTai()))
                || (req.getMoTa() != null && !req.getMoTa().trim().equals(dt.getMoTa()));
        if (!textChanged || topicDuplicateService == null) {
            return;
        }
        String candidateTitle = (req.getTenDeTai() != null && !req.getTenDeTai().isBlank()) ? req.getTenDeTai().trim() : dt.getTenDeTai();
        String candidateDesc = req.getMoTa() != null ? req.getMoTa().trim() : dt.getMoTa();
        DuplicateCheckResult dup = topicDuplicateService.checkDuplicate(candidateTitle, candidateDesc, maDeTai);
        if (dup.isBiChan()) {
            throw new IllegalArgumentException(dup.getThongDiep());
        }
    }

    private void copyFieldsToEntity(DeTai dt, TaoDeTaiRequest req) {
        if (req.getTenDeTai() != null && !req.getTenDeTai().isBlank()) dt.setTenDeTai(req.getTenDeTai().trim());
        if (req.getMoTa() != null) dt.setMoTa(req.getMoTa().trim());
        if (req.getLinhVuc() != null && !req.getLinhVuc().isBlank()) dt.setLinhVuc(req.getLinhVuc().trim());
        if (req.getMaKhoa() != null && !req.getMaKhoa().isBlank()) {
            dt.setMaKhoa(req.getMaKhoa().trim().toUpperCase(Locale.ROOT));
        }
        if (req.getKinhPhiDuKien() != null && req.getKinhPhiDuKien() > 0) dt.setKinhPhiDuKien(req.getKinhPhiDuKien());
        if (req.getSoLuongToiDa() != null) {
            int minAllowed = Math.max(1, dt.getSoLuongHienTai() != null ? dt.getSoLuongHienTai() : 1);
            if (req.getSoLuongToiDa() < minAllowed || req.getSoLuongToiDa() > MAX_MEMBERS_QNU) {
                throw new IllegalArgumentException("Số lượng thành viên tối đa phải từ " + minAllowed + " đến " + MAX_MEMBERS_QNU);
            }
            dt.setSoLuongToiDa(req.getSoLuongToiDa());
        }
    }

    private void updateGvhd(DeTai dt, TaoDeTaiRequest req, String maDeTai) {
        if (!"CHO_DUYET".equals(dt.getTrangThai()) || req.getMaGvhd() == null || req.getMaGvhd().isBlank()) {
            return;
        }
        String newGvhd = req.getMaGvhd().trim();
        if (!newGvhd.equals(dt.getMaGvhd()) && dt.getMaDot() != null) {
            checkDinhMucGvhd(newGvhd, dt.getLoaiDeTai(), dt.getMaDot(), maDeTai);
        }
        dt.setMaGvhd(newGvhd);
        if (req.getTenGvhd() != null && !req.getTenGvhd().isBlank()) {
            dt.setTenGvhd(req.getTenGvhd().trim());
        }
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public void deleteDeTai(String maDeTai, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        if (!isTopicRepresentativeOrAdvisorOrManager(dt, authRole, authMaDinhDanh)) {
            throw new SecurityException("Chỉ giảng viên hướng dẫn, quản lý hoặc SV chủ nhiệm/đại diện mới có quyền xóa đề tài này");
        }
        if (!MANAGER_ROLES.contains(authRole)
                && !"DA_HUY".equals(dt.getTrangThai())
                && !"TU_CHOI".equals(dt.getTrangThai())) {
            throw new IllegalStateException("Chỉ có thể xóa vĩnh viễn đề tài sau khi đã hủy (DA_HUY) hoặc không được chấp nhận (TU_CHOI)");
        }
        dangKyRepository.deleteByMaDeTai(maDeTai);
        deTaiRepository.delete(dt);
        recordAudit(authMaDinhDanh, authRole, dt.getMaKhoa(), "XOA_DE_TAI", maDeTai, "Xóa vĩnh viễn đề tài");
    }

    private HoSoStatusClientDTO fetchHoSoStatus(String maDeTai) {
        try {
            ApiResponse<HoSoStatusClientDTO> res = storageClient.getHoSoStatus(maDeTai);
            if (res != null && res.getData() != null) {
                return res.getData();
            }
            return new HoSoStatusClientDTO();
        } catch (Exception e) {
            throw new IllegalStateException("Không thể kiểm tra hồ sơ tài liệu từ storage-service: " + e.getMessage());
        }
    }

    private List<HoiDongClientDTO> getTopicCouncilsByType(String maDeTai, String expectedType) {
        try {
            ApiResponse<List<HoiDongClientDTO>> res = councilClient.getAllHoiDong();
            if (res == null || res.getData() == null) {
                return List.of();
            }
            return res.getData().stream()
                    .filter(hd -> expectedType.equalsIgnoreCase(hd.getLoaiHoiDong()))
                    .filter(hd -> hd.getDeTaiList() != null
                            && hd.getDeTaiList().stream().anyMatch(p -> maDeTai.equals(p.getMaDeTai())))
                    .collect(Collectors.toList());
        } catch (Exception e) {
            throw new IllegalStateException("Không thể kiểm tra hội đồng từ council-service: " + e.getMessage());
        }
    }

    private double calculateIndependentCouncilAverage(DeTai dt, String loaiDiem, String label) {
        try {
            ApiResponse<List<DiemClientDTO>> diemRes = gradingClient.getDiemByDeTai(dt.getMaDeTai());
            List<DiemClientDTO> scores = diemRes != null && diemRes.getData() != null ? diemRes.getData() : List.of();
            List<DiemClientDTO> valid = scores.stream()
                    .filter(s -> loaiDiem.equalsIgnoreCase(s.getLoaiDiem()) && s.getDiemSo() != null)
                    .filter(s -> s.getMaGv() != null && !s.getMaGv().isBlank() && !s.getMaGv().equals(dt.getMaGvhd()))
                    .toList();
            long distinctGraders = valid.stream().map(DiemClientDTO::getMaGv).distinct().count();
            if (distinctGraders < MIN_COUNCIL_QUORUM) {
                throw new IllegalStateException("Đề tài " + dt.getMaDeTai() + " cần tối thiểu " + MIN_COUNCIL_QUORUM
                        + " phiếu chấm " + label + " độc lập từ Hội đồng (hiện có " + distinctGraders + " phiếu hợp lệ).");
            }
            double rawAvg = valid.stream().mapToDouble(DiemClientDTO::getDiemSo).average().orElse(0.0);
            return Math.round(rawAvg * 100.0) / 100.0;
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Không thể kiểm tra điểm " + label + " từ grading-service: " + e.getMessage());
        }
    }

    private void verifyCouncilReviewerOrManager(DeTai dt, String councilType, String authRole,
                                                String authMaDinhDanh, String errorMessage) {
        if (MANAGER_ROLES.contains(authRole)) {
            return;
        }
        if ("GIANG_VIEN".equals(authRole) && authMaDinhDanh != null && !authMaDinhDanh.isBlank()) {
            if (authMaDinhDanh.equals(dt.getMaGvhd())) {
                throw new SecurityException("Vi phạm xung đột lợi ích (COI): Giảng viên hướng dẫn không được tự xét duyệt hoặc nghiệm thu đề tài của chính mình.");
            }
            boolean inCouncil = getTopicCouncilsByType(dt.getMaDeTai(), councilType).stream()
                    .anyMatch(hd -> hd.getThanhVienList() != null
                            && hd.getThanhVienList().stream().anyMatch(tv -> authMaDinhDanh.equals(tv.getMaGv())));
            if (inCouncil) {
                return;
            }
        }
        throw new SecurityException(errorMessage);
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO xetDuyetThuyetMinh(String maDeTai, boolean chapNhan, String lyDo,
                                       String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        double outlineAvg = checkDieuKienDuyetThuyetMinh(dt, maDeTai, authRole, authMaDinhDanh);
        DeTai saved = luuKetQuaDuyet(dt, chapNhan, lyDo, outlineAvg);

        recordAudit(authMaDinhDanh, authRole, dt.getMaKhoa(),
                chapNhan ? "DUYET_DE_TAI" : "TU_CHOI_DE_TAI", maDeTai,
                "ĐTB Đề cương=" + outlineAvg + " -> " + saved.getTrangThai());
        notifySafe(dt.getMaSvChuNhiem(),
                chapNhan ? "Đề tài " + maDeTai + " đã được duyệt triển khai" : "Đề tài " + maDeTai + " chưa đạt duyệt thuyết minh",
                chapNhan ? "Hội đồng đã chấp nhận đề tài (ĐTB: " + outlineAvg + "). Bạn đã có thể mở bảng Công việc & Chat nhóm."
                        : "Lý do: " + saved.getLyDoTuChoi());
        return toDto(saved);
    }

    private double checkDieuKienDuyetThuyetMinh(DeTai dt, String maDeTai, String authRole, String authMaDinhDanh) {
        verifyCycleWindow(resolveCycleForTopic(dt), "CHAM_DE_CUONG");
        verifyCouncilReviewerOrManager(dt, "DE_CUONG", authRole, authMaDinhDanh,
                "Chỉ thành viên Hội đồng thẩm định độc lập hoặc cán bộ Quản lý NCKH mới có quyền xét duyệt đề tài này");
        if (!"CHO_DUYET".equals(dt.getTrangThai())) {
            throw new IllegalStateException("Chỉ có thể xét duyệt thuyết minh cho đề tài đang ở trạng thái CHO_DUYET");
        }
        HoSoStatusClientDTO hoSo = fetchHoSoStatus(maDeTai);
        if (!hoSo.isHasThuyetMinh()) {
            throw new IllegalStateException("Đề tài " + maDeTai + " chưa nộp bản thuyết minh (THUYET_MINH). Vui lòng upload bản thuyết minh trước khi hội đồng xét duyệt.");
        }
        if (getTopicCouncilsByType(maDeTai, "DE_CUONG").isEmpty()) {
            throw new IllegalStateException("Đề tài " + maDeTai + " chưa được gán vào Hội đồng Thu bản thuyết minh (DE_CUONG). Vui lòng lập hội đồng xét duyệt trước.");
        }
        return calculateIndependentCouncilAverage(dt, "DE_CUONG", "Đề cương");
    }

    private DeTai luuKetQuaDuyet(DeTai dt, boolean chapNhan, String lyDo, double outlineAvg) {
        if (chapNhan) {
            if (outlineAvg < 5.0) {
                throw new IllegalStateException("Điểm trung bình Đề cương đạt " + outlineAvg
                        + " (< 5.0 — KHÔNG ĐẠT) nên không thể duyệt đề tài — chỉ có thể chọn Không chấp nhận.");
            }
            dt.setTrangThai("DA_DUYET");
            dt.setLyDoTuChoi(null);
        } else {
            if (outlineAvg >= 5.0) {
                throw new IllegalStateException("Điểm trung bình Đề cương đạt " + outlineAvg
                        + " (>= 5.0 — ĐẠT ngưỡng duyệt) nên đề tài đủ điều kiện chấp nhận; chỉ Không chấp nhận khi ĐTB Đề cương < 5.0.");
            }
            dt.setTrangThai("TU_CHOI");
            dt.setLyDoTuChoi((lyDo != null && !lyDo.isBlank())
                    ? lyDo.trim()
                    : "ĐTB Đề cương đạt " + outlineAvg + " (< 5.0) — Hội đồng thuyết minh không chấp nhận");
        }
        return deTaiRepository.save(dt);
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO nopBaoCaoNghiemThu(String maDeTai, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        verifyCycleWindow(resolveCycleForTopic(dt), "NOP_BAO_CAO");
        if (!isTopicRepresentativeOrAdvisorOrManager(dt, authRole, authMaDinhDanh)) {
            throw new SecurityException("Chỉ SV chủ nhiệm/đại diện, GVHD hoặc quản lý mới được gửi báo cáo hoàn thành đề tài");
        }
        if (!"DA_DUYET".equals(dt.getTrangThai()) && !"DANG_THUC_HIEN".equals(dt.getTrangThai())) {
            throw new IllegalStateException("Chỉ đề tài đang ở trạng thái DA_DUYET hoặc DANG_THUC_HIEN mới có thể nộp báo cáo hoàn thành để nghiệm thu");
        }
        HoSoStatusClientDTO hoSo = fetchHoSoStatus(maDeTai);
        if (!hoSo.isHasBaoCaoNghiemThu()) {
            throw new IllegalStateException("Đề tài " + maDeTai + " chưa có tệp Báo cáo nghiệm thu / hoàn thành (BAO_CAO_NGHIEM_THU). Vui lòng upload báo cáo ở mục Tài liệu trước.");
        }
        dt.setTrangThai("CHO_NGHIEM_THU");
        return toDto(deTaiRepository.save(dt));
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO huyDeTai(String maDeTai, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        boolean isPendingStudentLeader = "CHO_DUYET".equals(dt.getTrangThai())
                && isTopicRepresentativeOrAdvisorOrManager(dt, authRole, authMaDinhDanh);
        if (!isPendingStudentLeader) {
            verifyAdvisorOrManager(dt, authRole, authMaDinhDanh,
                    "Chỉ giảng viên hướng dẫn, quản lý hoặc SV chủ nhiệm (khi đề tài đang chờ duyệt) mới có quyền hủy đề tài này");
        }
        if ("DA_NGHIEM_THU".equals(dt.getTrangThai()) || "DA_HUY".equals(dt.getTrangThai()) || "TU_CHOI".equals(dt.getTrangThai())) {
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
            recordAudit(authMaDinhDanh, authRole, dt.getMaKhoa(), "HUY_DE_TAI", maDeTai, "Hủy ngay đề tài CHO_DUYET");
            return toDto(saved);
        }
        dt.setTrangThaiTruocHuy(dt.getTrangThai());
        dt.setTrangThai("CHO_HUY");
        dt.setHuyHenLuc(LocalDateTime.now().plusHours(24));
        DeTai saved = deTaiRepository.save(dt);
        recordAudit(authMaDinhDanh, authRole, dt.getMaKhoa(), "DAT_LICH_HUY", maDeTai, "Đặt lịch hủy sau 24h");
        return toDto(saved);
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO boHuyDeTai(String maDeTai, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        verifyAdvisorOrManager(dt, authRole, authMaDinhDanh,
                "Chỉ giảng viên hướng dẫn hoặc cán bộ Quản lý mới có quyền bỏ lịch hủy 24h của đề tài này");
        if (!"CHO_HUY".equals(dt.getTrangThai())) {
            throw new IllegalStateException("Đề tài hiện không nằm trong trạng thái chờ hủy 24 giờ");
        }
        String restoredStatus = dt.getTrangThaiTruocHuy() != null && !dt.getTrangThaiTruocHuy().isBlank()
                ? dt.getTrangThaiTruocHuy()
                : "CHO_DUYET";
        dt.setTrangThai(restoredStatus);
        dt.setTrangThaiTruocHuy(null);
        dt.setHuyHenLuc(null);
        DeTai saved = deTaiRepository.save(dt);
        recordAudit(authMaDinhDanh, authRole, dt.getMaKhoa(), "BO_HUY_DE_TAI", maDeTai, "Khôi phục trạng thái " + restoredStatus);
        return toDto(saved);
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO giaHanDeTai(String maDeTai, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        if (!MANAGER_ROLES.contains(authRole)) {
            throw new SecurityException("Chỉ cán bộ Quản lý NCKH (QUAN_LY) mới có quyền gia hạn đề tài");
        }
        if (!"DA_DUYET".equals(dt.getTrangThai()) && !"DANG_THUC_HIEN".equals(dt.getTrangThai())) {
            throw new IllegalStateException("Chỉ có thể gia hạn đề tài đang triển khai hoặc đã duyệt");
        }
        dt.setTrangThai("DANG_THUC_HIEN");
        DeTai saved = deTaiRepository.save(dt);
        recordAudit(authMaDinhDanh, authRole, dt.getMaKhoa(), "GIA_HAN_DE_TAI", maDeTai, "Gia hạn thực hiện đề tài");
        return toDto(saved);
    }

    private DeTai findUnfinishedTopicForStudent(String maSv, String excludeMaDeTai) {
        if (maSv == null || maSv.isBlank()) return null;
        List<DangKy> regs = dangKyRepository.findByMaSv(maSv.trim());
        if (regs == null) return null;
        for (DangKy dk : regs) {
            if (!"XAC_NHAN".equals(dk.getTrangThai()) && !"CHO_DUYET".equals(dk.getTrangThai())) {
                continue;
            }
            if (excludeMaDeTai != null && excludeMaDeTai.equals(dk.getMaDeTai())) {
                continue;
            }
            Optional<DeTai> dtOpt = deTaiRepository.findByMaDeTai(dk.getMaDeTai());
            if (dtOpt.isPresent() && !FINISHED_STATUSES.contains(dtOpt.get().getTrangThai())) {
                return dtOpt.get();
            }
        }
        return null;
    }

    private boolean isTopicRepresentativeOrAdvisorOrManager(DeTai dt, String authRole, String authMaDinhDanh) {
        if (MANAGER_ROLES.contains(authRole)) {
            return true;
        }
        if (authMaDinhDanh == null || authMaDinhDanh.isBlank()) {
            return false;
        }
        if ("GIANG_VIEN".equals(authRole)) {
            return authMaDinhDanh.equals(dt.getMaGvhd());
        }
        if ("SINH_VIEN".equals(authRole)) {
            if (authMaDinhDanh.equals(dt.getMaSvChuNhiem())) {
                return true;
            }
            return dangKyRepository.findByMaSvAndMaDeTai(authMaDinhDanh, dt.getMaDeTai())
                    .map(dk -> "XAC_NHAN".equals(dk.getTrangThai())
                            && ("DAI_DIEN".equals(dk.getVaiTroThanhVien()) || "CHU_NHIEM".equals(dk.getVaiTroThanhVien())))
                    .orElse(false);
        }
        return false;
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO nghiemThuDeTai(String maDeTai, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        verifyCycleWindow(resolveCycleForTopic(dt), "CHAM_NGHIEM_THU");
        verifyCouncilReviewerOrManager(dt, "BAO_VE_CHINH_THUC", authRole, authMaDinhDanh,
                "Chỉ thành viên Hội đồng nghiệm thu độc lập hoặc cán bộ Quản lý NCKH mới có quyền xác nhận nghiệm thu đề tài");
        if (FINISHED_STATUSES.contains(dt.getTrangThai()) || "CHO_HUY".equals(dt.getTrangThai())) {
            throw new IllegalStateException("Đề tài đã kết thúc hoặc đang chờ hủy: " + dt.getTrangThai());
        }
        if ("CHO_DUYET".equals(dt.getTrangThai())) {
            throw new IllegalStateException("Đề tài chưa được duyệt triển khai nên chưa thể nghiệm thu");
        }
        HoSoStatusClientDTO hoSo = fetchHoSoStatus(maDeTai);
        if (!hoSo.isHasBaoCaoNghiemThu()) {
            throw new IllegalStateException("Đề tài " + maDeTai + " chưa nộp bản báo cáo đã hoàn thành (BAO_CAO_NGHIEM_THU) nên chưa thể nghiệm thu");
        }
        if (getTopicCouncilsByType(maDeTai, "BAO_VE_CHINH_THUC").isEmpty()) {
            throw new IllegalStateException("Đề tài " + maDeTai + " chưa được gán vào Hội đồng Thu bản hoàn thành & Nghiệm thu (BAO_VE_CHINH_THUC)");
        }
        double avg = calculateIndependentCouncilAverage(dt, "BAO_VE", "Bảo vệ");
        if (avg < 5.0) {
            throw new IllegalStateException("Điểm trung bình Bảo vệ đạt " + avg
                    + " (< 5.0 — KHÔNG ĐẠT) nên không thể xác nhận nghiệm thu hoàn thành đề tài.");
        }
        dt.setTrangThai("DA_NGHIEM_THU");
        DeTai saved = deTaiRepository.save(dt);
        recordAudit(authMaDinhDanh, authRole, dt.getMaKhoa(), "NGHIEM_THU_DE_TAI", maDeTai,
                "Nghiệm thu hoàn thành (ĐTB Bảo vệ=" + avg + ")");
        notifySafe(dt.getMaSvChuNhiem(),
                "Đề tài " + maDeTai + " đã hoàn thành nghiệm thu",
                "Chúc mừng! Đề tài đã được nghiệm thu thành công với ĐTB Bảo vệ " + avg + ".");
        return toDto(saved);
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO phanCongDaiDien(String maDeTai, String maSv, String authRole, String authMaDinhDanh) {
        if (maSv == null || maSv.isBlank()) {
            throw new IllegalArgumentException("Vui lòng chọn mã sinh viên làm đại diện nhóm");
        }
        DeTai dt = findDeTaiOrThrow(maDeTai);
        if (FINISHED_STATUSES.contains(dt.getTrangThai())) {
            throw new IllegalStateException("Không thể đổi đại diện cho đề tài đã kết thúc (" + dt.getTrangThai() + ")");
        }

        verifyAdvisorOrManager(dt, authRole, authMaDinhDanh,
                "Chỉ giảng viên hướng dẫn của đề tài hoặc quản lý mới được phân công người đại diện nhóm");

        List<DangKy> members = dangKyRepository.findByMaDeTai(maDeTai);
        DangKy targetMember = members.stream()
                .filter(m -> maSv.trim().equals(m.getMaSv()) && "XAC_NHAN".equals(m.getTrangThai()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Sinh viên " + maSv + " chưa phải thành viên chính thức của đề tài " + maDeTai));

        for (DangKy member : members) {
            if ("DAI_DIEN".equals(member.getVaiTroThanhVien()) || "CHU_NHIEM".equals(member.getVaiTroThanhVien())) {
                member.setVaiTroThanhVien("THANH_VIEN");
                dangKyRepository.save(member);
            }
        }

        targetMember.setVaiTroThanhVien("DAI_DIEN");
        targetMember.setRutHenLuc(null);
        dangKyRepository.save(targetMember);

        dt.setMaSvChuNhiem(targetMember.getMaSv());
        return toDto(deTaiRepository.save(dt));
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DangKyDTO dangKyDeTai(DangKyRequest req) {
        if (req == null || req.getMaDeTai() == null || req.getMaDeTai().isBlank()
                || req.getMaSv() == null || req.getMaSv().isBlank()) {
            throw new IllegalArgumentException("Mã đề tài và mã sinh viên không được để trống");
        }
        String maDeTai = req.getMaDeTai().trim();
        String maSv = req.getMaSv().trim();
        DeTai dt = findDeTaiOrThrow(maDeTai);
        checkDeTaiMoDangKy(dt);
        Optional<DangKy> existingOpt = checkSinhVienDuDieuKien(maSv, maDeTai);

        DangKy dk = existingOpt.orElseGet(DangKy::new);
        dk.setMaDeTai(maDeTai);
        dk.setMaSv(maSv);
        dk.setVaiTroThanhVien("THANH_VIEN");
        dk.setTrangThai("CHO_DUYET");
        dk.setNgayDangKy(LocalDateTime.now());

        DangKy saved = dangKyRepository.save(dk);
        return new DangKyDTO(saved.getId(), saved.getMaDeTai(), saved.getMaSv(), saved.getVaiTroThanhVien(), saved.getTrangThai(), saved.getNgayDangKy());
    }

    private void checkDeTaiMoDangKy(DeTai dt) {
        verifyCycleWindow(resolveCycleForTopic(dt), "DANG_KY");
        if (!OPEN_FOR_REGISTRATION.contains(dt.getTrangThai())) {
            throw new IllegalStateException("Đề tài hiện không mở đăng ký (trạng thái: " + dt.getTrangThai() + ")");
        }
        verifyTopicCompleteForRegistration(dt);
        if (dt.getSoLuongHienTai() >= dt.getSoLuongToiDa()) {
            throw new IllegalStateException("Đề tài đã đủ số lượng thành viên tối đa");
        }
    }

    private Optional<DangKy> checkSinhVienDuDieuKien(String maSv, String maDeTai) {
        Optional<DangKy> existingOpt = dangKyRepository.findByMaSvAndMaDeTai(maSv, maDeTai);
        if (existingOpt.isPresent()) {
            String st = existingOpt.get().getTrangThai();
            if ("XAC_NHAN".equals(st)) {
                throw new IllegalStateException("Sinh viên đã là thành viên của đề tài này rồi");
            }
            if ("CHO_DUYET".equals(st)) {
                throw new IllegalStateException("Sinh viên đã gửi yêu cầu tham gia đề tài này và đang chờ duyệt");
            }
        }
        DeTai unfinished = findUnfinishedTopicForStudent(maSv, maDeTai);
        if (unfinished != null) {
            throw new IllegalStateException("Bạn đã đăng ký tham gia đề tài " + unfinished.getMaDeTai()
                    + " (" + unfinished.getTrangThai() + "). Chỉ được đăng ký đề tài mới sau khi hoàn thành bảo vệ và được chấm điểm nghiệm thu đề tài trước đó!");
        }
        verifyActiveStudent(maSv);
        return existingOpt;
    }

    @Override
    public List<ThanhVienDeTaiDTO> getDanhSachChoDuyet(String maDeTai, String q, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        if (!isTopicRepresentativeOrAdvisorOrManager(dt, authRole, authMaDinhDanh)) {
            throw new SecurityException("Chỉ giảng viên hướng dẫn hoặc người đại diện nhóm mới có quyền xem danh sách chờ duyệt");
        }
        List<ThanhVienDeTaiDTO> pending = buildPendingList(maDeTai);
        if (q == null || q.isBlank()) {
            return pending;
        }
        String keyword = TextNormalizer.normalizeVietnamese(q).trim();
        return pending.stream()
                .filter(tv -> TextNormalizer.normalizeVietnamese(tv.getMaSv()).trim().contains(keyword)
                        || TextNormalizer.normalizeVietnamese(tv.getHoTen()).trim().contains(keyword)
                        || TextNormalizer.normalizeVietnamese(tv.getLop()).trim().contains(keyword)
                        || TextNormalizer.normalizeVietnamese(tv.getKhoa()).trim().contains(keyword)
                        || TextNormalizer.normalizeVietnamese(tv.getEmail()).trim().contains(keyword))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO duyetThanhVien(String maDeTai, Long dangKyId, boolean chapNhan, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        verifyCycleWindow(resolveCycleForTopic(dt), "DANG_KY");
        if (!isTopicRepresentativeOrAdvisorOrManager(dt, authRole, authMaDinhDanh)) {
            throw new SecurityException("Chỉ giảng viên hướng dẫn hoặc người đại diện nhóm mới có quyền duyệt thành viên vào nhóm");
        }

        DangKy dk = dangKyRepository.findById(dangKyId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy yêu cầu đăng ký: " + dangKyId));
        if (!maDeTai.equals(dk.getMaDeTai())) {
            throw new IllegalArgumentException("Yêu cầu đăng ký không thuộc đề tài " + maDeTai);
        }
        if (!"CHO_DUYET".equals(dk.getTrangThai())) {
            throw new IllegalStateException("Yêu cầu này đã được xử lý trước đó (" + dk.getTrangThai() + ")");
        }

        if (chapNhan) {
            chapNhanThanhVien(dt, dk, maDeTai);
        } else {
            dk.setTrangThai("TU_CHOI");
        }
        dangKyRepository.save(dk);
        return toDto(dt);
    }

    private void chapNhanThanhVien(DeTai dt, DangKy dk, String maDeTai) {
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
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO kickThanhVien(String maDeTai, Long dangKyId, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        if (!isTopicRepresentativeOrAdvisorOrManager(dt, authRole, authMaDinhDanh)) {
            throw new SecurityException("Chỉ giảng viên hướng dẫn hoặc người đại diện nhóm mới có quyền xóa thành viên khỏi nhóm");
        }
        DangKy dk = dangKyRepository.findById(dangKyId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thành viên đăng ký: " + dangKyId));
        if (!maDeTai.equals(dk.getMaDeTai())) {
            throw new IllegalArgumentException("Thành viên không thuộc đề tài " + maDeTai);
        }
        if ("CHU_NHIEM".equals(dk.getVaiTroThanhVien()) || "DAI_DIEN".equals(dk.getVaiTroThanhVien())) {
            throw new IllegalStateException("Không thể kick người đại diện / chủ nhiệm nhóm; GVHD hãy chuyển quyền đại diện trước");
        }
        if ("XAC_NHAN".equals(dk.getTrangThai()) && dt.getSoLuongHienTai() > 1) {
            dt.setSoLuongHienTai(dt.getSoLuongHienTai() - 1);
            deTaiRepository.save(dt);
        }
        dangKyRepository.delete(dk);
        return toDto(dt);
    }

    private void verifyWithdrawOwnerOrManager(DangKy dk, String authRole, String authMaSv) {
        if (MANAGER_ROLES.contains(authRole)) {
            return;
        }
        if (authMaSv == null || authMaSv.isBlank() || !authMaSv.equals(dk.getMaSv())) {
            throw new SecurityException("Không được phép thao tác trên lượt đăng ký của sinh viên khác");
        }
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DangKyDTO yeuCauRutDangKy(Long id, String authRole, String authMaSv) {
        DangKy dk = dangKyRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy lượt đăng ký: " + id));
        verifyWithdrawOwnerOrManager(dk, authRole, authMaSv);
        if ("CHU_NHIEM".equals(dk.getVaiTroThanhVien()) || "DAI_DIEN".equals(dk.getVaiTroThanhVien())) {
            throw new IllegalStateException("Người đại diện / chủ nhiệm đề tài không thể tự rời nhóm; hãy chuyển quyền đại diện hoặc hủy đề tài");
        }
        DeTai dt = findDeTaiOrThrow(dk.getMaDeTai());
        if (!"CHO_DUYET".equals(dt.getTrangThai())) {
            throw new IllegalStateException("Đề tài " + dt.getMaDeTai() + " đã qua bước duyệt ("
                    + dt.getTrangThai() + "), thành viên không thể tự ý rời nhóm. Hãy liên hệ GVHD hoặc Quản lý.");
        }
        verifyCycleWindow(resolveCycleForTopic(dt), "DANG_KY");
        if (!"XAC_NHAN".equals(dk.getTrangThai())) {
            throw new IllegalStateException("Yêu cầu xin tham gia của bạn chưa được duyệt vào nhóm; hãy chọn Hủy xin tham gia.");
        }
        if (dk.getRutHenLuc() != null) {
            throw new IllegalStateException("Bạn đã gửi yêu cầu rời khỏi nhóm và đang chờ xử lý sau 3 giờ");
        }
        dk.setRutHenLuc(LocalDateTime.now().plusHours(3));
        DangKy saved = dangKyRepository.save(dk);
        return new DangKyDTO(saved.getId(), saved.getMaDeTai(), saved.getMaSv(),
                saved.getVaiTroThanhVien(), saved.getTrangThai(), saved.getNgayDangKy(), saved.getRutHenLuc());
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DangKyDTO boRutDangKy(Long id, String authRole, String authMaSv) {
        DangKy dk = dangKyRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy lượt đăng ký: " + id));
        verifyWithdrawOwnerOrManager(dk, authRole, authMaSv);
        if (dk.getRutHenLuc() == null) {
            throw new IllegalStateException("Lượt đăng ký này chưa có yêu cầu rút nào");
        }
        dk.setRutHenLuc(null);
        DangKy saved = dangKyRepository.save(dk);
        return new DangKyDTO(saved.getId(), saved.getMaDeTai(), saved.getMaSv(),
                saved.getVaiTroThanhVien(), saved.getTrangThai(), saved.getNgayDangKy(), saved.getRutHenLuc());
    }

    @Scheduled(fixedDelay = 60000)
    @Transactional
    public void xuLyHuyVaRutTheoLich() {
        LocalDateTime now = LocalDateTime.now();
        boolean changed = chotHuyDeTaiQuaHan(now) | chotRutThanhVienQuaHan(now);
        if (changed && cacheManager != null) {
            Cache cache = cacheManager.getCache("danhSachDeTai");
            if (cache != null) {
                cache.clear();
            }
        }
    }

    private boolean chotHuyDeTaiQuaHan(LocalDateTime now) {
        List<DeTai> dueTopics = deTaiRepository.findByTrangThaiAndHuyHenLucLessThanEqual("CHO_HUY", now);
        for (DeTai dt : dueTopics) {
            dt.setTrangThai("DA_HUY");
            dt.setHuyHenLuc(null);
            deTaiRepository.save(dt);
            log.info("Đã tự động hoàn tất hủy đề tài {} sau 24h", dt.getMaDeTai());
        }
        return !dueTopics.isEmpty();
    }

    private boolean chotRutThanhVienQuaHan(LocalDateTime now) {
        List<DangKy> dueWithdraws = dangKyRepository.findByRutHenLucIsNotNullAndRutHenLucLessThanEqual(now);
        for (DangKy dk : dueWithdraws) {
            Optional<DeTai> dtOpt = deTaiRepository.findByMaDeTai(dk.getMaDeTai());
            if ("CHU_NHIEM".equals(dk.getVaiTroThanhVien()) || "DAI_DIEN".equals(dk.getVaiTroThanhVien())
                    || (dtOpt.isPresent() && !"CHO_DUYET".equals(dtOpt.get().getTrangThai()))) {
                dk.setRutHenLuc(null);
                dangKyRepository.save(dk);
                continue;
            }
            if ("XAC_NHAN".equals(dk.getTrangThai()) && dtOpt.isPresent()) {
                DeTai dt = dtOpt.get();
                if (dt.getSoLuongHienTai() != null && dt.getSoLuongHienTai() > 1) {
                    dt.setSoLuongHienTai(dt.getSoLuongHienTai() - 1);
                    deTaiRepository.save(dt);
                }
            }
            dangKyRepository.delete(dk);
            log.info("Đã tự động hoàn tất rút SV {} khỏi đề tài {} sau 3h", dk.getMaSv(), dk.getMaDeTai());
        }
        return !dueWithdraws.isEmpty();
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public void huyDangKy(Long id, String authRole, String authMaSv) {
        DangKy dk = dangKyRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy lượt đăng ký: " + id));

        DeTai dt = deTaiRepository.findByMaDeTai(dk.getMaDeTai()).orElse(null);
        boolean isManager = MANAGER_ROLES.contains(authRole);
        boolean isTopicAdvisor = "GIANG_VIEN".equals(authRole) && dt != null
                && authMaSv != null && authMaSv.equals(dt.getMaGvhd());
        boolean isOwnerStudent = "SINH_VIEN".equals(authRole)
                && authMaSv != null && authMaSv.equals(dk.getMaSv());
        if (!isManager && !isTopicAdvisor && !isOwnerStudent) {
            throw new SecurityException("Bạn không có quyền hủy lượt đăng ký này");
        }
        if ("CHU_NHIEM".equals(dk.getVaiTroThanhVien()) || "DAI_DIEN".equals(dk.getVaiTroThanhVien())) {
            throw new IllegalStateException("Người đại diện / chủ nhiệm đề tài không thể tự rút đăng ký; hãy liên hệ GVHD để chuyển quyền đại diện trước");
        }
        if ("SINH_VIEN".equals(authRole) && "XAC_NHAN".equals(dk.getTrangThai())) {
            throw new IllegalStateException("Thành viên chính thức vui lòng dùng thao tác Rời nhóm (3 giờ) khi đề tài còn ở trạng thái CHO_DUYET");
        }

        if ("XAC_NHAN".equals(dk.getTrangThai()) && dt != null && dt.getSoLuongHienTai() > 1) {
            dt.setSoLuongHienTai(dt.getSoLuongHienTai() - 1);
            deTaiRepository.save(dt);
        }

        dangKyRepository.delete(dk);
    }
}
