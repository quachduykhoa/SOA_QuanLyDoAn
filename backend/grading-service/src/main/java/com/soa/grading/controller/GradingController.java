package com.soa.grading.controller;

import com.soa.grading.dto.ApiResponse;
import com.soa.grading.dto.GradingDTOs.*;
import com.soa.grading.service.interfaces.IGradingService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

@RestController
@RequestMapping("/api/v1/diem")
public class GradingController {

    private final IGradingService gradingService;

    public GradingController(IGradingService gradingService) {
        this.gradingService = gradingService;
    }

    private String decodeAuthName(String b64, String raw) {
        if (b64 != null && !b64.isBlank()) {
            try {
                return new String(Base64.getDecoder().decode(b64.trim()), StandardCharsets.UTF_8);
            } catch (IllegalArgumentException ignored) {}
        }
        if (raw != null && raw.contains("%")) {
            try {
                return URLDecoder.decode(raw, StandardCharsets.UTF_8);
            } catch (IllegalArgumentException ignored) {}
        }
        return raw;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<DiemDTO>> nhapDiem(
            @RequestBody NhapDiemRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh,
            @RequestHeader(value = "X-Auth-Name", required = false) String authName,
            @RequestHeader(value = "X-Auth-Name-B64", required = false) String authNameB64) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Nhập điểm thành công",
                        gradingService.nhapDiem(req, authRole, authMaDinhDanh, decodeAuthName(authNameB64, authName))));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<DiemDTO>> suaDiem(
            @PathVariable Long id,
            @RequestBody NhapDiemRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.ok(ApiResponse.ok("Cập nhật điểm thành công", gradingService.suaDiem(id, req, authRole, authMaDinhDanh)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> xoaDiem(
            @PathVariable Long id,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        gradingService.xoaDiem(id, authRole, authMaDinhDanh);
        return ResponseEntity.ok(ApiResponse.ok("Xóa phiếu điểm thành công", null));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<DiemDTO>>> getDiemByDeTai(@RequestParam String maDeTai) {
        return ResponseEntity.ok(ApiResponse.ok(gradingService.getDiemByDeTai(maDeTai)));
    }

    @GetMapping("/trung-binh/{maDeTai}")
    public ResponseEntity<ApiResponse<DiemTrungBinhDTO>> getDiemTrungBinh(
            @PathVariable String maDeTai,
            @RequestParam(required = false) String loaiDiem) {
        return ResponseEntity.ok(ApiResponse.ok(gradingService.tinhDiemTrungBinh(maDeTai, loaiDiem)));
    }
}
