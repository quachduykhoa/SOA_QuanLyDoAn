package com.soa.storage.helper;

import com.soa.common.dto.ApiResponse;
import com.soa.common.util.TextNormalizer;
import com.soa.common.util.TopicAuthUtils;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import java.net.MalformedURLException;
import com.soa.storage.client.CouncilClient;
import com.soa.storage.client.DeTaiClient;
import com.soa.storage.dto.StorageDTOs.*;
import com.soa.storage.entity.TaiLieu;
import com.soa.storage.entity.TaiLieuQuyenXem;
import com.soa.storage.repository.TaiLieuQuyenXemRepository;
import com.soa.storage.repository.TaiLieuRepository;
import feign.FeignException;
import org.apache.tika.Tika;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.core.io.ClassPathResource;

@Component
public class StorageHelper {

    private static final Logger log = LoggerFactory.getLogger(StorageHelper.class);
    private static final Tika TIKA = new Tika();

    public static final Map<String, Set<String>> ALLOWED_MIME_BY_EXT = Map.of(
            "pdf", Set.of("application/pdf"),
            "docx", Set.of("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "application/x-tika-ooxml", "application/zip"),
            "xlsx", Set.of("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "application/x-tika-ooxml", "application/zip"),
            "doc", Set.of("application/msword", "application/x-tika-msoffice"),
            "zip", Set.of("application/zip"),
            "rar", Set.of("application/x-rar-compressed", "application/vnd.rar"),
            "txt", Set.of("text/plain")
    );
    public static final Set<String> ALLOWED_VISIBILITY = Set.of("CHI_MINH_TOI", "CHI_DINH", "CONG_KHAI");
    public static final Set<String> ALLOWED_DOC_TYPES = Set.of("THUYET_MINH", "BAO_CAO_TIEN_DO", "BAO_CAO_NGHIEM_THU");
    public static final Set<String> CLOSED_TOPIC_STATUSES = Set.of("DA_HUY", "TU_CHOI", "DA_NGHIEM_THU", "CHO_HUY");
    public static final Set<String> LOCKED_DELETE_STATUSES = Set.of("DA_NGHIEM_THU", "CHO_HUY");
    public static final Set<String> CLEANABLE_TOPIC_STATUSES = Set.of("TU_CHOI", "DA_HUY");

    private final TaiLieuRepository taiLieuRepository;
    private final TaiLieuQuyenXemRepository quyenXemRepository;
    private final DeTaiClient deTaiClient;
    private final CouncilClient councilClient;

    public StorageHelper(TaiLieuRepository taiLieuRepository,
                         TaiLieuQuyenXemRepository quyenXemRepository,
                         DeTaiClient deTaiClient,
                         CouncilClient councilClient) {
        this.taiLieuRepository = taiLieuRepository;
        this.quyenXemRepository = quyenXemRepository;
        this.deTaiClient = deTaiClient;
        this.councilClient = councilClient;
    }

    public DeTaiClientDTO fetchTopicInfo(String maDeTai, boolean throwIfNotFound) {
        if (maDeTai == null || maDeTai.isBlank()) {
            if (throwIfNotFound) throw new IllegalArgumentException("Mã đề tài không được để trống");
            return null;
        }
        try {
            ApiResponse<DeTaiClientDTO> res = deTaiClient.getDeTaiByMa(maDeTai);
            if (res != null && res.data() != null) return res.data();
        } catch (FeignException.NotFound e) {
            if (throwIfNotFound) throw new IllegalArgumentException("Không tìm thấy đề tài: " + maDeTai);
        } catch (Exception e) {
            log.warn("Không thể truy vấn detai-service cho đề tài {}: {}", maDeTai, e.getMessage());
            if (throwIfNotFound) throw new IllegalStateException("Không thể kết nối đến detai-service để xác thực quyền đề tài");
        }
        return null;
    }

    public boolean canManageTopic(DeTaiClientDTO dt, String authRole, String authMaDinhDanh) {
        if ("ADMIN".equals(authRole) || "QUAN_LY".equals(authRole)) return true;
        if (dt == null || authMaDinhDanh == null || authMaDinhDanh.isBlank()) return false;
        if ("GIANG_VIEN".equals(authRole)) return authMaDinhDanh.equals(dt.maGvhd());
        if ("SINH_VIEN".equals(authRole)) {
            if (authMaDinhDanh.equals(dt.maSvChuNhiem())) return true;
            return dt.thanhVienList() != null && dt.thanhVienList().stream().anyMatch(tv ->
                    authMaDinhDanh.equals(tv.maSv())
                            && ("DAI_DIEN".equals(tv.vaiTroThanhVien()) || "CHU_NHIEM".equals(tv.vaiTroThanhVien())));
        }
        return false;
    }

    public List<HoiDongClientDTO> fetchAllCouncilsSafe() {
        if (councilClient == null) return List.of();
        try {
            ApiResponse<List<HoiDongClientDTO>> res = councilClient.getAllHoiDong();
            return (res != null && res.data() != null) ? res.data() : List.of();
        } catch (Exception e) {
            log.debug("Không thể truy vấn council-service: {}", e.getMessage());
            return List.of();
        }
    }

    public boolean matchesCouncil(List<HoiDongClientDTO> councils, String maDeTai, String expectedType, String maGv) {
        if (maDeTai == null) return false;
        return councils.stream()
                .filter(hd -> expectedType == null || expectedType.equalsIgnoreCase(hd.loaiHoiDong()))
                .anyMatch(hd -> {
                    boolean hasTopic = hd.deTaiList() != null
                            && hd.deTaiList().stream().anyMatch(dt -> maDeTai.equals(dt.maDeTai()));
                    if (!hasTopic) return false;
                    return maGv == null || (hd.thanhVienList() != null
                            && hd.thanhVienList().stream().anyMatch(tv -> maGv.equals(tv.maGv())));
                });
    }

    public boolean canViewDocument(TaiLieu tl, DeTaiClientDTO dt, String authRole, String authMaDinhDanh, List<HoiDongClientDTO> councils) {
        if (canManageTopic(dt, authRole, authMaDinhDanh)) return true;
        String mode = tl.getCheDoXem() != null ? tl.getCheDoXem().toUpperCase(Locale.ROOT) : "CHI_MINH_TOI";
        if ("CONG_KHAI".equals(mode)) return true;
        if (authMaDinhDanh == null || authMaDinhDanh.isBlank()) return false;
        boolean isMember = "SINH_VIEN".equals(authRole) && dt != null && dt.thanhVienList() != null
                && dt.thanhVienList().stream().anyMatch(tv -> authMaDinhDanh.equals(tv.maSv()));
        if (isMember) return true;
        if ("GIANG_VIEN".equals(authRole) && matchesCouncil(councils, tl.getMaDeTai(), null, authMaDinhDanh)) return true;
        return "CHI_DINH".equals(mode) && quyenXemRepository.existsByTaiLieuIdAndMaNguoiDung(tl.getId(), authMaDinhDanh);
    }

    public String normalizeOption(String raw, String defaultVal, Set<String> allowed, String label) {
        if (raw == null || raw.isBlank()) return defaultVal;
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (!allowed.contains(normalized)) {
            throw new IllegalArgumentException(label + " không hợp lệ. Chỉ chấp nhận: " + allowed);
        }
        return normalized;
    }

    public String validateUploadedFile(MultipartFile file) {
        String rawName = file.getOriginalFilename();
        String cleaned = rawName != null ? StringUtils.cleanPath(rawName) : "";
        Path fileName = cleaned.isBlank() ? null : Paths.get(cleaned).getFileName();
        String baseName = fileName != null ? fileName.toString() : "";
        if (baseName.isBlank() || baseName.contains("..")) {
            throw new IllegalArgumentException("Tên tệp không hợp lệ");
        }
        int dotIdx = baseName.lastIndexOf('.');
        String ext = dotIdx >= 0 ? baseName.substring(dotIdx + 1).toLowerCase(Locale.ROOT) : "";
        Set<String> allowedMimes = ALLOWED_MIME_BY_EXT.get(ext);
        if (allowedMimes == null) {
            throw new IllegalArgumentException("Định dạng tệp không được hỗ trợ. Chỉ chấp nhận: " + ALLOWED_MIME_BY_EXT.keySet());
        }
        String detectedMime;
        try (var is = file.getInputStream()) {
            detectedMime = TIKA.detect(is, baseName);
        } catch (IOException e) {
            throw new IllegalArgumentException("Không thể đọc nội dung tệp tải lên");
        }
        if (detectedMime == null || !allowedMimes.contains(detectedMime.toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("Nội dung tệp (" + detectedMime + ") không khớp định dạng ." + ext + " (phát hiện giả mạo Magic Bytes)");
        }
        return baseName;
    }

    public Path resolveFilePath(Path rootPath, String storedPath) {
        if (storedPath == null || storedPath.isBlank()) {
            throw new SecurityException("Đường dẫn tệp không hợp lệ");
        }
        String normalizedRaw = storedPath.replace('\\', '/').trim();
        if (normalizedRaw.startsWith("/uploads/")) {
            normalizedRaw = normalizedRaw.substring("/uploads/".length());
        }
        Path candidate = Paths.get(normalizedRaw);
        Path resolved = candidate.isAbsolute() ? candidate.normalize() : rootPath.resolve(candidate).normalize();
        if (!resolved.startsWith(rootPath)) {
            throw new SecurityException("Đường dẫn tệp vượt ra ngoài thư mục lưu trữ được phép");
        }
        return resolved;
    }

    public void checkUploadDeadline(DeTaiClientDTO dt, String docType) {
        if (dt == null || dt.maDot() == null || dt.maDot().isBlank()) return;
        DotNghienCuuClientDTO dot;
        try {
            ApiResponse<DotNghienCuuClientDTO> res = deTaiClient.getDotByMa(dt.maDot());
            dot = res != null ? res.data() : null;
        } catch (Exception e) {
            log.warn("Không thể kiểm tra hạn nộp Đợt {}: {}", dt.maDot(), e.getMessage());
            throw new IllegalStateException("Không thể kết nối đến detai-service để kiểm tra hạn nộp của Đợt NCKH.");
        }
        if (dot == null) return;
        if ("DONG".equalsIgnoreCase(dot.trangThai())) {
            throw new IllegalStateException("Đợt NCKH " + dot.maDot() + " đã đóng, không thể tải lên tài liệu mới.");
        }
        if (!"DANG_MO".equalsIgnoreCase(dot.trangThai())) {
            throw new IllegalStateException("Đợt NCKH " + dot.maDot() + " hiện chưa mở (" + dot.trangThai() + ").");
        }
        LocalDate today = LocalDate.now();
        if (dot.ngayMoDangKy() != null && today.isBefore(dot.ngayMoDangKy())) {
            throw new IllegalStateException("Đợt NCKH " + dot.maDot() + " chưa bắt đầu (mở từ ngày " + dot.ngayMoDangKy() + ").");
        }
        if ("THUYET_MINH".equals(docType) && dot.hanNopThuyetMinh() != null && today.isAfter(dot.hanNopThuyetMinh())) {
            throw new IllegalStateException("Đã quá hạn nộp Bản thuyết minh của Đợt " + dot.maDot() + " (hạn nộp: " + dot.hanNopThuyetMinh() + ").");
        }
        if ("BAO_CAO_NGHIEM_THU".equals(docType) && dot.hanNopBaoCao() != null && today.isAfter(dot.hanNopBaoCao())) {
            throw new IllegalStateException("Đã quá hạn nộp Báo cáo hoàn thành của Đợt " + dot.maDot() + " (hạn nộp: " + dot.hanNopBaoCao() + ").");
        }
    }

    public void checkDeleteAllowed(TaiLieu tl, DeTaiClientDTO dt) {
        if (dt == null) {
            throw new IllegalStateException("Không thể xác thực trạng thái đề tài " + tl.getMaDeTai() + " từ detai-service nên không thể xóa tài liệu");
        }
        String status = dt.trangThai();
        if (status != null && LOCKED_DELETE_STATUSES.contains(status)) {
            throw new IllegalStateException("Đề tài " + tl.getMaDeTai() + " đang ở trạng thái " + status + " nên hồ sơ đã khóa, không thể xóa");
        }
        if (status != null && CLEANABLE_TOPIC_STATUSES.contains(status)) return;

        List<TaiLieu> topicDocs = taiLieuRepository.findByMaDeTaiOrderByNgayUploadDesc(tl.getMaDeTai());
        long sameTypeCount = topicDocs.stream().filter(d -> tl.getLoaiTaiLieu().equalsIgnoreCase(d.getLoaiTaiLieu())).count();
        if ("THUYET_MINH".equalsIgnoreCase(tl.getLoaiTaiLieu()) && sameTypeCount <= 1
                && ((status != null && !"CHO_DUYET".equals(status)) || matchesCouncil(fetchAllCouncilsSafe(), tl.getMaDeTai(), "DE_CUONG", null))) {
            throw new IllegalStateException("Không thể xóa bản thuyết minh duy nhất sau khi đề tài đã đưa ra Hội đồng hoặc đã được duyệt (hãy upload bản mới trước nếu cần thay thế)");
        }
        if ("BAO_CAO_NGHIEM_THU".equalsIgnoreCase(tl.getLoaiTaiLieu()) && sameTypeCount <= 1
                && ("CHO_NGHIEM_THU".equals(status) || matchesCouncil(fetchAllCouncilsSafe(), tl.getMaDeTai(), "BAO_VE_CHINH_THUC", null))) {
            throw new IllegalStateException("Không thể xóa báo cáo hoàn thành duy nhất khi đề tài đang chờ nghiệm thu hoặc đã gán Hội đồng bảo vệ (hãy upload bản mới trước nếu cần thay thế)");
        }
    }

    public void saveAllowedViewers(Long taiLieuId, String cheDoXem, List<String> danhSachNguoiXem) {
        quyenXemRepository.deleteByTaiLieuId(taiLieuId);
        quyenXemRepository.flush();
        if (!"CHI_DINH".equals(cheDoXem) || danhSachNguoiXem == null) return;
        List<TaiLieuQuyenXem> viewers = danhSachNguoiXem.stream()
                .filter(Objects::nonNull).map(String::trim).filter(s -> !s.isEmpty()).distinct()
                .map(maUser -> new TaiLieuQuyenXem(taiLieuId, maUser))
                .toList();
        if (!viewers.isEmpty()) quyenXemRepository.saveAll(viewers);
    }

    public TaiLieuDTO toDto(TaiLieu tl, boolean canEdit) {
        List<String> viewers = "CHI_DINH".equals(tl.getCheDoXem())
                ? quyenXemRepository.findByTaiLieuId(tl.getId()).stream().map(TaiLieuQuyenXem::getMaNguoiDung).toList()
                : List.of();
        return toDto(tl, canEdit, viewers);
    }

    public TaiLieuDTO toDto(TaiLieu tl, boolean canEdit, List<String> viewers) {
        return new TaiLieuDTO(
                tl.getId(), tl.getMaDeTai(), tl.getTenFile(), tl.getDuongDan(), tl.getLoaiTaiLieu(),
                tl.getKichThuoc(), tl.getNguoiUpload(), tl.getCheDoXem() != null ? tl.getCheDoXem() : "CHI_MINH_TOI",
                viewers, canEdit, tl.getNgayUpload());
    }

    public boolean matchesSearch(TaiLieu tl, String[] tokens) {
        if (tokens.length == 0) return true;
        String searchable = (TextNormalizer.normalizeVietnamese(tl.getTenFile()) + " "
                + TextNormalizer.normalizeVietnamese(tl.getMaDeTai()) + " "
                + TextNormalizer.normalizeVietnamese(tl.getNguoiUpload()) + " "
                + TextNormalizer.normalizeVietnamese(tl.getLoaiTaiLieu())).replace('_', ' ');
        return Arrays.stream(tokens).allMatch(searchable::contains);
    }

    public Path initStorageRoot(String uploadDir, Map<String, String> seedTemplates) {
        try {
            Path root = Paths.get(uploadDir).toAbsolutePath().normalize();
            Files.createDirectories(root);
            for (var entry : seedTemplates.entrySet()) {
                try {
                    Path target = resolveFilePath(root, entry.getKey());
                    ClassPathResource src = new ClassPathResource(entry.getValue());
                    if (!Files.exists(target) && src.exists()) {
                        try (var in = src.getInputStream()) {
                            Files.copy(in, target);
                        }
                    }
                } catch (Exception ex) {
                    log.debug("Skip seed file {}: {}", entry.getKey(), ex.getMessage());
                }
            }
            return root;
        } catch (IOException e) {
            log.error("Could not initialize storage directory", e);
            return null;
        }
    }

    public Path storeFileToDisk(Path rootPath, String savedFilename, MultipartFile file) {
        Path targetPath = resolveFilePath(rootPath, savedFilename);
        try (var in = file.getInputStream()) {
            if (targetPath.getParent() != null) Files.createDirectories(targetPath.getParent());
            Files.copy(in, targetPath, StandardCopyOption.REPLACE_EXISTING);
            return targetPath;
        } catch (IOException e) {
            throw new IllegalStateException("Không thể lưu trữ tệp lên máy chủ. Vui lòng thử lại sau.", e);
        }
    }

    public void deleteFileQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            log.warn("Không thể xóa file vật lý {}: {}", path, e.getMessage());
        }
    }

    public HoSoDeTaiStatusDTO buildDocumentStatus(String code, List<TaiLieu> docs) {
        long thuyetMinh = docs.stream().filter(d -> "THUYET_MINH".equalsIgnoreCase(d.getLoaiTaiLieu())).count();
        long baoCaoTienDo = docs.stream().filter(d -> "BAO_CAO_TIEN_DO".equalsIgnoreCase(d.getLoaiTaiLieu())).count();
        long baoCaoNghiemThu = docs.stream().filter(d -> "BAO_CAO_NGHIEM_THU".equalsIgnoreCase(d.getLoaiTaiLieu())).count();
        return new HoSoDeTaiStatusDTO(code, thuyetMinh, baoCaoTienDo, baoCaoNghiemThu);
    }

    public List<TaiLieuDTO> locTaiLieuDuocXem(List<TaiLieu> source, String q, String loaiTaiLieu,
                                                         String authRole, String authMaDinhDanh) {
        Map<String, Optional<DeTaiClientDTO>> topicCache = new HashMap<>();
        List<HoiDongClientDTO> councils = "GIANG_VIEN".equals(authRole) ? fetchAllCouncilsSafe() : List.of();
        String normalizedQ = TextNormalizer.normalizeVietnamese(q).trim();
        String[] tokens = normalizedQ.isEmpty() ? new String[0] : normalizedQ.split("\\s+");

        List<TaiLieu> visible = source.stream()
                .filter(tl -> loaiTaiLieu == null || loaiTaiLieu.isBlank() || loaiTaiLieu.equalsIgnoreCase(tl.getLoaiTaiLieu()))
                .filter(tl -> matchesSearch(tl, tokens))
                .filter(tl -> {
                    DeTaiClientDTO dt = topicCache.computeIfAbsent(
                            tl.getMaDeTai(), c -> Optional.ofNullable(fetchTopicInfo(c, false))).orElse(null);
                    return canViewDocument(tl, dt, authRole, authMaDinhDanh, councils);
                })
                .toList();

        List<Long> chiDinhIds = visible.stream()
                .filter(tl -> "CHI_DINH".equals(tl.getCheDoXem()) && tl.getId() != null)
                .map(TaiLieu::getId).toList();
        Map<Long, List<String>> viewersByDocId = chiDinhIds.isEmpty()
                ? Map.of()
                : quyenXemRepository.findByTaiLieuIdIn(chiDinhIds).stream()
                        .collect(Collectors.groupingBy(
                                TaiLieuQuyenXem::getTaiLieuId,
                                Collectors.mapping(TaiLieuQuyenXem::getMaNguoiDung, Collectors.toList())));

        return visible.stream()
                .map(tl -> {
                    DeTaiClientDTO dt = topicCache.getOrDefault(tl.getMaDeTai(), Optional.empty()).orElse(null);
                    List<String> viewers = "CHI_DINH".equals(tl.getCheDoXem())
                            ? viewersByDocId.getOrDefault(tl.getId(), List.of()) : List.of();
                    return toDto(tl, canManageTopic(dt, authRole, authMaDinhDanh), viewers);
                })
                .collect(Collectors.toList());
    }

    public void requireCanManageTopic(DeTaiClientDTO dt, String authRole, String authMaDinhDanh, String message) {
        if (!canManageTopic(dt, authRole, authMaDinhDanh)) {
            throw new SecurityException(message);
        }
    }

    public void checkTopicAcceptsUpload(String maDeTai, DeTaiClientDTO dt) {
        if (dt.trangThai() != null && CLOSED_TOPIC_STATUSES.contains(dt.trangThai())) {
            throw new IllegalStateException(
                    "Đề tài " + maDeTai + " đang ở trạng thái " + dt.trangThai() + " nên không thể tải lên tài liệu mới");
        }
    }

    public String resolveUploader(String authMaDinhDanh, String authUser) {
        if (!TopicAuthUtils.isBlank(authMaDinhDanh)) return authMaDinhDanh;
        if (!TopicAuthUtils.isBlank(authUser)) return authUser;
        return "SYSTEM";
    }

    public FileDownload loadFileResource(Path rootPath, TaiLieu tl) {
        try {
            Resource resource = new UrlResource(resolveFilePath(rootPath, tl.getDuongDan()).toUri());
            if (resource.exists() && resource.isReadable()) return new FileDownload(tl.getTenFile(), resource);
            throw new NoSuchElementException("Tệp tài liệu không tồn tại trên hệ thống lưu trữ.");
        } catch (MalformedURLException e) {
            throw new IllegalArgumentException("Đường dẫn tệp tài liệu không hợp lệ.", e);
        }
    }

    public TaiLieuDTO executeUpload(Path rootPath, String maDeTai, String loaiTaiLieu, String cheDoXem,
                                    List<String> danhSachNguoiXem, String authRole, String authMaDinhDanh,
                                    String authUser, MultipartFile file) {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("Không thể tải lên file rỗng");
        DeTaiClientDTO dt = fetchTopicInfo(maDeTai, true);
        requireCanManageTopic(dt, authRole, authMaDinhDanh,
                "Chỉ giảng viên hướng dẫn, sinh viên đại diện hoặc cán bộ Quản lý NCKH mới được upload tài liệu");
        checkTopicAcceptsUpload(maDeTai, dt);

        String docType = normalizeOption(loaiTaiLieu, "THUYET_MINH", ALLOWED_DOC_TYPES, "Loại tài liệu");
        checkUploadDeadline(dt, docType);
        String visibility = normalizeOption(cheDoXem, "CHI_MINH_TOI", ALLOWED_VISIBILITY, "Chế độ xem");
        String originalFilename = validateUploadedFile(file);
        String savedFilename = UUID.randomUUID() + "_" + originalFilename;
        String uploader = resolveUploader(authMaDinhDanh, authUser);

        Path targetPath = storeFileToDisk(rootPath, savedFilename, file);
        try {
            TaiLieu saved = taiLieuRepository.save(new TaiLieu(
                    maDeTai, originalFilename, savedFilename, docType, file.getSize(), uploader, visibility));
            saveAllowedViewers(saved.getId(), visibility, danhSachNguoiXem);
            return toDto(saved, true);
        } catch (RuntimeException e) {
            deleteFileQuietly(targetPath);
            throw e;
        }
    }

    public List<TaiLieu> fetchDocumentsSource(String maDeTai) {
        return TopicAuthUtils.isBlank(maDeTai)
                ? taiLieuRepository.findAllByOrderByNgayUploadDesc()
                : taiLieuRepository.findByMaDeTaiOrderByNgayUploadDesc(maDeTai.trim());
    }

    public TaiLieuDTO executeUpdateVisibility(TaiLieu tl, CapNhatQuyenXemRequest req,
                                              String authRole, String authMaDinhDanh) {
        requireCanManageTopic(fetchTopicInfo(tl.getMaDeTai(), false),
                authRole, authMaDinhDanh, "Bạn không có quyền thay đổi chế độ xem của tài liệu này");
        String visibility = normalizeOption(
                req != null ? req.cheDoXem() : null, "CHI_MINH_TOI", ALLOWED_VISIBILITY, "Chế độ xem");
        tl.setCheDoXem(visibility);
        TaiLieu saved = taiLieuRepository.save(tl);
        saveAllowedViewers(saved.getId(), visibility, req != null ? req.danhSachNguoiXem() : List.of());
        return toDto(saved, true);
    }

    public void requireCanDownload(TaiLieu tl, String authRole, String authMaDinhDanh) {
        DeTaiClientDTO dt = fetchTopicInfo(tl.getMaDeTai(), false);
        List<HoiDongClientDTO> councils = "GIANG_VIEN".equals(authRole) ? fetchAllCouncilsSafe() : List.of();
        if (!canViewDocument(tl, dt, authRole, authMaDinhDanh, councils)) {
            throw new SecurityException("Bạn không có quyền tải tài liệu này");
        }
    }
}
