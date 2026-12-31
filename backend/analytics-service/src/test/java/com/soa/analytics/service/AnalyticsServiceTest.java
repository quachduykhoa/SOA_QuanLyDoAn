package com.soa.analytics.service;

import com.soa.analytics.client.DeTaiClient;
import com.soa.analytics.dto.AnalyticsDTOs.*;
import com.soa.analytics.repository.SoLieuTongHopRepository;
import com.soa.common.dto.ApiResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    @Mock private SoLieuTongHopRepository repository;
    @Mock private DeTaiClient deTaiClient;

    @InjectMocks
    private AnalyticsService analyticsService;

    @Test
    void getThongKeTheoTrangThaiCountsTopicsCorrectly() {
        DeTaiClientDTO d1 = new DeTaiClientDTO(null, null, null, null, null, null, null, null, "DA_NGHIEM_THU");
        DeTaiClientDTO d2 = new DeTaiClientDTO(null, null, null, null, null, null, null, null, "DANG_THUC_HIEN");
        when(deTaiClient.getAllDeTai()).thenReturn(ApiResponse.ok(List.of(d1, d2)));

        ThongKeTrangThaiDTO stats = analyticsService.getThongKeTheoTrangThai(null);
        assertEquals(2, stats.getTongSoDeTai());
        assertEquals(1, stats.getDaNghiemThu());
        assertEquals(1, stats.getDangThucHien());
    }

    @Test
    void getThongKeTheoTrangThaiFallsBackGracefullyWhenFeignFails() {
        when(deTaiClient.getAllDeTai()).thenThrow(new RuntimeException("Connection refused"));
        ThongKeTrangThaiDTO stats = analyticsService.getThongKeTheoTrangThai(null);
        assertEquals(0, stats.getTongSoDeTai());
    }

    @Test
    void khoaFilterAndCsvFormulaInjectionProtectionWork() {
        DeTaiClientDTO cntt = new DeTaiClientDTO("DT01", "=CMD|' /C calc'!A0", "+AI", 15000000.0, null, null, null, "CNTT", "DA_NGHIEM_THU");
        DeTaiClientDTO toan = new DeTaiClientDTO("DT02", "Toán ứng dụng", null, null, null, null, null, "TOAN", "DANG_THUC_HIEN");
        when(deTaiClient.getAllDeTai()).thenReturn(ApiResponse.ok(List.of(cntt, toan)));

        ThongKeTrangThaiDTO cnttStats = analyticsService.getThongKeTheoTrangThai("CNTT");
        assertEquals(1, cnttStats.getTongSoDeTai());
        assertEquals(1, cnttStats.getDaNghiemThu());

        String csv = new String(analyticsService.xuatBaoCao("CNTT"), StandardCharsets.UTF_8);
        assertTrue(csv.contains("'=CMD"));
        assertTrue(csv.contains("'+AI"));
        assertFalse(csv.contains("DT02"));
    }

    @Test
    void dotFilterAndConsistentCountingAcrossAllSummariesWork() {
        DeTaiClientDTO d1 = new DeTaiClientDTO("DT01", "A", "AI", 10.0, "SV1", "GV1", "Thầy A", "CNTT", "DA_NGHIEM_THU", "DOT2026");
        DeTaiClientDTO d2 = new DeTaiClientDTO("DT02", "B", "AI", 10.0, "SV2", "GV1", "Thầy A", "CNTT", "CHO_HUY", "DOT2026");
        DeTaiClientDTO d3 = new DeTaiClientDTO("DT03", "C", "AI", 10.0, "SV3", "GV1", "Thầy A", "CNTT", "TU_CHOI", "DOT2025");
        when(deTaiClient.getAllDeTai()).thenReturn(ApiResponse.ok(List.of(d1, d2, d3)));

        ThongKeTrangThaiDTO kpi = analyticsService.getThongKeTheoTrangThai("CNTT", "DOT2026");
        TiLeKetQuaDTO rate = analyticsService.getTiLeKetQua("CNTT", "DOT2026");
        List<ThongKeKhoaDTO> byKhoa = analyticsService.getThongKeTheoKhoa("CNTT", "DOT2026");
        TienDoDeTaiDTO progress = analyticsService.getTienDoThucHien("CNTT", "DOT2026");

        assertEquals(2, kpi.getTongSoDeTai());
        assertEquals(1, kpi.getChoHuy());
        assertEquals(2, rate.tongSo());
        assertEquals(1, rate.soLuongKhongDat());
        assertEquals(1, byKhoa.get(0).huyTuChoi());
        assertEquals(50.0, rate.tyLeDatPhanTram());
        assertEquals(50.0, byKhoa.get(0).tyLeDat());
        assertEquals(1, progress.getDaHoanThanh());
        assertEquals(1, progress.getChamTienDo());
    }
}
