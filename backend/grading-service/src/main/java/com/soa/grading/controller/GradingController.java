package com.soa.grading.controller;

import com.soa.common.dto.ApiResponse;
import com.soa.common.util.AuthHeaderUtils;
import com.soa.grading.dto.GradingDTOs.*;
import com.soa.grading.service.GradingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/diem")
public class GradingController {

    private final GradingService gradingService;

    public GradingController(GradingService gradingService) {
        this.gradingService = gradingService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<DiemDTO>> nhapDiem(
            @Valid @RequestBody NhapDiemRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh,
            @RequestHeader(value = "X-Auth-Name", required = false) String authName,
            @RequestHeader(value = "X-Auth-Name-B64", required = false) String authNameB64) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Nhập điểm thành công",
                        gradingService.nhapDiem(req, authRole, authMaDinhDanh, AuthHeaderUtils.decodeAuthName(authNameB64, authName))));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<DiemDTO>> suaDiem(
            @PathVariable Long id,
            @Valid @RequestBody NhapDiemRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.ok(ApiResponse.ok("Cập nhật điểm thành công",
                gradingService.suaDiem(id, req, authRole, authMaDinhDanh)));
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

    @GetMapping("/cua-toi")
    public ResponseEntity<ApiResponse<List<DiemDTO>>> getDiemCuaToi(
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.ok(ApiResponse.ok(gradingService.getDiemCuaToi(authRole, authMaDinhDanh)));
    }

    @GetMapping("/trung-binh/{maDeTai}")
    public ResponseEntity<ApiResponse<DiemTrungBinhDTO>> getDiemTrungBinh(
            @PathVariable String maDeTai,
            @RequestParam(required = false) String loaiDiem) {
        return ResponseEntity.ok(ApiResponse.ok(gradingService.tinhDiemTrungBinh(maDeTai, loaiDiem)));
    }
}
