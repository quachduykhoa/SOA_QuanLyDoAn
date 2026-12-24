package com.soa.storage.controller;

import com.soa.storage.dto.ApiResponse;
import com.soa.storage.dto.StorageDTOs.CapNhatQuyenXemRequest;
import com.soa.storage.dto.StorageDTOs.HoSoDeTaiStatusDTO;
import com.soa.storage.dto.StorageDTOs.TaiLieuDTO;
import com.soa.storage.service.interfaces.IStorageService;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/tai-lieu")
public class StorageController {

    private static final MediaType DOCX_TYPE =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");

    private record TemplateSpec(String path, String filename, MediaType mediaType) {}

    private static final Map<String, TemplateSpec> OFFICIAL_TEMPLATES = Map.of(
            "quy-che-nckh", new TemplateSpec("templates/quy-che-nckh.pdf", "Quy_Che_Quan_Ly_NCKH_QNU_845.pdf", MediaType.APPLICATION_PDF),
            "mau-01-thuyet-minh", new TemplateSpec("templates/mau-01-thuyet-minh.docx", "Mau_T03a_Thuyet_Minh_De_Tai_NCKH_QNU.docx", DOCX_TYPE),
            "mau-02-phieu-de-xuat", new TemplateSpec("templates/mau-02-phieu-de-xuat.docx", "Mau_T01_Phieu_De_Xuat_De_Tai_NCKH_QNU.docx", DOCX_TYPE),
            "mau-03-bao-cao-tong-ket", new TemplateSpec("templates/mau-03-bao-cao-tong-ket.docx", "Mau_T12_Huong_Dan_Bao_Cao_Tong_Ket_NCKH_QNU.docx", DOCX_TYPE),
            "mau-04-phieu-danh-gia", new TemplateSpec("templates/mau-04-phieu-danh-gia.docx", "Mau_T05_Phieu_Danh_Gia_Thuyet_Minh_NCKH_QNU.docx", DOCX_TYPE)
    );

    private final IStorageService storageService;

    public StorageController(IStorageService storageService) {
        this.storageService = storageService;
    }

    @PostMapping("/upload")
    public ResponseEntity<ApiResponse<TaiLieuDTO>> uploadFile(
            @RequestParam("maDeTai") String maDeTai,
            @RequestParam(value = "loaiTaiLieu", required = false) String loaiTaiLieu,
            @RequestParam(value = "cheDoXem", required = false, defaultValue = "CHI_MINH_TOI") String cheDoXem,
            @RequestParam(value = "danhSachNguoiXem", required = false) String danhSachNguoiXemRaw,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh,
            @RequestHeader(value = "X-Auth-User", required = false) String authUser,
            @RequestParam("file") MultipartFile file) {
        TaiLieuDTO dto = storageService.uploadFile(maDeTai, loaiTaiLieu, cheDoXem,
                parseCommaSeparated(danhSachNguoiXemRaw), authRole, authMaDinhDanh, authUser, file);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Upload tài liệu thành công", dto));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<TaiLieuDTO>>> getTaiLieu(
            @RequestParam(required = false) String maDeTai,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String loaiTaiLieu,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        if ((maDeTai == null || maDeTai.isBlank()) || (q != null && !q.isBlank()) || (loaiTaiLieu != null && !loaiTaiLieu.isBlank())) {
            return ResponseEntity.ok(ApiResponse.ok(storageService.getAllTaiLieu(q, loaiTaiLieu, maDeTai, authRole, authMaDinhDanh)));
        }
        return ResponseEntity.ok(ApiResponse.ok(storageService.getTaiLieuByDeTai(maDeTai, authRole, authMaDinhDanh)));
    }

    @GetMapping("/tat-ca")
    public ResponseEntity<ApiResponse<List<TaiLieuDTO>>> getAllTaiLieu(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String loaiTaiLieu,
            @RequestParam(required = false) String maDeTai,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.ok(ApiResponse.ok(storageService.getAllTaiLieu(q, loaiTaiLieu, maDeTai, authRole, authMaDinhDanh)));
    }

    @GetMapping("/quyen-upload")
    public ResponseEntity<ApiResponse<Boolean>> checkUploadPermission(
            @RequestParam String maDeTai,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.ok(ApiResponse.ok(storageService.checkUploadPermission(maDeTai, authRole, authMaDinhDanh)));
    }

    @GetMapping("/trang-thai-ho-so/{maDeTai}")
    public ResponseEntity<ApiResponse<HoSoDeTaiStatusDTO>> getHoSoStatus(@PathVariable String maDeTai) {
        return ResponseEntity.ok(ApiResponse.ok(storageService.getHoSoStatus(maDeTai)));
    }

    @PutMapping("/{id}/che-do-xem")
    public ResponseEntity<ApiResponse<TaiLieuDTO>> updateVisibility(
            @PathVariable Long id,
            @RequestBody CapNhatQuyenXemRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.ok(ApiResponse.ok("Cập nhật chế độ xem thành công",
                storageService.updateVisibility(id, req, authRole, authMaDinhDanh)));
    }

    @GetMapping("/bieu-mau/{maMau}")
    public ResponseEntity<Resource> downloadTemplate(@PathVariable String maMau) {
        String key = maMau != null ? maMau.trim().toLowerCase() : "";
        TemplateSpec spec = OFFICIAL_TEMPLATES.get(key);
        if (spec == null) {
            throw new IllegalArgumentException("Không tìm thấy biểu mẫu chuẩn: " + maMau);
        }
        ClassPathResource resource = new ClassPathResource(spec.path());
        if (!resource.exists()) {
            throw new IllegalStateException("Tệp biểu mẫu chuẩn chưa sẵn sàng trên máy chủ: " + spec.filename());
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(spec.filename(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(spec.mediaType())
                .body(resource);
    }

    @GetMapping("/{id}/tai-ve")
    public ResponseEntity<Resource> downloadFile(
            @PathVariable Long id,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        IStorageService.FileDownload download = storageService.downloadFile(id, authRole, authMaDinhDanh);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(download.fileName(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(download.resource());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteFile(
            @PathVariable Long id,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        storageService.deleteFile(id, authRole, authMaDinhDanh);
        return ResponseEntity.ok(ApiResponse.ok("Xóa tài liệu thành công", null));
    }

    private List<String> parseCommaSeparated(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        return Arrays.stream(raw.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }
}
