package com.soa.analytics.service;

import com.soa.analytics.client.DeTaiClient;
import com.soa.analytics.dto.AnalyticsDTOs.*;
import com.soa.analytics.repository.SoLieuTongHopRepository;
import com.soa.common.dto.ApiResponse;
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
import java.util.stream.Collectors;

@Service
public class AnalyticsService {

    private static final Logger log = LoggerFactory.getLogger(AnalyticsService.class);

    private final SoLieuTongHopRepository repository;
    private final DeTaiClient deTaiClient;
    private final CircuitBreakerFactory<?, ?> circuitBreakerFactory;

    @Autowired
    public AnalyticsService(SoLieuTongHopRepository repository,
                            DeTaiClient deTaiClient,
                            @Autowired(required = false) CircuitBreakerFactory<?, ?> circuitBreakerFactory) {
        this.repository = repository;
        this.deTaiClient = deTaiClient;
        this.circuitBreakerFactory = circuitBreakerFactory;
    }

    private List<DeTaiClientDTO> fetchTopics(String khoa) {
        List<DeTaiClientDTO> all;
        if (circuitBreakerFactory != null) {
            all = circuitBreakerFactory.create("detaiService").run(
                    () -> {
                        ApiResponse<List<DeTaiClientDTO>> res = deTaiClient.getAllDeTai();
                        return (res != null && res.data() != null) ? res.data() : List.of();
                    },
                    e -> {
                        log.warn("Circuit Breaker fallback — không thể kết nối detai-service: {}", e.getMessage());
                        return List.of();
                    });
        } else {
            try {
                ApiResponse<List<DeTaiClientDTO>> res = deTaiClient.getAllDeTai();
                all = (res != null && res.data() != null) ? res.data() : List.of();
            } catch (Exception e) {
                log.warn("Không thể kết nối detai-service: {}", e.getMessage());
                all = List.of();
            }
        }
        if (khoa == null || khoa.isBlank()) return all;
        String target = khoa.trim();
        return all.stream()
                .filter(dt -> dt.maKhoa() != null && target.equalsIgnoreCase(dt.maKhoa().trim()))
                .toList();
    }

    @Cacheable(value = "thongKeTrangThai", key = "#khoa != null && !#khoa.isBlank() ? #khoa.trim().toUpperCase() : 'ALL'", unless = "#result == null || #result.tongSoDeTai == 0")
    public ThongKeTrangThaiDTO getThongKeTheoTrangThai(String khoa) {
        List<DeTaiClientDTO> list = fetchTopics(khoa);
        Map<String, Integer> phanBo = new LinkedHashMap<>();
        for (String st : List.of("CHO_DUYET", "DA_DUYET", "DANG_THUC_HIEN", "CHO_NGHIEM_THU", "DA_NGHIEM_THU", "TU_CHOI", "DA_HUY")) {
            phanBo.put(st, 0);
        }
        for (DeTaiClientDTO dt : list) {
            String status = dt.trangThai() != null ? dt.trangThai() : "CHO_DUYET";
            phanBo.merge(status, 1, Integer::sum);
        }
        return new ThongKeTrangThaiDTO(
                list.size(), phanBo.get("CHO_DUYET"), phanBo.get("DA_DUYET"),
                phanBo.get("DANG_THUC_HIEN"), phanBo.get("CHO_NGHIEM_THU"),
                phanBo.get("DA_NGHIEM_THU"), phanBo.get("DA_HUY"), phanBo);
    }

    @Cacheable(value = "thongKeTheoKhoa", key = "#khoa != null && !#khoa.isBlank() ? #khoa.trim().toUpperCase() : 'ALL'", unless = "#result == null || #result.isEmpty()")
    public List<Map<String, Object>> getThongKeTheoKhoa(String khoa) {
        class Counter {
            int tongSo, choDuyet, dangThucHien, choNghiemThu, daNghiemThu, huyTuChoi;
        }
        Map<String, Counter> byKhoa = new LinkedHashMap<>();
        for (DeTaiClientDTO dt : fetchTopics(khoa)) {
            String maKhoa = (dt.maKhoa() != null && !dt.maKhoa().isBlank()) ? dt.maKhoa().trim().toUpperCase(Locale.ROOT) : "KHAC";
            String status = dt.trangThai() != null ? dt.trangThai() : "CHO_DUYET";
            Counter c = byKhoa.computeIfAbsent(maKhoa, k -> new Counter());
            c.tongSo++;
            switch (status) {
                case "CHO_DUYET" -> c.choDuyet++;
                case "CHO_NGHIEM_THU" -> c.choNghiemThu++;
                case "DA_NGHIEM_THU" -> c.daNghiemThu++;
                case "TU_CHOI", "DA_HUY", "CHO_HUY" -> c.huyTuChoi++;
                default -> c.dangThucHien++;
            }
        }
        return byKhoa.entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue().tongSo, a.getValue().tongSo))
                .map(e -> {
                    Counter c = e.getValue();
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("maKhoa", e.getKey());
                    row.put("tongSo", c.tongSo);
                    row.put("choDuyet", c.choDuyet);
                    row.put("dangThucHien", c.dangThucHien);
                    row.put("choNghiemThu", c.choNghiemThu);
                    row.put("daNghiemThu", c.daNghiemThu);
                    row.put("huyTuChoi", c.huyTuChoi);
                    row.put("tyLeDat", c.tongSo > 0 ? Math.round(((double) c.daNghiemThu / c.tongSo) * 1000.0) / 10.0 : 0.0);
                    return row;
                })
                .collect(Collectors.toCollection(ArrayList::new));
    }

    public TiLeKetQuaDTO getTiLeKetQua(String khoa) {
        List<DeTaiClientDTO> list = fetchTopics(khoa);
        String label = (khoa != null && !khoa.isBlank()) ? "Khoa " + khoa.trim().toUpperCase(Locale.ROOT) : "Toàn trường QNU";
        if (!list.isEmpty()) {
            int dat = (int) list.stream().filter(d -> "DA_NGHIEM_THU".equals(d.trangThai())).count();
            int khongDat = (int) list.stream().filter(d -> "DA_HUY".equals(d.trangThai()) || "TU_CHOI".equals(d.trangThai())).count();
            return new TiLeKetQuaDTO(label, list.size(), dat, khongDat, Math.round(((double) dat / list.size()) * 1000.0) / 10.0);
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

    public TienDoDeTaiDTO getTienDoThucHien(String khoa) {
        int dungTienDo = 0, chamTienDo = 0, daHoanThanh = 0;
        for (DeTaiClientDTO dt : fetchTopics(khoa)) {
            if ("DA_NGHIEM_THU".equals(dt.trangThai())) daHoanThanh++;
            else if ("DA_HUY".equals(dt.trangThai()) || "TU_CHOI".equals(dt.trangThai())) chamTienDo++;
            else dungTienDo++;
        }
        return new TienDoDeTaiDTO(dungTienDo, chamTienDo, daHoanThanh);
    }

    String escapeCsv(String value) {
        if (value == null || value.isEmpty()) return "";
        char rawFirst = value.charAt(0);
        String trimmed = value.trim();
        char first = trimmed.isEmpty() ? rawFirst : trimmed.charAt(0);
        if (rawFirst == '\t' || rawFirst == '\r' || first == '=' || first == '+' || first == '-' || first == '@') {
            return "'" + value;
        }
        return value;
    }

    public byte[] xuatBaoCao(String khoa) {
        StringWriter writer = new StringWriter();
        writer.write('\uFEFF');
        CSVFormat format = CSVFormat.EXCEL.builder()
                .setHeader("STT", "Mã Đề Tài", "Khoa", "Tên Đề Tài", "Lĩnh Vực", "Mã SV Chủ Nhiệm", "GVHD", "Kinh Phí Dự Kiến", "Trạng Thái")
                .build();
        try (CSVPrinter printer = new CSVPrinter(writer, format)) {
            int stt = 1;
            for (DeTaiClientDTO dt : fetchTopics(khoa)) {
                printer.printRecord(
                        stt++, escapeCsv(dt.maDeTai()), escapeCsv(dt.maKhoa()), escapeCsv(dt.tenDeTai()),
                        escapeCsv(dt.linhVuc()), escapeCsv(dt.maSvChuNhiem()), escapeCsv(dt.tenGvhd()),
                        dt.kinhPhiDuKien() != null ? dt.kinhPhiDuKien().longValue() : 0, escapeCsv(dt.trangThai()));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Không thể xuất báo cáo CSV", e);
        }
        return writer.toString().getBytes(StandardCharsets.UTF_8);
    }
}
