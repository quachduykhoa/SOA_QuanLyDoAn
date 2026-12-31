package com.soa.analytics.service;

import com.soa.analytics.client.DeTaiClient;
import com.soa.analytics.dto.AnalyticsDTOs.*;
import com.soa.analytics.helper.AnalyticsHelper;
import com.soa.analytics.repository.SoLieuTongHopRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AnalyticsService {

    private static final String SCOPE_CACHE_KEY =
            "(#khoa != null && !#khoa.isBlank() ? #khoa.trim().toUpperCase() : 'ALL') + '_' + "
                    + "(#maDot != null && !#maDot.isBlank() ? #maDot.trim().toUpperCase() : 'ALL')";

    private final SoLieuTongHopRepository repository;
    private final AnalyticsHelper analyticsHelper;

    @Autowired
    public AnalyticsService(SoLieuTongHopRepository repository, AnalyticsHelper analyticsHelper) {
        this.repository = repository;
        this.analyticsHelper = analyticsHelper;
    }

    public AnalyticsService(SoLieuTongHopRepository repository,
                            DeTaiClient deTaiClient,
                            CircuitBreakerFactory<?, ?> circuitBreakerFactory) {
        this(repository, new AnalyticsHelper(deTaiClient, circuitBreakerFactory));
    }

    String escapeCsv(String value) {
        return analyticsHelper.escapeCsv(value);
    }

    public ThongKeTrangThaiDTO getThongKeTheoTrangThai(String khoa) {
        return getThongKeTheoTrangThai(khoa, null);
    }

    @Cacheable(value = "thongKeTrangThai", key = SCOPE_CACHE_KEY, unless = "#result == null || #result.tongSoDeTai == 0")
    public ThongKeTrangThaiDTO getThongKeTheoTrangThai(String khoa, String maDot) {
        return analyticsHelper.countByStatus(analyticsHelper.fetchTopicsByFilter(khoa, maDot));
    }

    @Cacheable(value = "thongKeTheoKhoa", key = SCOPE_CACHE_KEY, unless = "#result == null || #result.isEmpty()")
    public List<ThongKeKhoaDTO> getThongKeTheoKhoa(String khoa, String maDot) {
        return analyticsHelper.aggregateByFaculty(analyticsHelper.fetchTopicsByFilter(khoa, maDot));
    }

    @Cacheable(value = "tiLeKetQua", key = SCOPE_CACHE_KEY, unless = "#result == null || #result.tongSo == 0")
    public TiLeKetQuaDTO getTiLeKetQua(String khoa, String maDot) {
        List<DeTaiClientDTO> list = analyticsHelper.fetchTopicsByFilter(khoa, maDot);
        String label = analyticsHelper.resolveScopeLabel(khoa, maDot);
        return analyticsHelper.computePassRate(label, list);
    }

    public TienDoDeTaiDTO getTienDoThucHien(String khoa, String maDot) {
        return analyticsHelper.computeProgressSummary(analyticsHelper.fetchTopicsByFilter(khoa, maDot));
    }

    public byte[] xuatBaoCao(String khoa) {
        return xuatBaoCao(khoa, null);
    }

    public byte[] xuatBaoCao(String khoa, String maDot) {
        return analyticsHelper.writeTopicsCsv(analyticsHelper.fetchTopicsByFilter(khoa, maDot));
    }
}
