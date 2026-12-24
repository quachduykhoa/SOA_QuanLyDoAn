package com.soa.storage.controller;

import com.soa.common.dto.ApiResponse;
import com.soa.storage.dto.StorageDTOs.*;
import com.soa.storage.service.StorageService;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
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

    private final StorageService storageService;

    public StorageController(StorageService storageService) {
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
        List<String> viewers = (danhSachNguoiXemRaw == null || danhSachNguoiXemRaw.isBlank())
                ? List.of()
                : Arrays.stream(danhSachNguoiXemRaw.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        TaiLieuDTO dto = storageService.uploadFile(maDeTai, loaiTaiLieu, cheDoXem, viewers, authRole, authMaDinhDanh, authUser, file);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Upload tài liệu thành công", dto));
    }

    @GetMapping({"", "/tat-ca"})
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
        TemplateSpec spec = OFFICIAL_TEMPLATES.get(maMau != null ? maMau.trim().toLowerCase() : "");
        if (spec == null) throw new IllegalArgumentException("Không tìm thấy biểu mẫu chuẩn: " + maMau);
        ClassPathResource resource = new ClassPathResource(spec.path());
        if (!resource.exists()) throw new IllegalStateException("Tệp biểu mẫu chuẩn chưa sẵn sàng trên máy chủ: " + spec.filename());
        return buildDownloadResponse(spec.filename(), spec.mediaType(), resource);
    }

    @GetMapping("/{id}/tai-ve")
    public ResponseEntity<Resource> downloadFile(
            @PathVariable Long id,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        FileDownload download = storageService.downloadFile(id, authRole, authMaDinhDanh);
        return buildDownloadResponse(download.fileName(), MediaType.APPLICATION_OCTET_STREAM, download.resource());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteFile(
            @PathVariable Long id,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        storageService.deleteFile(id, authRole, authMaDinhDanh);
        return ResponseEntity.ok(ApiResponse.ok("Xóa tài liệu thành công", null));
    }

    private ResponseEntity<Resource> buildDownloadResponse(String filename, MediaType mediaType, Resource resource) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(mediaType)
                .body(resource);
    }
}
