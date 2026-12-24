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
}
