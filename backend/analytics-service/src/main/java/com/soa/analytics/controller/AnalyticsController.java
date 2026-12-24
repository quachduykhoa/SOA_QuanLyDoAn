package com.soa.analytics.controller;

import com.soa.analytics.dto.ApiResponse;
import com.soa.analytics.dto.AnalyticsDTOs.*;
import com.soa.analytics.service.interfaces.IAnalyticsService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/thong-ke")
public class AnalyticsController {

    private final IAnalyticsService analyticsService;

    public AnalyticsController(IAnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/detai")
    public ResponseEntity<ApiResponse<ThongKeTrangThaiDTO>> getThongKeTheoTrangThai(
            @RequestParam(required = false) String khoa) {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getThongKeTheoTrangThai(khoa)));
    }

    @GetMapping("/theo-khoa")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getThongKeTheoKhoa(
            @RequestParam(required = false) String khoa) {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getThongKeTheoKhoa(khoa)));
    }

    @GetMapping("/ket-qua")
    public ResponseEntity<ApiResponse<TiLeKetQuaDTO>> getTiLeKetQua(
            @RequestParam(required = false) String khoa) {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getTiLeKetQua(khoa)));
    }

    @GetMapping("/ti-le")
    public ResponseEntity<ApiResponse<TiLeKetQuaDTO>> getTiLeAlias(
            @RequestParam(required = false) String khoa) {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getTiLeKetQua(khoa)));
    }

    @GetMapping("/ti-do")
    public ResponseEntity<ApiResponse<TienDoDeTaiDTO>> getTienDoThucHien(
            @RequestParam(required = false) String khoa) {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getTienDoThucHien(khoa)));
    }

    @GetMapping("/xuat")
    public ResponseEntity<byte[]> xuatBaoCao(
            @RequestParam(defaultValue = "excel") String dinhDang,
            @RequestParam(required = false) String khoa) {
        byte[] data = analyticsService.xuatBaoCao(khoa);
        String safeKhoa = khoa != null ? khoa.replaceAll("[^A-Za-z0-9_\\-]", "") : "";
        String filename = "Bao_Cao_Thong_Ke_NCKH" + (!safeKhoa.isEmpty() ? "_" + safeKhoa : "") + ".csv";
        String disposition = ContentDisposition.attachment()
                .filename(filename, StandardCharsets.UTF_8)
                .build()
                .toString();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(data);
    }
}
