package com.soa.analytics.service;

import com.soa.analytics.client.DeTaiClient;
import com.soa.analytics.dto.AnalyticsDTOs.*;
import com.soa.analytics.helper.AnalyticsHelper;
import com.soa.analytics.repository.SoLieuTongHopRepository;
import com.soa.common.util.TopicAuthUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AnalyticsService {

    private final SoLieuTongHopRepository repository;
    private final AnalyticsHelper helper;

    @Autowired
    public AnalyticsService(SoLieuTongHopRepository repository, AnalyticsHelper helper) {
        this.repository = repository;
        this.helper = helper;
    }

    public AnalyticsService(SoLieuTongHopRepository repository,
                            DeTaiClient deTaiClient,
                            CircuitBreakerFactory<?, ?> circuitBreakerFactory) {
        this(repository, new AnalyticsHelper(deTaiClient, circuitBreakerFactory));
    }

    String escapeCsv(String value) {
        return helper.escapeCsv(value);
    }

    @Cacheable(value = "thongKeTrangThai", key = "#khoa != null && !#khoa.isBlank() ? #khoa.trim().toUpperCase() : 'ALL'", unless = "#result == null || #result.tongSoDeTai == 0")
    public ThongKeTrangThaiDTO getThongKeTheoTrangThai(String khoa) {
        return helper.countByStatus(helper.fetchTopicsByFaculty(khoa));
    }

    @Cacheable(value = "thongKeTheoKhoa", key = "#khoa != null && !#khoa.isBlank() ? #khoa.trim().toUpperCase() : 'ALL'", unless = "#result == null || #result.isEmpty()")
    public List<ThongKeKhoaDTO> getThongKeTheoKhoa(String khoa) {
        return helper.aggregateByFaculty(helper.fetchTopicsByFaculty(khoa));
    }

    public TiLeKetQuaDTO getTiLeKetQua(String khoa) {
        List<DeTaiClientDTO> list = helper.fetchTopicsByFaculty(khoa);
        String label = helper.resolveFacultyLabel(khoa);
        if (!list.isEmpty()) return helper.computePassRate(label, list);
        if (!TopicAuthUtils.isBlank(khoa)) return new TiLeKetQuaDTO(label, 0, 0, 0, 0.0);
        return repository.findTopByOrderByNgayTongHopDesc()
                .map(helper::chuyenTyLeTuBanLuu)
                .orElseGet(() -> new TiLeKetQuaDTO(label, 0, 0, 0, 0.0));
    }

    public TienDoDeTaiDTO getTienDoThucHien(String khoa) {
        return helper.computeProgressSummary(helper.fetchTopicsByFaculty(khoa));
    }

    public byte[] xuatBaoCao(String khoa) {
        return helper.writeTopicsCsv(helper.fetchTopicsByFaculty(khoa));
    }
}
