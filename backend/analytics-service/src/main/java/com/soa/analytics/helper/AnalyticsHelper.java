package com.soa.analytics.helper;

import com.soa.analytics.client.DeTaiClient;
import com.soa.analytics.dto.AnalyticsDTOs.*;
import com.soa.analytics.entity.SoLieuTongHop;
import com.soa.common.dto.ApiResponse;
import com.soa.common.util.TopicAuthUtils;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

@Component
public class AnalyticsHelper {

    private static final Logger log = LoggerFactory.getLogger(AnalyticsHelper.class);

    private final DeTaiClient deTaiClient;
    private final CircuitBreakerFactory<?, ?> circuitBreakerFactory;

    @Autowired
    public AnalyticsHelper(DeTaiClient deTaiClient,
                           @Autowired(required = false) CircuitBreakerFactory<?, ?> circuitBreakerFactory) {
        this.deTaiClient = deTaiClient;
        this.circuitBreakerFactory = circuitBreakerFactory;
    }

    public List<DeTaiClientDTO> fetchTopicsByFaculty(String khoa) {
        List<DeTaiClientDTO> all;
        if (circuitBreakerFactory != null) {
            all = circuitBreakerFactory.create("detaiService").run(
                    this::callDeTaiService,
                    e -> {
                        log.warn("Circuit Breaker fallback — không thể kết nối detai-service: {}", e.getMessage());
                        return List.of();
                    });
        } else {
            try {
                all = callDeTaiService();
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

    public String escapeCsv(String value) {
        if (value == null || value.isEmpty()) return "";
        char rawFirst = value.charAt(0);
        String trimmed = value.trim();
        char first = trimmed.isEmpty() ? rawFirst : trimmed.charAt(0);
        if (rawFirst == '\t' || rawFirst == '\r' || first == '=' || first == '+' || first == '-' || first == '@') {
            return "'" + value;
        }
        return value;
    }

    private List<DeTaiClientDTO> callDeTaiService() {
        ApiResponse<List<DeTaiClientDTO>> res = deTaiClient.getAllDeTai();
        return (res != null && res.data() != null) ? res.data() : List.of();
    }

    public ThongKeTrangThaiDTO countByStatus(List<DeTaiClientDTO> list) {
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

    public List<ThongKeKhoaDTO> aggregateByFaculty(List<DeTaiClientDTO> list) {
        Map<String, ThongKeKhoaDTO> byKhoa = new LinkedHashMap<>();
        for (DeTaiClientDTO dt : list) {
            String maKhoa = (dt.maKhoa() != null && !dt.maKhoa().isBlank()) ? dt.maKhoa().trim().toUpperCase(Locale.ROOT) : "KHAC";
            String status = dt.trangThai() != null ? dt.trangThai() : "CHO_DUYET";
            byKhoa.compute(maKhoa, (k, cur) -> {
                int tong = (cur != null ? cur.tongSo() : 0) + 1;
                int choDuyet = cur != null ? cur.choDuyet() : 0;
                int dangThucHien = cur != null ? cur.dangThucHien() : 0;
                int choNghiemThu = cur != null ? cur.choNghiemThu() : 0;
                int daNghiemThu = cur != null ? cur.daNghiemThu() : 0;
                int huyTuChoi = cur != null ? cur.huyTuChoi() : 0;
                switch (status) {
                    case "CHO_DUYET" -> choDuyet++;
                    case "CHO_NGHIEM_THU" -> choNghiemThu++;
                    case "DA_NGHIEM_THU" -> daNghiemThu++;
                    case "TU_CHOI", "DA_HUY", "CHO_HUY" -> huyTuChoi++;
                    default -> dangThucHien++;
                }
                double tyLe = Math.round(((double) daNghiemThu / tong) * 1000.0) / 10.0;
                return new ThongKeKhoaDTO(k, tong, choDuyet, dangThucHien, choNghiemThu, daNghiemThu, huyTuChoi, tyLe);
            });
        }
        return byKhoa.values().stream()
                .sorted(Comparator.comparingInt(ThongKeKhoaDTO::tongSo).reversed())
                .collect(Collectors.toCollection(ArrayList::new));
    }

    public String resolveFacultyLabel(String khoa) {
        return TopicAuthUtils.isBlank(khoa)
                ? "Toàn trường QNU"
                : "Khoa " + khoa.trim().toUpperCase(Locale.ROOT);
    }

    public TiLeKetQuaDTO chuyenTyLeTuBanLuu(SoLieuTongHop sl) {
        int total = sl.getTongSoDeTai() != null ? sl.getTongSoDeTai() : 0;
        int dat = sl.getSoDeTaiDat() != null ? sl.getSoDeTaiDat() : 0;
        int khongDat = sl.getSoDeTaiKhongDat() != null ? sl.getSoDeTaiKhongDat() : 0;
        double tyLe = total > 0 ? Math.round(((double) dat / total) * 1000.0) / 10.0 : 0.0;
        return new TiLeKetQuaDTO(sl.getKyBaoCao(), total, dat, khongDat, tyLe);
    }

    public TiLeKetQuaDTO computePassRate(String label, List<DeTaiClientDTO> list) {
        int dat = (int) list.stream().filter(d -> "DA_NGHIEM_THU".equals(d.trangThai())).count();
        int khongDat = (int) list.stream().filter(d -> "DA_HUY".equals(d.trangThai()) || "TU_CHOI".equals(d.trangThai())).count();
        return new TiLeKetQuaDTO(label, list.size(), dat, khongDat, Math.round(((double) dat / list.size()) * 1000.0) / 10.0);
    }

    public TienDoDeTaiDTO computeProgressSummary(List<DeTaiClientDTO> list) {
        int dungTienDo = 0, chamTienDo = 0, daHoanThanh = 0;
        for (DeTaiClientDTO dt : list) {
            String status = dt.trangThai();
            if ("DA_NGHIEM_THU".equals(status)) daHoanThanh++;
            else if ("DA_HUY".equals(status) || "TU_CHOI".equals(status)) chamTienDo++;
            else if ("DA_DUYET".equals(status) || "DANG_THUC_HIEN".equals(status) || "CHO_NGHIEM_THU".equals(status)) dungTienDo++;
        }
        return new TienDoDeTaiDTO(dungTienDo, chamTienDo, daHoanThanh);
    }

    public byte[] writeTopicsCsv(List<DeTaiClientDTO> list) {
        StringWriter writer = new StringWriter();
        writer.write('\uFEFF');
        CSVFormat format = CSVFormat.EXCEL.builder()
                .setHeader("STT", "Mã Đề Tài", "Khoa", "Tên Đề Tài", "Lĩnh Vực", "Mã SV Chủ Nhiệm", "GVHD", "Kinh Phí Dự Kiến", "Trạng Thái")
                .build();
        try (CSVPrinter printer = new CSVPrinter(writer, format)) {
            int stt = 1;
            for (DeTaiClientDTO dt : list) {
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
