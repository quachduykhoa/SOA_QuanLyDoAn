package com.soa.detai.service;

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
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class DeTaiService implements IDeTaiService {

    private static final Logger log = LoggerFactory.getLogger(DeTaiService.class);
    private static final Set<String> OPEN_FOR_REGISTRATION = Set.of("CHO_DUYET", "DA_DUYET", "DANG_THUC_HIEN");
    private static final Set<String> FINISHED_STATUSES = Set.of("DA_NGHIEM_THU", "DA_HUY", "TU_CHOI");
    private static final Set<String> ADMIN_ROLES = Set.of("ADMIN", "QUAN_LY");

    private final DeTaiRepository deTaiRepository;
    private final DangKyRepository dangKyRepository;
    private final UserClient userClient;
    private final GradingClient gradingClient;
    private final StorageClient storageClient;
    private final CouncilClient councilClient;
    private final DotNghienCuuRepository dotNghienCuuRepository;

    public DeTaiService(DeTaiRepository deTaiRepository,
                        DangKyRepository dangKyRepository,
                        UserClient userClient,
                        GradingClient gradingClient,
                        StorageClient storageClient,
                        CouncilClient councilClient) {
        this(deTaiRepository, dangKyRepository, userClient, gradingClient, storageClient, councilClient, null);
    }

    @Autowired
    public DeTaiService(DeTaiRepository deTaiRepository,
                        DangKyRepository dangKyRepository,
                        UserClient userClient,
                        GradingClient gradingClient,
                        StorageClient storageClient,
                        CouncilClient councilClient,
                        DotNghienCuuRepository dotNghienCuuRepository) {
        this.deTaiRepository = deTaiRepository;
        this.dangKyRepository = dangKyRepository;
        this.userClient = userClient;
        this.gradingClient = gradingClient;
        this.storageClient = storageClient;
        this.councilClient = councilClient;
        this.dotNghienCuuRepository = dotNghienCuuRepository;
    }

    private String resolveStudentName(String maSv) {
        if (maSv == null || maSv.isBlank()) {
            return "";
        }
        try {
            ApiResponse<SinhVienClientDTO> res = userClient.getSinhVienByMa(maSv);
            if (res != null && res.getData() != null && res.getData().getHoTen() != null) {
                return res.getData().getHoTen();
            }
        } catch (Exception e) {
            log.debug("Fallback student name for {}: {}", maSv, e.getMessage());
        }
        return maSv;
    }

    private List<ThanhVienDeTaiDTO> buildMemberListByStatus(String maDeTai, String expectedStatus) {
        List<DangKy> registrations = dangKyRepository.findByMaDeTai(maDeTai);
        if (registrations == null || registrations.isEmpty()) {
            return List.of();
        }
        return registrations.stream()
                .filter(dk -> expectedStatus.equals(dk.getTrangThai()))
                .map(dk -> new ThanhVienDeTaiDTO(
                        dk.getId(),
                        dk.getMaSv(),
                        resolveStudentName(dk.getMaSv()),
                        dk.getVaiTroThanhVien(),
                        dk.getTrangThai(),
                        dk.getNgayDangKy(),
                        dk.getRutHenLuc()
                ))
                .collect(Collectors.toList());
    }

    private List<ThanhVienDeTaiDTO> buildMemberList(String maDeTai) {
        return buildMemberListByStatus(maDeTai, "XAC_NHAN");
    }

    private List<ThanhVienDeTaiDTO> buildPendingList(String maDeTai) {
        return buildMemberListByStatus(maDeTai, "CHO_DUYET");
    }

    private DeTaiDTO toDto(DeTai dt) {
        DeTaiDTO dto = new DeTaiDTO(
                dt.getMaDeTai(), dt.getTenDeTai(), dt.getMoTa(), dt.getLinhVuc(), dt.getKinhPhiDuKien(),
                dt.getMaSvChuNhiem(), dt.getMaGvhd(), dt.getTenGvhd(), dt.getSoLuongHienTai(), dt.getSoLuongToiDa(),
                dt.getTrangThai(), dt.getNgayTao()
        );
        dto.setMaDot(dt.getMaDot());
        if (dt.getMaDot() != null && dotNghienCuuRepository != null) {
            dotNghienCuuRepository.findByMaDot(dt.getMaDot())
                    .ifPresent(dot -> dto.setTenDot(dot.getTenDot()));
        }
        dto.setLyDoTuChoi(dt.getLyDoTuChoi());
        dto.setTrangThaiTruocHuy(dt.getTrangThaiTruocHuy());
        dto.setHuyHenLuc(dt.getHuyHenLuc());
        dto.setThanhVienList(buildMemberList(dt.getMaDeTai()));
        dto.setDangKyChoDuyetList(buildPendingList(dt.getMaDeTai()));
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
            case "CHAM_DE_CUONG" -> {
                if (today.isBefore(dot.getTuNgayChamDeCuong()) || today.isAfter(dot.getHanChamDeCuong())) {
                    throw new IllegalStateException("Ngoài thời gian chấm & xét duyệt Đề cương của Đợt " + dot.getMaDot()
                            + " (quy định: " + dot.getTuNgayChamDeCuong() + " → " + dot.getHanChamDeCuong() + ").");
                }
            }
            case "NOP_BAO_CAO" -> {
                if (today.isAfter(dot.getHanNopBaoCao())) {
                    throw new IllegalStateException("Đã quá hạn nộp Báo cáo hoàn thành của Đợt " + dot.getMaDot()
                            + " (hạn chót: " + dot.getHanNopBaoCao() + ").");
                }
            }
            case "CHAM_NGHIEM_THU" -> {
                if (today.isBefore(dot.getTuNgayChamNghiemThu()) || today.isAfter(dot.getHanChamNghiemThu())) {
                    throw new IllegalStateException("Ngoài thời gian chấm Bảo vệ & Nghiệm thu của Đợt " + dot.getMaDot()
                            + " (quy định: " + dot.getTuNgayChamNghiemThu() + " → " + dot.getHanChamNghiemThu() + ").");
                }
            }
            default -> {}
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

    private String normalizeVietnamese(String input) {
        if (input == null) return "";
        String decomposed = Normalizer.normalize(input, Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}", "")
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    @Override
    @Cacheable(value = "danhSachDeTai", key = "#trangThai != null ? #trangThai : 'ALL'")
    public List<DeTaiDTO> getAllDeTai(String trangThai) {
        log.info("Querying Database for DeTai with trangThai: {}", trangThai);
        List<DeTai> list = (trangThai != null && !trangThai.trim().isEmpty())
                ? deTaiRepository.findByTrangThai(trangThai)
                : deTaiRepository.findAll();
        return list.stream().map(this::toDto).collect(Collectors.toList());
    }

    @Override
    public PageResult<DeTaiDTO> timKiemDeTai(String q, String trangThai, String linhVuc, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));

        Specification<DeTai> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (trangThai != null && !trangThai.isBlank()) {
                predicates.add(cb.equal(root.get("trangThai"), trangThai.trim()));
            }
            if (linhVuc != null && !linhVuc.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("linhVuc")), "%" + linhVuc.trim().toLowerCase(Locale.ROOT) + "%"));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        List<DeTai> candidates = deTaiRepository.findAll(spec, Sort.by(Sort.Direction.DESC, "ngayTao"));
        List<DeTaiDTO> mapped = candidates.stream().map(this::toDto).collect(Collectors.toList());

        if (q != null && !q.isBlank()) {
            String[] tokens = normalizeVietnamese(q).split("\\s+");
            mapped = mapped.stream().filter(dt -> matchesAllTokens(dt, tokens)).collect(Collectors.toList());
        }

        long totalElements = mapped.size();
        int totalPages = (int) Math.ceil((double) totalElements / safeSize);
        int fromIndex = Math.min(safePage * safeSize, mapped.size());
        int toIndex = Math.min(fromIndex + safeSize, mapped.size());
        List<DeTaiDTO> pageContent = mapped.subList(fromIndex, toIndex);

        return new PageResult<>(pageContent, safePage, safeSize, totalElements, totalPages);
    }

    private boolean matchesAllTokens(DeTaiDTO dt, String[] tokens) {
        StringBuilder sb = new StringBuilder();
        sb.append(normalizeVietnamese(dt.getMaDeTai())).append(' ')
          .append(normalizeVietnamese(dt.getTenDeTai())).append(' ')
          .append(normalizeVietnamese(dt.getMoTa())).append(' ')
          .append(normalizeVietnamese(dt.getLinhVuc())).append(' ')
          .append(normalizeVietnamese(dt.getTenGvhd())).append(' ')
          .append(normalizeVietnamese(dt.getMaGvhd())).append(' ')
          .append(normalizeVietnamese(dt.getMaSvChuNhiem())).append(' ');
        if (dt.getThanhVienList() != null) {
            for (ThanhVienDeTaiDTO tv : dt.getThanhVienList()) {
                sb.append(normalizeVietnamese(tv.getMaSv())).append(' ')
                  .append(normalizeVietnamese(tv.getHoTen())).append(' ');
            }
        }
        String searchable = sb.toString();
        for (String token : tokens) {
            if (!token.isEmpty() && !searchable.contains(token)) {
                return false;
            }
        }
        return true;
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
        if (ADMIN_ROLES.contains(role)) {
            return deTaiRepository.findAll().stream().map(this::toDto).collect(Collectors.toList());
        }
        if (maDinhDanh == null || maDinhDanh.isBlank()) {
            return List.of();
        }
        if ("GIANG_VIEN".equals(role)) {
            return deTaiRepository.findByMaGvhd(maDinhDanh).stream().map(this::toDto).collect(Collectors.toList());
        }
        Set<String> myCodes = dangKyRepository.findByMaSv(maDinhDanh).stream()
                .filter(dk -> "XAC_NHAN".equals(dk.getTrangThai()))
                .map(DangKy::getMaDeTai)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        return deTaiRepository.findAll().stream()
                .filter(dt -> myCodes.contains(dt.getMaDeTai()) || maDinhDanh.equals(dt.getMaSvChuNhiem()))
                .map(this::toDto)
                .collect(Collectors.toList());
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
        if (maxMembers < 1) {
            throw new IllegalArgumentException("Số lượng thành viên tối đa phải lớn hơn 0");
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
    public DeTaiDTO createDeTai(TaoDeTaiRequest req) {
        if (req == null || req.getTenDeTai() == null || req.getTenDeTai().isBlank()) {
            throw new IllegalArgumentException("Tên đề tài không được để trống");
        }
        int maxMembers = req.getSoLuongToiDa() != null ? req.getSoLuongToiDa() : 3;
        double budget = req.getKinhPhiDuKien() != null ? req.getKinhPhiDuKien() : 15000000.0;
        validateCompleteTopicRequest(req, maxMembers, budget);

        String maDeTai = (req.getMaDeTai() != null && !req.getMaDeTai().isBlank())
                ? req.getMaDeTai().trim().toUpperCase(Locale.ROOT)
                : generateNextMaDeTai();
        if (deTaiRepository.existsByMaDeTai(maDeTai)) {
            throw new IllegalArgumentException("Mã đề tài đã tồn tại: " + maDeTai);
        }

        String resolvedMaDot = null;
        if (dotNghienCuuRepository != null) {
            DotNghienCuu cycle;
            if (req.getMaDot() != null && !req.getMaDot().isBlank()) {
                cycle = dotNghienCuuRepository.findByMaDot(req.getMaDot().trim())
                        .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy Đợt NCKH: " + req.getMaDot()));
            } else {
                cycle = dotNghienCuuRepository.findFirstByTrangThaiOrderByNgayTaoDesc("DANG_MO")
                        .orElseThrow(() -> new IllegalStateException(
                                "Hiện chưa có Đợt NCKH nào đang mở. Quản lý vui lòng tạo hoặc kích hoạt Đợt NCKH trước khi mở đăng ký đề tài."));
            }
            verifyCycleWindow(cycle, "DANG_KY");
            resolvedMaDot = cycle.getMaDot();
        }

        if (req.getMaSvChuNhiem() != null && !req.getMaSvChuNhiem().isBlank()) {
            String maSv = req.getMaSvChuNhiem().trim();
            verifyActiveStudent(maSv);
            DeTai activeTopic = findUnfinishedTopicForStudent(maSv, null);
            if (activeTopic != null) {
                throw new IllegalStateException("Sinh viên " + maSv + " đang tham gia đề tài " + activeTopic.getMaDeTai()
                        + " (" + activeTopic.getTrangThai() + "), chỉ được tạo hoặc đăng ký đề tài mới sau khi hoàn thành bảo vệ và nghiệm thu đề tài cũ");
            }
        }

        DeTai dt = new DeTai();
        dt.setMaDeTai(maDeTai);
        dt.setTenDeTai(req.getTenDeTai().trim());
        dt.setMoTa(req.getMoTa());
        dt.setLinhVuc(req.getLinhVuc());
        dt.setKinhPhiDuKien(budget);
        dt.setMaSvChuNhiem(req.getMaSvChuNhiem());
        dt.setMaGvhd(req.getMaGvhd());
        dt.setTenGvhd(req.getTenGvhd());
        dt.setMaDot(resolvedMaDot);
        dt.setSoLuongHienTai(1);
        dt.setSoLuongToiDa(maxMembers);
        dt.setTrangThai("CHO_DUYET");

        DeTai saved = deTaiRepository.save(dt);

        if (req.getMaSvChuNhiem() != null && !req.getMaSvChuNhiem().isBlank()) {
            DangKy dk = new DangKy();
            dk.setMaDeTai(saved.getMaDeTai());
            dk.setMaSv(req.getMaSvChuNhiem().trim());
            dk.setVaiTroThanhVien("CHU_NHIEM");
            dk.setTrangThai("XAC_NHAN");
            dangKyRepository.save(dk);
        }

        return toDto(saved);
    }

    private void verifyAdvisorOrAdmin(DeTai dt, String authRole, String authMaDinhDanh, String errorMessage) {
        boolean isAdminOrManager = ADMIN_ROLES.contains(authRole);
        boolean isAssignedAdvisor = "GIANG_VIEN".equals(authRole)
                && authMaDinhDanh != null
                && authMaDinhDanh.equals(dt.getMaGvhd());
        if (!isAdminOrManager && !isAssignedAdvisor) {
            throw new SecurityException(errorMessage);
        }
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO updateDeTai(String maDeTai, TaoDeTaiRequest req) {
        return updateDeTai(maDeTai, req, "ADMIN", null);
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO updateDeTai(String maDeTai, TaoDeTaiRequest req, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        if (!isTopicRepresentativeOrAdvisorOrAdmin(dt, authRole, authMaDinhDanh)) {
            throw new SecurityException("Chỉ chủ nhiệm/đại diện đề tài, GVHD của đề tài hoặc quản lý mới được sửa thông tin đề tài");
        }
        if (FINISHED_STATUSES.contains(dt.getTrangThai())) {
            throw new IllegalStateException("Không thể sửa đề tài đã nghiệm thu hoặc đã hủy");
        }

        if (req.getTenDeTai() != null && !req.getTenDeTai().isBlank()) dt.setTenDeTai(req.getTenDeTai().trim());
        if (req.getMoTa() != null) dt.setMoTa(req.getMoTa().trim());
        if (req.getLinhVuc() != null && !req.getLinhVuc().isBlank()) dt.setLinhVuc(req.getLinhVuc().trim());
        if (req.getKinhPhiDuKien() != null && req.getKinhPhiDuKien() > 0) dt.setKinhPhiDuKien(req.getKinhPhiDuKien());
        if (req.getSoLuongToiDa() != null) {
            int currentCount = dt.getSoLuongHienTai() != null ? dt.getSoLuongHienTai() : 1;
            if (req.getSoLuongToiDa() < 1 || req.getSoLuongToiDa() < currentCount) {
                throw new IllegalArgumentException("Số lượng thành viên tối đa phải lớn hơn 0 và không nhỏ hơn số thành viên hiện tại (" + currentCount + ")");
            }
            dt.setSoLuongToiDa(req.getSoLuongToiDa());
        }
        if ("CHO_DUYET".equals(dt.getTrangThai()) && req.getMaGvhd() != null && !req.getMaGvhd().isBlank()) {
            dt.setMaGvhd(req.getMaGvhd().trim());
            if (req.getTenGvhd() != null && !req.getTenGvhd().isBlank()) {
                dt.setTenGvhd(req.getTenGvhd().trim());
            }
        }

        return toDto(deTaiRepository.save(dt));
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public void deleteDeTai(String maDeTai) {
        deleteDeTai(maDeTai, "ADMIN", null);
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public void deleteDeTai(String maDeTai, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        if (!isTopicRepresentativeOrAdvisorOrAdmin(dt, authRole, authMaDinhDanh)) {
            throw new SecurityException("Chỉ giảng viên hướng dẫn, quản lý hoặc SV chủ nhiệm/đại diện mới có quyền xóa đề tài này");
        }
        if (!ADMIN_ROLES.contains(authRole)
                && !"DA_HUY".equals(dt.getTrangThai())
                && !"TU_CHOI".equals(dt.getTrangThai())) {
            throw new IllegalStateException("Chỉ có thể xóa vĩnh viễn đề tài sau khi đã hủy (DA_HUY) hoặc không được chấp nhận (TU_CHOI)");
        }
        dangKyRepository.deleteByMaDeTai(maDeTai);
        deTaiRepository.delete(dt);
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

    private void verifyCouncilReviewerOrAdvisorOrAdmin(DeTai dt, String councilType, String authRole,
                                                       String authMaDinhDanh, String errorMessage) {
        if (ADMIN_ROLES.contains(authRole)) {
            return;
        }
        if ("GIANG_VIEN".equals(authRole) && authMaDinhDanh != null && !authMaDinhDanh.isBlank()) {
            if (authMaDinhDanh.equals(dt.getMaGvhd())) {
                return;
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
    public DeTaiDTO duyetDeTai(String maDeTai) {
        return duyetDeTai(maDeTai, "ADMIN", null);
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO duyetDeTai(String maDeTai, String authRole, String authMaDinhDanh) {
        return xetDuyetThuyetMinh(maDeTai, true, null, authRole, authMaDinhDanh);
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO xetDuyetThuyetMinh(String maDeTai, boolean chapNhan, String lyDo, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        verifyCycleWindow(resolveCycleForTopic(dt), "CHAM_DE_CUONG");
        verifyCouncilReviewerOrAdvisorOrAdmin(dt, "DE_CUONG", authRole, authMaDinhDanh,
                "Chỉ thành viên Hội đồng thẩm định thuyết minh, GVHD của đề tài hoặc quản lý mới có quyền xét duyệt đề tài này");
        if (!"CHO_DUYET".equals(dt.getTrangThai())) {
            throw new IllegalStateException("Chỉ có thể xét duyệt thuyết minh cho đề tài đang ở trạng thái CHO_DUYET");
        }

        HoSoStatusClientDTO hoSo = fetchHoSoStatus(maDeTai);
        if (!hoSo.isHasThuyetMinh()) {
            throw new IllegalStateException("Đề tài " + maDeTai + " chưa nộp bản thuyết minh (THUYET_MINH). Vui lòng upload bản thuyết minh trước khi hội đồng xét duyệt.");
        }
        List<HoiDongClientDTO> proposalCouncils = getTopicCouncilsByType(maDeTai, "DE_CUONG");
        if (proposalCouncils.isEmpty()) {
            throw new IllegalStateException("Đề tài " + maDeTai + " chưa được gán vào Hội đồng Thu bản thuyết minh (DE_CUONG). Vui lòng lập hội đồng xét duyệt trước.");
        }

        double outlineAvg;
        try {
            ApiResponse<List<DiemClientDTO>> diemRes = gradingClient.getDiemByDeTai(maDeTai);
            List<DiemClientDTO> scores = diemRes != null && diemRes.getData() != null ? diemRes.getData() : List.of();
            List<DiemClientDTO> outlineScores = scores.stream()
                    .filter(s -> "DE_CUONG".equalsIgnoreCase(s.getLoaiDiem()) && s.getDiemSo() != null)
                    .collect(Collectors.toList());
            if (outlineScores.isEmpty()) {
                throw new IllegalStateException("Đề tài " + maDeTai
                        + " chưa được Hội đồng thuyết minh chấm điểm Đề cương (DE_CUONG). Quy tắc duyệt: ĐTB >= 5.0 được duyệt, < 5.0 không duyệt.");
            }
            double rawAvg = outlineScores.stream().mapToDouble(DiemClientDTO::getDiemSo).average().orElse(0.0);
            outlineAvg = Math.round(rawAvg * 100.0) / 100.0;
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Không thể kiểm tra điểm đề cương từ grading-service: " + e.getMessage());
        }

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
        return toDto(deTaiRepository.save(dt));
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO nopBaoCaoNghiemThu(String maDeTai, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        verifyCycleWindow(resolveCycleForTopic(dt), "NOP_BAO_CAO");
        if (!isTopicRepresentativeOrAdvisorOrAdmin(dt, authRole, authMaDinhDanh)) {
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
    public DeTaiDTO huyDeTai(String maDeTai) {
        return huyDeTai(maDeTai, "ADMIN", null);
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO huyDeTai(String maDeTai, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        boolean isPendingStudentLeader = "CHO_DUYET".equals(dt.getTrangThai())
                && isTopicRepresentativeOrAdvisorOrAdmin(dt, authRole, authMaDinhDanh);
        if (!isPendingStudentLeader) {
            verifyAdvisorOrAdmin(dt, authRole, authMaDinhDanh,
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
            return toDto(deTaiRepository.save(dt));
        }
        dt.setTrangThaiTruocHuy(dt.getTrangThai());
        dt.setTrangThai("CHO_HUY");
        dt.setHuyHenLuc(LocalDateTime.now().plusHours(24));
        return toDto(deTaiRepository.save(dt));
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO boHuyDeTai(String maDeTai, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        if (!isTopicRepresentativeOrAdvisorOrAdmin(dt, authRole, authMaDinhDanh)) {
            throw new SecurityException("Bạn không có quyền bỏ thao tác hủy đề tài này");
        }
        if (!"CHO_HUY".equals(dt.getTrangThai())) {
            throw new IllegalStateException("Đề tài hiện không nằm trong trạng thái chờ hủy 24 giờ");
        }
        String restoredStatus = dt.getTrangThaiTruocHuy() != null && !dt.getTrangThaiTruocHuy().isBlank()
                ? dt.getTrangThaiTruocHuy()
                : "CHO_DUYET";
        dt.setTrangThai(restoredStatus);
        dt.setTrangThaiTruocHuy(null);
        dt.setHuyHenLuc(null);
        return toDto(deTaiRepository.save(dt));
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO giaHanDeTai(String maDeTai) {
        return giaHanDeTai(maDeTai, "ADMIN", null);
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO giaHanDeTai(String maDeTai, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        verifyAdvisorOrAdmin(dt, authRole, authMaDinhDanh,
                "Chỉ giảng viên hướng dẫn của đề tài hoặc quản lý mới có quyền gia hạn đề tài này");
        if (!"DA_DUYET".equals(dt.getTrangThai()) && !"DANG_THUC_HIEN".equals(dt.getTrangThai())) {
            throw new IllegalStateException("Chỉ có thể gia hạn đề tài đang triển khai hoặc đã duyệt");
        }
        dt.setTrangThai("DANG_THUC_HIEN");
        return toDto(deTaiRepository.save(dt));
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

    private boolean isTopicRepresentativeOrAdvisorOrAdmin(DeTai dt, String authRole, String authMaDinhDanh) {
        if (ADMIN_ROLES.contains(authRole)) {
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
        verifyCouncilReviewerOrAdvisorOrAdmin(dt, "BAO_VE_CHINH_THUC", authRole, authMaDinhDanh,
                "Chỉ thành viên Hội đồng nghiệm thu, GVHD của đề tài hoặc quản lý mới có quyền xác nhận nghiệm thu đề tài");
        if (FINISHED_STATUSES.contains(dt.getTrangThai())) {
            throw new IllegalStateException("Đề tài đã kết thúc với trạng thái: " + dt.getTrangThai());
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
        try {
            ApiResponse<List<DiemClientDTO>> diemRes = gradingClient.getDiemByDeTai(maDeTai);
            List<DiemClientDTO> scores = diemRes != null && diemRes.getData() != null ? diemRes.getData() : List.of();
            List<DiemClientDTO> defenseScores = scores.stream()
                    .filter(s -> "BAO_VE".equalsIgnoreCase(s.getLoaiDiem()) && s.getDiemSo() != null)
                    .collect(Collectors.toList());
            if (defenseScores.isEmpty()) {
                throw new IllegalStateException("Đề tài chưa được hội đồng chấm điểm bảo vệ (BAO_VE) nên chưa thể hoàn thành nghiệm thu");
            }
            double avg = Math.round(defenseScores.stream().mapToDouble(DiemClientDTO::getDiemSo).average().orElse(0.0) * 100.0) / 100.0;
            if (avg < 5.0) {
                throw new IllegalStateException("Điểm trung bình Bảo vệ đạt " + avg
                        + " (< 5.0 — KHÔNG ĐẠT) nên không thể xác nhận nghiệm thu hoàn thành đề tài.");
            }
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Không thể kiểm tra điểm bảo vệ từ grading-service: " + e.getMessage());
        }
        dt.setTrangThai("DA_NGHIEM_THU");
        return toDto(deTaiRepository.save(dt));
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO phanCongDaiDien(String maDeTai, String maSv, String authRole, String authMaDinhDanh) {
        if (maSv == null || maSv.isBlank()) {
            throw new IllegalArgumentException("Vui lòng chọn mã sinh viên làm đại diện nhóm");
        }
        DeTai dt = findDeTaiOrThrow(maDeTai);

        verifyAdvisorOrAdmin(dt, authRole, authMaDinhDanh,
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
        verifyCycleWindow(resolveCycleForTopic(dt), "DANG_KY");

        if (!OPEN_FOR_REGISTRATION.contains(dt.getTrangThai())) {
            throw new IllegalStateException("Đề tài hiện không mở đăng ký (trạng thái: " + dt.getTrangThai() + ")");
        }
        verifyTopicCompleteForRegistration(dt);
        if (dt.getSoLuongHienTai() >= dt.getSoLuongToiDa()) {
            throw new IllegalStateException("Đề tài đã đủ số lượng thành viên tối đa");
        }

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

        DangKy dk = existingOpt.orElseGet(DangKy::new);
        dk.setMaDeTai(maDeTai);
        dk.setMaSv(maSv);
        dk.setVaiTroThanhVien("THANH_VIEN");
        dk.setTrangThai("CHO_DUYET");
        dk.setNgayDangKy(LocalDateTime.now());

        DangKy saved = dangKyRepository.save(dk);
        return new DangKyDTO(saved.getId(), saved.getMaDeTai(), saved.getMaSv(), saved.getVaiTroThanhVien(), saved.getTrangThai(), saved.getNgayDangKy());
    }

    @Override
    public List<ThanhVienDeTaiDTO> getDanhSachChoDuyet(String maDeTai, String q, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        if (!isTopicRepresentativeOrAdvisorOrAdmin(dt, authRole, authMaDinhDanh)) {
            throw new SecurityException("Chỉ giảng viên hướng dẫn hoặc người đại diện nhóm mới có quyền xem danh sách chờ duyệt");
        }
        List<ThanhVienDeTaiDTO> pending = buildPendingList(maDeTai);
        if (q == null || q.isBlank()) {
            return pending;
        }
        String keyword = normalizeVietnamese(q);
        return pending.stream()
                .filter(tv -> normalizeVietnamese(tv.getMaSv()).contains(keyword)
                        || normalizeVietnamese(tv.getHoTen()).contains(keyword))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO duyetThanhVien(String maDeTai, Long dangKyId, boolean chapNhan, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        verifyCycleWindow(resolveCycleForTopic(dt), "DANG_KY");
        if (!isTopicRepresentativeOrAdvisorOrAdmin(dt, authRole, authMaDinhDanh)) {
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
            if (dt.getSoLuongHienTai() >= dt.getSoLuongToiDa()) {
                throw new IllegalStateException("Đề tài đã đủ số lượng thành viên tối đa, không thể duyệt thêm");
            }
            DeTai activeOther = findUnfinishedTopicForStudent(dk.getMaSv(), maDeTai);
            if (activeOther != null) {
                throw new IllegalStateException("Sinh viên " + dk.getMaSv() + " đã tham gia đề tài khác (" + activeOther.getMaDeTai() + ")");
            }
            dk.setTrangThai("XAC_NHAN");
            dt.setSoLuongHienTai(dt.getSoLuongHienTai() + 1);
            deTaiRepository.save(dt);
        } else {
            dk.setTrangThai("TU_CHOI");
        }
        dangKyRepository.save(dk);
        return toDto(dt);
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO kickThanhVien(String maDeTai, Long dangKyId, String authRole, String authMaDinhDanh) {
        DeTai dt = findDeTaiOrThrow(maDeTai);
        if (!isTopicRepresentativeOrAdvisorOrAdmin(dt, authRole, authMaDinhDanh)) {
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

    private void verifyWithdrawOwnerOrAdmin(DangKy dk, String authRole, String authMaSv) {
        if (ADMIN_ROLES.contains(authRole)) {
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
        verifyWithdrawOwnerOrAdmin(dk, authRole, authMaSv);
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
        verifyWithdrawOwnerOrAdmin(dk, authRole, authMaSv);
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
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public void xuLyHuyVaRutTheoLich() {
        LocalDateTime now = LocalDateTime.now();

        List<DeTai> dueTopics = deTaiRepository.findByTrangThaiAndHuyHenLucLessThanEqual("CHO_HUY", now);
        for (DeTai dt : dueTopics) {
            dt.setTrangThai("DA_HUY");
            dt.setHuyHenLuc(null);
            deTaiRepository.save(dt);
            log.info("Đã tự động hoàn tất hủy đề tài {} sau 24h", dt.getMaDeTai());
        }

        List<DangKy> dueWithdraws = dangKyRepository.findByRutHenLucIsNotNullAndRutHenLucLessThanEqual(now);
        for (DangKy dk : dueWithdraws) {
            if ("XAC_NHAN".equals(dk.getTrangThai())) {
                deTaiRepository.findByMaDeTai(dk.getMaDeTai()).ifPresent(dt -> {
                    if (dt.getSoLuongHienTai() > 1) {
                        dt.setSoLuongHienTai(dt.getSoLuongHienTai() - 1);
                        deTaiRepository.save(dt);
                    }
                });
            }
            dangKyRepository.delete(dk);
            log.info("Đã tự động hoàn tất rút SV {} khỏi đề tài {} sau 3h", dk.getMaSv(), dk.getMaDeTai());
        }
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public void huyDangKy(Long id) {
        huyDangKy(id, null, null);
    }

    @Override
    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public void huyDangKy(Long id, String authRole, String authMaSv) {
        DangKy dk = dangKyRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy lượt đăng ký: " + id));

        if ("SINH_VIEN".equals(authRole) && authMaSv != null && !authMaSv.isBlank() && !authMaSv.equals(dk.getMaSv())) {
            throw new SecurityException("Không được phép hủy đăng ký của sinh viên khác");
        }
        if ("CHU_NHIEM".equals(dk.getVaiTroThanhVien()) || "DAI_DIEN".equals(dk.getVaiTroThanhVien())) {
            throw new IllegalStateException("Người đại diện / chủ nhiệm đề tài không thể tự rút đăng ký; hãy liên hệ GVHD để chuyển quyền đại diện trước");
        }
        if ("SINH_VIEN".equals(authRole) && "XAC_NHAN".equals(dk.getTrangThai())) {
            throw new IllegalStateException("Thành viên chính thức vui lòng dùng thao tác Rời nhóm (3 giờ) khi đề tài còn ở trạng thái CHO_DUYET");
        }

        if ("XAC_NHAN".equals(dk.getTrangThai())) {
            deTaiRepository.findByMaDeTai(dk.getMaDeTai()).ifPresent(dt -> {
                if (dt.getSoLuongHienTai() > 1) {
                    dt.setSoLuongHienTai(dt.getSoLuongHienTai() - 1);
                    deTaiRepository.save(dt);
                }
            });
        }

        dangKyRepository.delete(dk);
    }
}
