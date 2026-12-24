package com.soa.storage.service;

import com.soa.common.util.TextNormalizer;
import com.soa.storage.client.CouncilClient;
import com.soa.storage.client.DeTaiClient;
import com.soa.storage.dto.ApiResponse;
import com.soa.storage.dto.StorageDTOs.*;
import com.soa.storage.entity.TaiLieu;
import com.soa.storage.entity.TaiLieuQuyenXem;
import com.soa.storage.repository.TaiLieuQuyenXemRepository;
import com.soa.storage.repository.TaiLieuRepository;
import com.soa.storage.service.interfaces.IStorageService;
import feign.FeignException;
import jakarta.annotation.PostConstruct;
import org.apache.tika.Tika;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class StorageService implements IStorageService {

    private static final Logger log = LoggerFactory.getLogger(StorageService.class);
    private static final Tika TIKA = new Tika();
    private static final Map<String, Set<String>> ALLOWED_MIME_BY_EXT = Map.of(
            "pdf", Set.of("application/pdf"),
            "docx", Set.of("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "application/x-tika-ooxml", "application/zip"),
            "xlsx", Set.of("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "application/x-tika-ooxml", "application/zip"),
            "doc", Set.of("application/msword", "application/x-tika-msoffice"),
            "zip", Set.of("application/zip"),
            "rar", Set.of("application/x-rar-compressed", "application/vnd.rar"),
            "txt", Set.of("text/plain")
    );
    private static final Set<String> ALLOWED_EXTENSIONS = ALLOWED_MIME_BY_EXT.keySet();
    private static final Set<String> ALLOWED_VISIBILITY = Set.of("CHI_MINH_TOI", "CHI_DINH", "CONG_KHAI");
    private static final Set<String> ALLOWED_DOC_TYPES = Set.of("THUYET_MINH", "BAO_CAO_TIEN_DO", "BAO_CAO_NGHIEM_THU");
    private static final Set<String> CLOSED_TOPIC_STATUSES = Set.of("DA_HUY", "TU_CHOI", "DA_NGHIEM_THU", "CHO_HUY");
    private static final Set<String> LOCKED_DELETE_STATUSES = Set.of("DA_NGHIEM_THU", "CHO_HUY");
    private static final Set<String> CLEANABLE_TOPIC_STATUSES = Set.of("TU_CHOI", "DA_HUY");

    private final TaiLieuRepository taiLieuRepository;
    private final TaiLieuQuyenXemRepository quyenXemRepository;
    private final DeTaiClient deTaiClient;
    private final CouncilClient councilClient;

    @Value("${app.storage.upload-dir}")
    private String uploadDir;

    private Path rootPath;

    public StorageService(TaiLieuRepository taiLieuRepository,
                          TaiLieuQuyenXemRepository quyenXemRepository,
                          DeTaiClient deTaiClient,
                          CouncilClient councilClient) {
        this.taiLieuRepository = taiLieuRepository;
        this.quyenXemRepository = quyenXemRepository;
        this.deTaiClient = deTaiClient;
        this.councilClient = councilClient;
    }

    @PostConstruct
    public void init() {
        try {
            rootPath = Paths.get(uploadDir).toAbsolutePath().normalize();
            Files.createDirectories(rootPath);
            seedRealBinaryFilesIfMissing();
        } catch (IOException e) {
            log.error("Could not initialize storage directory", e);
        }
    }

    private void seedRealBinaryFilesIfMissing() {
        Map<String, String> seeds = Map.of(
                "DT01_Thuyet_Minh.docx", "templates/mau-01-thuyet-minh.docx",
                "DT02_Thuyet_Minh.docx", "templates/mau-01-thuyet-minh.docx",
                "DT03_Thuyet_Minh.docx", "templates/mau-01-thuyet-minh.docx",
                "DT03_Bao_Cao_Tien_Do.docx", "templates/mau-02-phieu-de-xuat.docx",
                "DT04_Thuyet_Minh.docx", "templates/mau-01-thuyet-minh.docx",
                "DT04_Bao_Cao_Nghiem_Thu.docx", "templates/mau-03-bao-cao-tong-ket.docx",
                "DT05_Thuyet_Minh.docx", "templates/mau-01-thuyet-minh.docx",
                "DT05_Bao_Cao_Nghiem_Thu.docx", "templates/mau-03-bao-cao-tong-ket.docx",
                "Quy_Che_NCKH_QNU_845.pdf", "templates/quy-che-nckh.pdf"
        );
        for (Map.Entry<String, String> e : seeds.entrySet()) {
            copySeedFile(e.getKey(), e.getValue());
        }
    }

    private void copySeedFile(String targetName, String templatePath) {
        try {
            Path target = resolveFilePath(targetName);
            if (Files.exists(target)) return;
            ClassPathResource src = new ClassPathResource(templatePath);
            if (!src.exists()) return;
            try (var in = src.getInputStream()) {
                Files.copy(in, target);
            }
        } catch (Exception ex) {
            log.debug("Skip seed file {}: {}", targetName, ex.getMessage());
        }
    }

    private DeTaiClientDTO fetchDeTaiInfo(String maDeTai, boolean throwIfNotFound) {
        if (maDeTai == null || maDeTai.isBlank()) {
            if (throwIfNotFound) throw new IllegalArgumentException("Mã đề tài không được để trống");
            return null;
        }
        try {
            ApiResponse<DeTaiClientDTO> res = deTaiClient.getDeTaiByMa(maDeTai);
            if (res != null && res.getData() != null) {
                return res.getData();
            }
        } catch (FeignException.NotFound e) {
            if (throwIfNotFound) {
                throw new IllegalArgumentException("Không tìm thấy đề tài: " + maDeTai);
            }
        } catch (Exception e) {
            log.warn("Không thể truy vấn detai-service cho đề tài {}: {}", maDeTai, e.getMessage());
            if (throwIfNotFound) {
                throw new IllegalStateException("Không thể kết nối đến detai-service để xác thực quyền đề tài");
            }
        }
        return null;
    }

    private boolean isAdminOrManager(String authRole) {
        return "ADMIN".equals(authRole) || "QUAN_LY".equals(authRole);
    }

    private boolean canManage(DeTaiClientDTO dt, String authRole, String authMaDinhDanh) {
        if (isAdminOrManager(authRole)) {
            return true;
        }
        if (dt == null || authMaDinhDanh == null || authMaDinhDanh.isBlank()) {
            return false;
        }
        if ("GIANG_VIEN".equals(authRole)) {
            return authMaDinhDanh.equals(dt.getMaGvhd());
        }
        if ("SINH_VIEN".equals(authRole)) {
            if (authMaDinhDanh.equals(dt.getMaSvChuNhiem())) {
                return true;
            }
            if (dt.getThanhVienList() != null) {
                return dt.getThanhVienList().stream().anyMatch(tv ->
                        authMaDinhDanh.equals(tv.getMaSv())
                                && ("DAI_DIEN".equals(tv.getVaiTroThanhVien())
                                || "CHU_NHIEM".equals(tv.getVaiTroThanhVien())));
            }
        }
        return false;
    }

    private boolean isGroupMemberOrAdvisor(DeTaiClientDTO dt, String authRole, String authMaDinhDanh) {
        if (canManage(dt, authRole, authMaDinhDanh)) {
            return true;
        }
        if (dt == null || authMaDinhDanh == null || authMaDinhDanh.isBlank()) {
            return false;
        }
        if ("SINH_VIEN".equals(authRole) && dt.getThanhVienList() != null) {
            return dt.getThanhVienList().stream().anyMatch(tv -> authMaDinhDanh.equals(tv.getMaSv()));
        }
        return false;
    }

    private List<HoiDongClientDTO> fetchAllCouncilsSafe() {
        if (councilClient == null) return List.of();
        try {
            ApiResponse<List<HoiDongClientDTO>> res = councilClient.getAllHoiDong();
            return (res != null && res.getData() != null) ? res.getData() : List.of();
        } catch (Exception e) {
            log.debug("Không thể truy vấn council-service: {}", e.getMessage());
            return List.of();
        }
    }

    private boolean isAssignedCouncilMember(String maDeTai, String authRole, String authMaDinhDanh, List<HoiDongClientDTO> councils) {
        if (!"GIANG_VIEN".equals(authRole) || authMaDinhDanh == null || authMaDinhDanh.isBlank() || maDeTai == null) {
            return false;
        }
        return councils.stream().anyMatch(hd -> {
            boolean hasTopic = hd.getDeTaiList() != null
                    && hd.getDeTaiList().stream().anyMatch(dt -> maDeTai.equals(dt.getMaDeTai()));
            boolean hasLecturer = hd.getThanhVienList() != null
                    && hd.getThanhVienList().stream().anyMatch(tv -> authMaDinhDanh.equals(tv.getMaGv()));
            return hasTopic && hasLecturer;
        });
    }

    private boolean canView(TaiLieu tl, DeTaiClientDTO dt, String authRole, String authMaDinhDanh, List<HoiDongClientDTO> councils) {
        if (isAdminOrManager(authRole)) {
            return true;
        }
        String mode = tl.getCheDoXem() != null ? tl.getCheDoXem().toUpperCase(Locale.ROOT) : "CHI_MINH_TOI";
        if ("CONG_KHAI".equals(mode)) {
            return true;
        }
        if (isGroupMemberOrAdvisor(dt, authRole, authMaDinhDanh)) {
            return true;
        }
        if (isAssignedCouncilMember(tl.getMaDeTai(), authRole, authMaDinhDanh, councils)) {
            return true;
        }
        if ("CHI_DINH".equals(mode) && authMaDinhDanh != null && !authMaDinhDanh.isBlank()) {
            return quyenXemRepository.existsByTaiLieuIdAndMaNguoiDung(tl.getId(), authMaDinhDanh);
        }
        return false;
    }

    private String normalizeVisibility(String raw) {
        if (raw == null || raw.isBlank()) {
            return "CHI_MINH_TOI";
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_VISIBILITY.contains(normalized)) {
            throw new IllegalArgumentException("Chế độ xem không hợp lệ. Chỉ chấp nhận: " + ALLOWED_VISIBILITY);
        }
        return normalized;
    }

    private void saveAllowedViewers(Long taiLieuId, String cheDoXem, List<String> danhSachNguoiXem) {
        quyenXemRepository.deleteByTaiLieuId(taiLieuId);
        if (!"CHI_DINH".equals(cheDoXem) || danhSachNguoiXem == null) {
            return;
        }
        Set<String> uniqueUsers = danhSachNguoiXem.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toCollection(LinkedHashSet::new));

        for (String maUser : uniqueUsers) {
            quyenXemRepository.save(new TaiLieuQuyenXem(taiLieuId, maUser));
        }
    }

    private TaiLieuDTO toDto(TaiLieu tl, boolean canEdit) {
        List<String> viewers = "CHI_DINH".equals(tl.getCheDoXem())
                ? quyenXemRepository.findByTaiLieuId(tl.getId()).stream()
                        .map(TaiLieuQuyenXem::getMaNguoiDung)
                        .collect(Collectors.toList())
                : List.of();
        return new TaiLieuDTO(
                tl.getId(),
                tl.getMaDeTai(),
                tl.getTenFile(),
                tl.getDuongDan(),
                tl.getLoaiTaiLieu(),
                tl.getKichThuoc(),
                tl.getNguoiUpload(),
                tl.getCheDoXem() != null ? tl.getCheDoXem() : "CHI_MINH_TOI",
                viewers,
                canEdit,
                tl.getNgayUpload()
        );
    }

    private String sanitizeAndValidateFilename(String rawFilename) {
        String cleaned = StringUtils.cleanPath(rawFilename != null ? rawFilename : "");
        String baseName = Paths.get(cleaned).getFileName().toString();
        if (baseName.isBlank() || baseName.contains("..")) {
            throw new IllegalArgumentException("Tên tệp không hợp lệ");
        }
        int dotIdx = baseName.lastIndexOf('.');
        String ext = dotIdx >= 0 ? baseName.substring(dotIdx + 1).toLowerCase() : "";
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new IllegalArgumentException("Định dạng tệp không được hỗ trợ. Chỉ chấp nhận: " + ALLOWED_EXTENSIONS);
        }
        return baseName;
    }

    private Path resolveFilePath(String storedPath) {
        if (storedPath == null || storedPath.isBlank()) {
            throw new SecurityException("Đường dẫn tệp không hợp lệ");
        }
        String normalizedRaw = storedPath.replace('\\', '/').trim();
        if (normalizedRaw.startsWith("/uploads/")) {
            normalizedRaw = normalizedRaw.substring("/uploads/".length());
        }
        Path candidate = Paths.get(normalizedRaw);
        Path resolved = candidate.isAbsolute()
                ? candidate.normalize()
                : rootPath.resolve(candidate).normalize();
        if (!resolved.startsWith(rootPath)) {
            throw new SecurityException("Đường dẫn tệp vượt ra ngoài thư mục lưu trữ được phép");
        }
        return resolved;
    }

    private void verifyMagicBytes(MultipartFile file, String originalFilename) {
        int dotIdx = originalFilename.lastIndexOf('.');
        String ext = dotIdx >= 0 ? originalFilename.substring(dotIdx + 1).toLowerCase(Locale.ROOT) : "";
        Set<String> allowedMimes = ALLOWED_MIME_BY_EXT.getOrDefault(ext, Set.of());
        String detectedMime;
        try (var is = file.getInputStream()) {
            detectedMime = TIKA.detect(is, originalFilename);
        } catch (IOException e) {
            throw new IllegalArgumentException("Không thể đọc nội dung tệp tải lên");
        }
        if (detectedMime == null || !allowedMimes.contains(detectedMime.toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("Nội dung tệp (" + detectedMime + ") không khớp định dạng ." + ext + " (phát hiện giả mạo Magic Bytes)");
        }
    }

    @Override
    public boolean checkUploadPermission(String maDeTai, String authRole, String authMaDinhDanh) {
        DeTaiClientDTO dt = fetchDeTaiInfo(maDeTai, false);
        return canManage(dt, authRole, authMaDinhDanh);
    }

    private String normalizeDocType(String raw) {
        if (raw == null || raw.isBlank()) {
            return "THUYET_MINH";
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_DOC_TYPES.contains(normalized)) {
            throw new IllegalArgumentException("Loại tài liệu không hợp lệ. Chỉ chấp nhận: " + ALLOWED_DOC_TYPES);
        }
        return normalized;
    }

    private void checkTrongKhoangNgay(LocalDate today, LocalDate from, LocalDate to, String errMsg) {
        if ((from != null && today.isBefore(from)) || (to != null && today.isAfter(to))) {
            throw new IllegalStateException(errMsg);
        }
    }

    private void verifyUploadDeadlineForTopic(DeTaiClientDTO dt, String docType) {
        if (dt == null || dt.getMaDot() == null || dt.getMaDot().isBlank()) {
            return;
        }
        DotNghienCuuClientDTO dot;
        try {
            ApiResponse<DotNghienCuuClientDTO> res = deTaiClient.getDotByMa(dt.getMaDot());
            dot = (res != null) ? res.getData() : null;
        } catch (Exception e) {
            log.warn("Không thể kiểm tra hạn nộp Đợt {}: {}", dt.getMaDot(), e.getMessage());
            throw new IllegalStateException("Không thể kết nối đến detai-service để kiểm tra hạn nộp của Đợt NCKH.");
        }
        if (dot == null) {
            return;
        }
        if ("DONG".equalsIgnoreCase(dot.getTrangThai())) {
            throw new IllegalStateException("Đợt NCKH " + dot.getMaDot() + " đã đóng, không thể tải lên tài liệu mới.");
        }
        if (!"DANG_MO".equalsIgnoreCase(dot.getTrangThai())) {
            throw new IllegalStateException("Đợt NCKH " + dot.getMaDot() + " hiện chưa mở (" + dot.getTrangThai() + ").");
        }
        LocalDate today = LocalDate.now();
        checkTrongKhoangNgay(today, dot.getNgayMoDangKy(), null,
                "Đợt NCKH " + dot.getMaDot() + " chưa bắt đầu (mở từ ngày " + dot.getNgayMoDangKy() + ").");
        if ("THUYET_MINH".equals(docType)) {
            checkTrongKhoangNgay(today, null, dot.getHanNopThuyetMinh(),
                    "Đã quá hạn nộp Bản thuyết minh của Đợt " + dot.getMaDot()
                            + " (hạn nộp: " + dot.getHanNopThuyetMinh() + ").");
        }
        if ("BAO_CAO_NGHIEM_THU".equals(docType)) {
            checkTrongKhoangNgay(today, null, dot.getHanNopBaoCao(),
                    "Đã quá hạn nộp Báo cáo hoàn thành của Đợt " + dot.getMaDot()
                            + " (hạn nộp: " + dot.getHanNopBaoCao() + ").");
        }
    }

    private boolean isTopicAssignedToCouncilType(String maDeTai, String expectedCouncilType) {
        return fetchAllCouncilsSafe().stream()
                .filter(hd -> expectedCouncilType.equalsIgnoreCase(hd.getLoaiHoiDong()))
                .anyMatch(hd -> hd.getDeTaiList() != null
                        && hd.getDeTaiList().stream().anyMatch(dt -> maDeTai.equals(dt.getMaDeTai())));
    }

    private DeTaiClientDTO checkQuyenUpload(String maDeTai, String authRole, String authMaDinhDanh) {
        DeTaiClientDTO dt = fetchDeTaiInfo(maDeTai, true);
        if (!canManage(dt, authRole, authMaDinhDanh)) {
            throw new SecurityException("Chỉ giảng viên hướng dẫn, sinh viên đại diện hoặc cán bộ Quản lý NCKH mới được upload tài liệu");
        }
        if (dt.getTrangThai() != null && CLOSED_TOPIC_STATUSES.contains(dt.getTrangThai())) {
            throw new IllegalStateException("Đề tài " + maDeTai + " đang ở trạng thái " + dt.getTrangThai() + " nên không thể tải lên tài liệu mới");
        }
        return dt;
    }

    private void luuFileLenDia(MultipartFile file, String savedFilename) {
        try {
            Path targetLocation = resolveFilePath(savedFilename);
            Files.copy(file.getInputStream(), targetLocation, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new IllegalStateException("Không thể lưu trữ tệp lên máy chủ. Vui lòng thử lại sau.", e);
        }
    }

    @Override
    @Transactional
    public TaiLieuDTO uploadFile(String maDeTai, String loaiTaiLieu, String cheDoXem, List<String> danhSachNguoiXem,
                                 String authRole, String authMaDinhDanh, String authUser, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Không thể tải lên file rỗng");
        }
        DeTaiClientDTO dt = checkQuyenUpload(maDeTai, authRole, authMaDinhDanh);
        String docType = normalizeDocType(loaiTaiLieu);
        verifyUploadDeadlineForTopic(dt, docType);

        String visibility = normalizeVisibility(cheDoXem);
        String originalFilename = sanitizeAndValidateFilename(file.getOriginalFilename());
        verifyMagicBytes(file, originalFilename);
        String savedFilename = UUID.randomUUID() + "_" + originalFilename;
        String uploader = (authMaDinhDanh != null && !authMaDinhDanh.isBlank())
                ? authMaDinhDanh
                : (authUser != null && !authUser.isBlank() ? authUser : "SYSTEM");

        luuFileLenDia(file, savedFilename);
        TaiLieu saved = taiLieuRepository.save(new TaiLieu(
                maDeTai, originalFilename, savedFilename, docType, file.getSize(), uploader, visibility));
        saveAllowedViewers(saved.getId(), visibility, danhSachNguoiXem);
        return toDto(saved, true);
    }

    @Override
    public HoSoDeTaiStatusDTO getHoSoStatus(String maDeTai) {
        if (maDeTai == null || maDeTai.isBlank()) {
            throw new IllegalArgumentException("Mã đề tài không được để trống");
        }
        String code = maDeTai.trim();
        List<TaiLieu> docs = taiLieuRepository.findByMaDeTaiOrderByNgayUploadDesc(code);
        long thuyetMinh = docs.stream().filter(d -> "THUYET_MINH".equalsIgnoreCase(d.getLoaiTaiLieu())).count();
        long baoCaoTienDo = docs.stream().filter(d -> "BAO_CAO_TIEN_DO".equalsIgnoreCase(d.getLoaiTaiLieu())).count();
        long baoCaoNghiemThu = docs.stream().filter(d -> "BAO_CAO_NGHIEM_THU".equalsIgnoreCase(d.getLoaiTaiLieu())).count();
        return new HoSoDeTaiStatusDTO(code, thuyetMinh, baoCaoTienDo, baoCaoNghiemThu);
    }

    @Override
    public List<TaiLieuDTO> getTaiLieuByDeTai(String maDeTai, String authRole, String authMaDinhDanh) {
        DeTaiClientDTO dt = fetchDeTaiInfo(maDeTai, false);
        List<HoiDongClientDTO> councils = "GIANG_VIEN".equals(authRole) ? fetchAllCouncilsSafe() : List.of();
        boolean canEdit = canManage(dt, authRole, authMaDinhDanh);
        return taiLieuRepository.findByMaDeTaiOrderByNgayUploadDesc(maDeTai).stream()
                .filter(tl -> canView(tl, dt, authRole, authMaDinhDanh, councils))
                .map(tl -> toDto(tl, canEdit))
                .collect(Collectors.toList());
    }

    private boolean khopTuKhoa(TaiLieu tl, String[] tokens) {
        if (tokens.length == 0) return true;
        String searchable = (TextNormalizer.normalizeVietnamese(tl.getTenFile()) + " "
                + TextNormalizer.normalizeVietnamese(tl.getMaDeTai()) + " "
                + TextNormalizer.normalizeVietnamese(tl.getNguoiUpload()) + " "
                + TextNormalizer.normalizeVietnamese(tl.getLoaiTaiLieu())).replace('_', ' ');
        for (String tok : tokens) {
            if (!tok.isEmpty() && !searchable.contains(tok)) return false;
        }
        return true;
    }

    @Override
    public List<TaiLieuDTO> getAllTaiLieu(String q, String loaiTaiLieu, String maDeTai, String authRole, String authMaDinhDanh) {
        List<TaiLieu> source = (maDeTai != null && !maDeTai.isBlank())
                ? taiLieuRepository.findByMaDeTaiOrderByNgayUploadDesc(maDeTai.trim())
                : taiLieuRepository.findAllByOrderByNgayUploadDesc();

        Map<String, DeTaiClientDTO> topicCache = new HashMap<>();
        List<HoiDongClientDTO> councils = "GIANG_VIEN".equals(authRole) ? fetchAllCouncilsSafe() : List.of();
        String normalizedQ = TextNormalizer.normalizeVietnamese(q).trim();
        String[] tokens = normalizedQ.isEmpty() ? new String[0] : normalizedQ.split("\\s+");

        return source.stream()
                .filter(tl -> loaiTaiLieu == null || loaiTaiLieu.isBlank() || loaiTaiLieu.equalsIgnoreCase(tl.getLoaiTaiLieu()))
                .filter(tl -> khopTuKhoa(tl, tokens))
                .filter(tl -> {
                    DeTaiClientDTO dt = topicCache.computeIfAbsent(tl.getMaDeTai(), code -> fetchDeTaiInfo(code, false));
                    return canView(tl, dt, authRole, authMaDinhDanh, councils);
                })
                .map(tl -> {
                    DeTaiClientDTO dt = topicCache.get(tl.getMaDeTai());
                    return toDto(tl, canManage(dt, authRole, authMaDinhDanh));
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public TaiLieuDTO updateVisibility(Long id, CapNhatQuyenXemRequest req, String authRole, String authMaDinhDanh) {
        TaiLieu tl = taiLieuRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài liệu: " + id));

        DeTaiClientDTO dt = fetchDeTaiInfo(tl.getMaDeTai(), false);
        if (!canManage(dt, authRole, authMaDinhDanh)) {
            throw new SecurityException("Bạn không có quyền thay đổi chế độ xem của tài liệu này");
        }

        String visibility = normalizeVisibility(req != null ? req.getCheDoXem() : null);
        tl.setCheDoXem(visibility);
        TaiLieu saved = taiLieuRepository.save(tl);
        saveAllowedViewers(saved.getId(), visibility, req != null ? req.getDanhSachNguoiXem() : List.of());

        return toDto(saved, true);
    }

    @Override
    public FileDownload downloadFile(Long id, String authRole, String authMaDinhDanh) {
        TaiLieu tl = taiLieuRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài liệu: " + id));

        DeTaiClientDTO dt = fetchDeTaiInfo(tl.getMaDeTai(), false);
        List<HoiDongClientDTO> councils = "GIANG_VIEN".equals(authRole) ? fetchAllCouncilsSafe() : List.of();
        if (!canView(tl, dt, authRole, authMaDinhDanh, councils)) {
            throw new SecurityException("Bạn không có quyền tải tài liệu này");
        }

        try {
            Path filePath = resolveFilePath(tl.getDuongDan());
            Resource resource = new UrlResource(filePath.toUri());
            if (resource.exists() && resource.isReadable()) {
                return new FileDownload(tl.getTenFile(), resource);
            }
            throw new java.util.NoSuchElementException("Tệp tài liệu không tồn tại trên hệ thống lưu trữ.");
        } catch (MalformedURLException e) {
            throw new IllegalArgumentException("Đường dẫn tệp tài liệu không hợp lệ.", e);
        }
    }

    private void checkXoaTaiLieuBatBuoc(TaiLieu tl, String topicStatus) {
        if (topicStatus != null && CLEANABLE_TOPIC_STATUSES.contains(topicStatus)) {
            return;
        }
        List<TaiLieu> allTopicDocs = taiLieuRepository.findByMaDeTaiOrderByNgayUploadDesc(tl.getMaDeTai());
        if ("THUYET_MINH".equalsIgnoreCase(tl.getLoaiTaiLieu())) {
            long sameTypeCount = allTopicDocs.stream().filter(d -> "THUYET_MINH".equalsIgnoreCase(d.getLoaiTaiLieu())).count();
            boolean approvedOrLater = topicStatus != null && !"CHO_DUYET".equals(topicStatus);
            if (sameTypeCount <= 1 && (approvedOrLater || isTopicAssignedToCouncilType(tl.getMaDeTai(), "DE_CUONG"))) {
                throw new IllegalStateException("Không thể xóa bản thuyết minh duy nhất sau khi đề tài đã đưa ra Hội đồng hoặc đã được duyệt (hãy upload bản mới trước nếu cần thay thế)");
            }
        } else if ("BAO_CAO_NGHIEM_THU".equalsIgnoreCase(tl.getLoaiTaiLieu())) {
            long sameTypeCount = allTopicDocs.stream().filter(d -> "BAO_CAO_NGHIEM_THU".equalsIgnoreCase(d.getLoaiTaiLieu())).count();
            boolean awaitingAcceptance = "CHO_NGHIEM_THU".equals(topicStatus);
            if (sameTypeCount <= 1 && (awaitingAcceptance || isTopicAssignedToCouncilType(tl.getMaDeTai(), "BAO_VE_CHINH_THUC"))) {
                throw new IllegalStateException("Không thể xóa báo cáo hoàn thành duy nhất khi đề tài đang chờ nghiệm thu hoặc đã gán Hội đồng bảo vệ (hãy upload bản mới trước nếu cần thay thế)");
            }
        }
    }

    private void xoaFileVatLy(String duongDan) {
        try {
            Files.deleteIfExists(resolveFilePath(duongDan));
        } catch (IOException e) {
            log.warn("Không thể xóa file vật lý: {}", e.getMessage());
        }
    }

    @Override
    @Transactional
    public void deleteFile(Long id, String authRole, String authMaDinhDanh) {
        TaiLieu tl = taiLieuRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài liệu: " + id));

        DeTaiClientDTO dt = fetchDeTaiInfo(tl.getMaDeTai(), false);
        if (!canManage(dt, authRole, authMaDinhDanh)) {
            throw new SecurityException("Bạn không có quyền xóa tài liệu này");
        }
        String topicStatus = dt != null ? dt.getTrangThai() : null;
        if (topicStatus != null && LOCKED_DELETE_STATUSES.contains(topicStatus)) {
            throw new IllegalStateException("Đề tài " + tl.getMaDeTai() + " đang ở trạng thái " + topicStatus + " nên hồ sơ đã khóa, không thể xóa");
        }
        checkXoaTaiLieuBatBuoc(tl, topicStatus);
        xoaFileVatLy(tl.getDuongDan());
        quyenXemRepository.deleteByTaiLieuId(id);
        taiLieuRepository.delete(tl);
    }
}
