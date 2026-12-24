package com.soa.analytics.service;

import com.soa.analytics.client.DeTaiClient;
import com.soa.analytics.dto.AnalyticsDTOs.*;
import com.soa.analytics.dto.ApiResponse;
import com.soa.analytics.repository.SoLieuTongHopRepository;
import com.soa.analytics.service.interfaces.IAnalyticsService;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Service
public class AnalyticsService implements IAnalyticsService {

    private static final Logger log = LoggerFactory.getLogger(AnalyticsService.class);

    private final SoLieuTongHopRepository repository;
    private final DeTaiClient deTaiClient;
    private final CircuitBreakerFactory<?, ?> circuitBreakerFactory;

    public AnalyticsService(SoLieuTongHopRepository repository, DeTaiClient deTaiClient) {
        this(repository, deTaiClient, null);
    }

    @Autowired
    public AnalyticsService(SoLieuTongHopRepository repository,
                            DeTaiClient deTaiClient,
                            @Autowired(required = false) CircuitBreakerFactory<?, ?> circuitBreakerFactory) {
        this.repository = repository;
        this.deTaiClient = deTaiClient;
        this.circuitBreakerFactory = circuitBreakerFactory;
    }

    private List<DeTaiClientDTO> fetchTopicsByKhoa(String khoa) {
        List<DeTaiClientDTO> all = circuitBreakerFactory != null
                ? circuitBreakerFactory.create("detaiService").run(this::callDeTaiService, this::fallbackTopics)
                : callDeTaiServiceSafe();
        if (khoa == null || khoa.isBlank()) {
            return all;
        }
        String target = khoa.trim().toUpperCase(Locale.ROOT);
        return all.stream()
                .filter(dt -> dt.getMaKhoa() != null && target.equalsIgnoreCase(dt.getMaKhoa().trim()))
                .toList();
    }

    private List<DeTaiClientDTO> callDeTaiService() {
        ApiResponse<List<DeTaiClientDTO>> response = deTaiClient.getAllDeTai();
        return (response != null && response.getData() != null) ? response.getData() : Collections.emptyList();
    }

    private List<DeTaiClientDTO> callDeTaiServiceSafe() {
        try {
            return callDeTaiService();
        } catch (Exception e) {
            return fallbackTopics(e);
        }
    }

    private List<DeTaiClientDTO> fallbackTopics(Throwable e) {
        log.warn("Circuit Breaker fallback — không thể kết nối detai-service: {}", e.getMessage());
        return Collections.emptyList();
    }

    @Override
    @Cacheable(value = "thongKeTrangThai", key = "#khoa != null && !#khoa.isBlank() ? #khoa.trim().toUpperCase() : 'ALL'", unless = "#result == null || #result.tongSoDeTai == 0")
    public ThongKeTrangThaiDTO getThongKeTheoTrangThai(String khoa) {
        List<DeTaiClientDTO> list = fetchTopicsByKhoa(khoa);

        Map<String, Integer> phanBo = new LinkedHashMap<>();
        phanBo.put("CHO_DUYET", 0);
        phanBo.put("DA_DUYET", 0);
        phanBo.put("DANG_THUC_HIEN", 0);
        phanBo.put("CHO_NGHIEM_THU", 0);
        phanBo.put("DA_NGHIEM_THU", 0);
        phanBo.put("TU_CHOI", 0);
        phanBo.put("DA_HUY", 0);

        for (DeTaiClientDTO dt : list) {
            String status = dt.getTrangThai() != null ? dt.getTrangThai() : "CHO_DUYET";
            phanBo.put(status, phanBo.getOrDefault(status, 0) + 1);
        }

        return new ThongKeTrangThaiDTO(
                list.size(),
                phanBo.get("CHO_DUYET"),
                phanBo.get("DA_DUYET"),
                phanBo.get("DANG_THUC_HIEN"),
                phanBo.get("CHO_NGHIEM_THU"),
                phanBo.get("DA_NGHIEM_THU"),
                phanBo.get("DA_HUY"),
                phanBo
        );
    }

    private static class KhoaStats {
        int tongSo;
        int choDuyet;
        int dangThucHien;
        int choNghiemThu;
        int daNghiemThu;
        int huyTuChoi;

        void add(String status) {
            tongSo++;
            switch (status) {
                case "CHO_DUYET" -> choDuyet++;
                case "DA_DUYET", "DANG_THUC_HIEN" -> dangThucHien++;
                case "CHO_NGHIEM_THU" -> choNghiemThu++;
                case "DA_NGHIEM_THU" -> daNghiemThu++;
                case "TU_CHOI", "DA_HUY", "CHO_HUY" -> huyTuChoi++;
                default -> dangThucHien++;
            }
        }

        Map<String, Object> toMap(String maKhoa) {
            double tyLe = tongSo > 0 ? Math.round(((double) daNghiemThu / tongSo) * 1000.0) / 10.0 : 0.0;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("maKhoa", maKhoa);
            m.put("tongSo", tongSo);
            m.put("choDuyet", choDuyet);
            m.put("dangThucHien", dangThucHien);
            m.put("choNghiemThu", choNghiemThu);
            m.put("daNghiemThu", daNghiemThu);
            m.put("huyTuChoi", huyTuChoi);
            m.put("tyLeDat", tyLe);
            return m;
        }
    }

    @Override
    @Cacheable(value = "thongKeTheoKhoa", key = "#khoa != null && !#khoa.isBlank() ? #khoa.trim().toUpperCase() : 'ALL'", unless = "#result == null || #result.isEmpty()")
    public List<Map<String, Object>> getThongKeTheoKhoa(String khoa) {
        List<DeTaiClientDTO> list = fetchTopicsByKhoa(khoa);
        Map<String, KhoaStats> agg = new LinkedHashMap<>();
        for (DeTaiClientDTO dt : list) {
            String k = (dt.getMaKhoa() != null && !dt.getMaKhoa().isBlank()) ? dt.getMaKhoa().trim().toUpperCase(Locale.ROOT) : "KHAC";
            String st = dt.getTrangThai() != null ? dt.getTrangThai() : "CHO_DUYET";
            agg.computeIfAbsent(k, x -> new KhoaStats()).add(st);
        }
        return agg.entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue().tongSo, a.getValue().tongSo))
                .map(e -> e.getValue().toMap(e.getKey()))
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
    }

    @Override
    public TiLeKetQuaDTO getTiLeKetQua(String khoa) {
        List<DeTaiClientDTO> list = fetchTopicsByKhoa(khoa);
        String label = (khoa != null && !khoa.isBlank()) ? "Khoa " + khoa.trim().toUpperCase(Locale.ROOT) : "Toàn trường QNU";
        if (!list.isEmpty()) {
            int total = list.size();
            int dat = (int) list.stream().filter(d -> "DA_NGHIEM_THU".equals(d.getTrangThai())).count();
            int khongDat = (int) list.stream().filter(d -> "DA_HUY".equals(d.getTrangThai()) || "TU_CHOI".equals(d.getTrangThai())).count();
            double tyLe = Math.round(((double) dat / total) * 1000.0) / 10.0;
            return new TiLeKetQuaDTO(label, total, dat, khongDat, tyLe);
        }
        if (khoa != null && !khoa.isBlank()) {
            return new TiLeKetQuaDTO(label, 0, 0, 0, 0.0);
        }

        return repository.findTopByOrderByNgayTongHopDesc()
                .map(sl -> {
                    int total = sl.getTongSoDeTai() != null ? sl.getTongSoDeTai() : 0;
                    int dat = sl.getSoDeTaiDat() != null ? sl.getSoDeTaiDat() : 0;
                    int khongDat = sl.getSoDeTaiKhongDat() != null ? sl.getSoDeTaiKhongDat() : 0;
                    double tyLe = total > 0 ? Math.round(((double) dat / total) * 1000.0) / 10.0 : 0.0;
                    return new TiLeKetQuaDTO(sl.getKyBaoCao(), total, dat, khongDat, tyLe);
                })
                .orElseGet(() -> new TiLeKetQuaDTO(label, 0, 0, 0, 0.0));
    }

    @Override
    public TienDoDeTaiDTO getTienDoThucHien(String khoa) {
        List<DeTaiClientDTO> list = fetchTopicsByKhoa(khoa);
        int dungTienDo = 0;
        int chamTienDo = 0;
        int daHoanThanh = 0;

        for (DeTaiClientDTO dt : list) {
            String status = dt.getTrangThai();
            if ("DA_NGHIEM_THU".equals(status)) {
                daHoanThanh++;
            } else if ("DA_HUY".equals(status) || "TU_CHOI".equals(status)) {
                chamTienDo++;
            } else {
                dungTienDo++;
            }
        }
        return new TienDoDeTaiDTO(dungTienDo, chamTienDo, daHoanThanh);
    }

    String escapeCsv(String value) {
        if (value == null || value.isEmpty()) return "";
        char rawFirst = value.charAt(0);
        String trimmed = value.trim();
        char first = trimmed.isEmpty() ? rawFirst : trimmed.charAt(0);
        if (rawFirst == '\t' || rawFirst == '\r'
                || first == '=' || first == '+' || first == '-' || first == '@') {
            return "'" + value;
        }
        return value;
    }

    @Override
    public byte[] xuatBaoCao(String khoa) {
        List<DeTaiClientDTO> list = fetchTopicsByKhoa(khoa);
        StringWriter writer = new StringWriter();
        writer.write('\uFEFF');
        CSVFormat format = CSVFormat.EXCEL.builder()
                .setHeader("STT", "Mã Đề Tài", "Khoa", "Tên Đề Tài", "Lĩnh Vực", "Mã SV Chủ Nhiệm", "GVHD", "Kinh Phí Dự Kiến", "Trạng Thái")
                .build();
        try (CSVPrinter printer = new CSVPrinter(writer, format)) {
            int stt = 1;
            for (DeTaiClientDTO dt : list) {
                printer.printRecord(
                        stt++,
                        escapeCsv(dt.getMaDeTai()),
                        escapeCsv(dt.getMaKhoa()),
                        escapeCsv(dt.getTenDeTai()),
                        escapeCsv(dt.getLinhVuc()),
                        escapeCsv(dt.getMaSvChuNhiem()),
                        escapeCsv(dt.getTenGvhd()),
                        dt.getKinhPhiDuKien() != null ? dt.getKinhPhiDuKien().longValue() : 0,
                        escapeCsv(dt.getTrangThai())
                );
            }
        } catch (IOException e) {
            throw new IllegalStateException("Không thể xuất báo cáo CSV", e);
        }
        return writer.toString().getBytes(StandardCharsets.UTF_8);
    }
}
