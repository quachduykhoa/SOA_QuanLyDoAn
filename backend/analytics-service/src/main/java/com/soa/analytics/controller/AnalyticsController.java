package com.soa.analytics.controller;

import com.soa.analytics.dto.AnalyticsDTOs.*;
import com.soa.analytics.service.AnalyticsService;
import com.soa.common.dto.ApiResponse;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/v1/thong-ke")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/detai")
    public ResponseEntity<ApiResponse<ThongKeTrangThaiDTO>> getThongKeTheoTrangThai(
            @RequestParam(required = false) String khoa,
            @RequestParam(required = false) String maDot) {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getThongKeTheoTrangThai(khoa, maDot)));
    }

    @GetMapping("/theo-khoa")
    public ResponseEntity<ApiResponse<List<ThongKeKhoaDTO>>> getThongKeTheoKhoa(
            @RequestParam(required = false) String khoa,
            @RequestParam(required = false) String maDot) {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getThongKeTheoKhoa(khoa, maDot)));
    }

    @GetMapping({"/ket-qua", "/ti-le"})
    public ResponseEntity<ApiResponse<TiLeKetQuaDTO>> getTiLeKetQua(
            @RequestParam(required = false) String khoa,
            @RequestParam(required = false) String maDot) {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getTiLeKetQua(khoa, maDot)));
    }

    @GetMapping({"/tien-do", "/ti-do"})
    public ResponseEntity<ApiResponse<TienDoDeTaiDTO>> getTienDoThucHien(
            @RequestParam(required = false) String khoa,
            @RequestParam(required = false) String maDot) {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getTienDoThucHien(khoa, maDot)));
    }

    @GetMapping("/xuat")
    public ResponseEntity<byte[]> xuatBaoCao(
            @RequestParam(required = false) String khoa,
            @RequestParam(required = false) String maDot) {
        byte[] data = analyticsService.xuatBaoCao(khoa, maDot);
        String safeKhoa = khoa != null ? khoa.replaceAll("[^A-Za-z0-9_\\-]", "") : "";
        String safeDot = maDot != null ? maDot.replaceAll("[^A-Za-z0-9_\\-]", "") : "";
        String filename = "Bao_Cao_Thong_Ke_NCKH"
                + (!safeDot.isEmpty() ? "_" + safeDot : "")
                + (!safeKhoa.isEmpty() ? "_" + safeKhoa : "") + ".csv";
        String disposition = ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build().toString();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(data);
    }
}
