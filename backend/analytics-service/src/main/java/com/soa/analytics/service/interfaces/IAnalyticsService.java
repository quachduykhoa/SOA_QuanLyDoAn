package com.soa.analytics.service.interfaces;

import com.soa.analytics.dto.AnalyticsDTOs.*;

import java.util.List;
import java.util.Map;

public interface IAnalyticsService {
    ThongKeTrangThaiDTO getThongKeTheoTrangThai(String khoa);
    List<Map<String, Object>> getThongKeTheoKhoa(String khoa);
    TienDoDeTaiDTO getTienDoThucHien(String khoa);
    TiLeKetQuaDTO getTiLeKetQua(String khoa);
    byte[] xuatBaoCao(String khoa);
}
