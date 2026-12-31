package com.soa.storage.controller;

import com.soa.common.dto.ApiResponse;
import com.soa.storage.dto.StorageDTOs.*;
import com.soa.storage.service.BieuMauService;
import com.soa.storage.service.StorageService;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/api/v1/tai-lieu")
public class StorageController {

    private final StorageService storageService;
    private final BieuMauService bieuMauService;

    public StorageController(StorageService storageService, BieuMauService bieuMauService) {
        this.storageService = storageService;
        this.bieuMauService = bieuMauService;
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

    @GetMapping("/bieu-mau")
    public ResponseEntity<ApiResponse<List<BieuMauDTO>>> getAllTemplates() {
        return ResponseEntity.ok(ApiResponse.ok(bieuMauService.getAllBieuMau()));
    }

    @PostMapping("/bieu-mau")
    public ResponseEntity<ApiResponse<BieuMauDTO>> uploadTemplate(
            @RequestParam(value = "maMau", required = false) String maMau,
            @RequestParam("tieuDe") String tieuDe,
            @RequestParam(value = "moTa", required = false) String moTa,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh,
            @RequestParam("file") MultipartFile file) {
        BieuMauDTO dto = bieuMauService.uploadBieuMau(maMau, tieuDe, moTa, authRole, authMaDinhDanh, file);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Đăng biểu mẫu chuẩn thành công", dto));
    }

    @GetMapping("/bieu-mau/{maMau}")
    public ResponseEntity<Resource> downloadTemplate(@PathVariable String maMau) {
        FileDownload download = bieuMauService.downloadBieuMau(maMau);
        return buildDownloadResponse(download.fileName(), bieuMauService.resolveMediaType(download.fileName()), download.resource());
    }

    @DeleteMapping("/bieu-mau/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteTemplate(
            @PathVariable Long id,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole) {
        bieuMauService.deleteBieuMau(id, authRole);
        return ResponseEntity.ok(ApiResponse.ok("Đã xóa biểu mẫu chuẩn", null));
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
