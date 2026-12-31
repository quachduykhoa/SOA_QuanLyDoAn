package com.soa.storage.helper;

import com.soa.common.util.TextNormalizer;
import com.soa.common.util.TopicAuthUtils;
import com.soa.storage.dto.StorageDTOs.BieuMauDTO;
import com.soa.storage.dto.StorageDTOs.FileDownload;
import com.soa.storage.entity.BieuMau;
import com.soa.storage.repository.BieuMauRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;

@Component
public class BieuMauHelper {

    private static final Logger log = LoggerFactory.getLogger(BieuMauHelper.class);
    private static final String TEMPLATE_DIR = "bieu-mau";
    private static final MediaType DOCX_TYPE =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");

    private record SeedItem(String maMau, String tieuDe, String moTa, String tenFile, String classpathSrc) {}

    private static final List<SeedItem> DEFAULT_SEEDS = List.of(
            new SeedItem("quy-che-nckh",
                    "Quy chế Quản lý hoạt động Khoa học và Công nghệ Trường Đại học Quy Nhơn",
                    "Ban hành theo QĐ số 845/QĐ-ĐHQN — Tài liệu gốc từ Phòng KHCN & ĐMST",
                    "Quy_Che_Quan_Ly_NCKH_QNU_845.pdf", "templates/quy-che-nckh.pdf"),
            new SeedItem("mau-01-thuyet-minh",
                    "Mẫu T.03a — Bản Thuyết minh đề tài NCKH cấp trường",
                    "Dùng cho Sinh viên / Giảng viên lập hồ sơ đăng ký xét duyệt đề cương",
                    "Mau_T03a_Thuyet_Minh_De_Tai_NCKH_QNU.docx", "templates/mau-01-thuyet-minh.docx"),
            new SeedItem("mau-02-phieu-de-xuat",
                    "Mẫu T.01 — Phiếu đề xuất đề tài NCKH cấp trường",
                    "Dùng để đề xuất danh mục đề tài nghiên cứu khoa học mới theo năm học",
                    "Mau_T01_Phieu_De_Xuat_De_Tai_NCKH_QNU.docx", "templates/mau-02-phieu-de-xuat.docx"),
            new SeedItem("mau-03-bao-cao-tong-ket",
                    "Mẫu T.12 — Hướng dẫn viết Báo cáo tổng kết & Nghiệm thu đề tài",
                    "Quy chuẩn trình bày Báo cáo hoàn thành nộp Hội đồng nghiệm thu QNU",
                    "Mau_T12_Huong_Dan_Bao_Cao_Tong_Ket_NCKH_QNU.docx", "templates/mau-03-bao-cao-tong-ket.docx"),
            new SeedItem("mau-04-phieu-danh-gia",
                    "Mẫu T.05 — Phiếu đánh giá thuyết minh đề tài NCKH",
                    "Dùng cho Hội đồng khoa học thẩm định và chấm điểm đề cương nghiên cứu",
                    "Mau_T05_Phieu_Danh_Gia_Thuyet_Minh_NCKH_QNU.docx", "templates/mau-04-phieu-danh-gia.docx")
    );

    private final StorageHelper storageHelper;

    public BieuMauHelper(StorageHelper storageHelper) {
        this.storageHelper = storageHelper;
    }

    public void seedDefaultTemplates(Path rootPath, BieuMauRepository repo) {
        if (rootPath == null) return;
        try {
            Files.createDirectories(rootPath.resolve(TEMPLATE_DIR));
        } catch (IOException e) {
            log.warn("Không thể tạo thư mục biểu mẫu: {}", e.getMessage());
            return;
        }
        boolean isEmptyDb = repo.count() == 0;
        for (SeedItem item : DEFAULT_SEEDS) {
            if (isEmptyDb) seedSingleTemplate(rootPath, repo, item);
            else restoreMissingSeedFile(rootPath, repo, item);
        }
    }

    private void restoreMissingSeedFile(Path rootPath, BieuMauRepository repo, SeedItem item) {
        repo.findByMaMau(item.maMau()).ifPresent(bm -> {
            try {
                Path target = storageHelper.resolveFilePath(rootPath, bm.getDuongDan());
                ClassPathResource src = new ClassPathResource(item.classpathSrc());
                if (!Files.exists(target) && src.exists()) {
                    Files.createDirectories(target.getParent());
                    try (var in = src.getInputStream()) {
                        Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            } catch (Exception e) {
                log.warn("Không thể khôi phục tệp biểu mẫu {}: {}", item.maMau(), e.getMessage());
            }
        });
    }

    private void seedSingleTemplate(Path rootPath, BieuMauRepository repo, SeedItem item) {
        try {
            ClassPathResource src = new ClassPathResource(item.classpathSrc());
            if (!src.exists() || repo.existsByMaMau(item.maMau())) return;
            String relPath = TEMPLATE_DIR + "/" + item.tenFile();
            Path target = storageHelper.resolveFilePath(rootPath, relPath);
            if (!Files.exists(target)) {
                try (var in = src.getInputStream()) {
                    Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
                }
            }
            long size = Files.exists(target) ? Files.size(target) : 0L;
            repo.save(new BieuMau(item.maMau(), item.tieuDe(), item.moTa(), item.tenFile(), relPath, size, "QUAN_LY"));
        } catch (Exception e) {
            log.warn("Bỏ qua seed biểu mẫu {}: {}", item.maMau(), e.getMessage());
        }
    }

    public void kiemTraQuyenQuanLy(String authRole) {
        if (!"QUAN_LY".equals(authRole)) {
            throw new SecurityException("Chỉ Cán bộ Quản lý NCKH (Phòng KHCN) mới được quản lý biểu mẫu chuẩn");
        }
    }

    public BieuMauDTO luuBieuMauMoi(Path rootPath, String maMauRaw, String tieuDe, String moTa,
                                    String authRole, String authMaDinhDanh, MultipartFile file,
                                    BieuMauRepository repo) {
        kiemTraQuyenQuanLy(authRole);
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("Vui lòng chọn tệp biểu mẫu để tải lên");
        String cleanTitle = TopicAuthUtils.requireText(tieuDe, "Tiêu đề biểu mẫu không được để trống");
        String originalFilename = storageHelper.validateUploadedFile(file);
        String maMau = chuanHoaMaMau(maMauRaw, cleanTitle);
        if (repo.existsByMaMau(maMau)) {
            throw new IllegalArgumentException("Mã biểu mẫu '" + maMau + "' đã tồn tại");
        }
        String relPath = TEMPLATE_DIR + "/" + UUID.randomUUID() + "_" + originalFilename;
        Path target = saveTemplateDisk(rootPath, relPath, file);
        try {
            String uploader = TopicAuthUtils.isBlank(authMaDinhDanh) ? "QUAN_LY" : authMaDinhDanh.trim();
            BieuMau saved = repo.save(new BieuMau(maMau, cleanTitle, moTa != null ? moTa.trim() : "",
                    originalFilename, relPath, file.getSize(), uploader));
            return toDto(saved);
        } catch (RuntimeException e) {
            storageHelper.deleteFileQuietly(target);
            throw e;
        }
    }

    public FileDownload taiFileBieuMau(Path rootPath, BieuMau bm) {
        try {
            Path path = storageHelper.resolveFilePath(rootPath, bm.getDuongDan());
            Resource resource = new UrlResource(path.toUri());
            if (resource.exists() && resource.isReadable()) return new FileDownload(bm.getTenFile(), resource);
            throw new NoSuchElementException("Tệp biểu mẫu không tồn tại trên máy chủ: " + bm.getTenFile());
        } catch (MalformedURLException e) {
            throw new IllegalArgumentException("Đường dẫn tệp biểu mẫu không hợp lệ", e);
        }
    }

    public void xoaBieuMau(Path rootPath, BieuMau bm, String authRole, BieuMauRepository repo) {
        kiemTraQuyenQuanLy(authRole);
        repo.delete(bm);
        storageHelper.deleteFileQuietly(storageHelper.resolveFilePath(rootPath, bm.getDuongDan()));
    }

    public MediaType resolveMediaType(String filename) {
        String lower = filename != null ? filename.toLowerCase(Locale.ROOT) : "";
        if (lower.endsWith(".pdf")) return MediaType.APPLICATION_PDF;
        if (lower.endsWith(".docx")) return DOCX_TYPE;
        return MediaType.APPLICATION_OCTET_STREAM;
    }

    public BieuMauDTO toDto(BieuMau bm) {
        return new BieuMauDTO(bm.getId(), bm.getMaMau(), bm.getTieuDe(), bm.getMoTa(),
                bm.getTenFile(), bm.getKichThuoc(), bm.getNguoiDang(), bm.getNgayCapNhat());
    }

    private String chuanHoaMaMau(String maMauRaw, String tieuDe) {
        String base = !TopicAuthUtils.isBlank(maMauRaw) ? maMauRaw : tieuDe;
        String slug = TextNormalizer.normalizeVietnamese(base)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        if (slug.isEmpty()) slug = "bieu-mau-" + System.currentTimeMillis();
        return slug.length() > 70 ? slug.substring(0, 70) : slug;
    }

    private Path saveTemplateDisk(Path rootPath, String relPath, MultipartFile file) {
        try (var in = file.getInputStream()) {
            Path target = storageHelper.resolveFilePath(rootPath, relPath);
            Files.createDirectories(target.getParent());
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            return target;
        } catch (IOException e) {
            throw new IllegalStateException("Không thể lưu tệp biểu mẫu lên máy chủ", e);
        }
    }
}
