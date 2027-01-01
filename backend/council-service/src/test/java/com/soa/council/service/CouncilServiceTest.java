package com.soa.council.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.soa.common.dto.ApiResponse;
import com.soa.council.client.DeTaiClient;
import com.soa.council.client.StorageClient;
import com.soa.council.dto.CouncilDTOs.*;
import com.soa.council.entity.HoiDong;
import com.soa.council.entity.PhanCongDeTai;
import com.soa.council.entity.ThanhVienHoiDong;
import com.soa.council.repository.HoiDongRepository;
import com.soa.council.repository.PhanCongDeTaiRepository;
import com.soa.council.repository.ThanhVienHoiDongRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CouncilServiceTest {

    @Mock private HoiDongRepository hoiDongRepo;
    @Mock private ThanhVienHoiDongRepository thanhVienRepo;
    @Mock private PhanCongDeTaiRepository phanCongRepo;
    @Mock private DeTaiClient deTaiClient;
    @Mock private StorageClient storageClient;

    @InjectMocks
    private CouncilService councilService;

    private static HoiDong council(String code, String cycle, String type) {
        var hd = new HoiDong();
        hd.setMaHoiDong(code);
        hd.setMaDot(cycle);
        hd.setLoaiHoiDong(type);
        return hd;
    }

    private static ThanhVienHoiDong member(String council, String lecturer) {
        var member = new ThanhVienHoiDong();
        member.setMaHoiDong(council);
        member.setMaGv(lecturer);
        return member;
    }

    private static PhanCongDeTai assignment(String council, String code) {
        var assignment = new PhanCongDeTai();
        assignment.setMaHoiDong(council);
        assignment.setMaDeTai(code);
        return assignment;
    }

    @Test
    void addingMemberCountsAllTopicsOfTheNewCouncilButOnlyWithinItsCycle() {
        var first = council("HD01", "DOT01", "DE_CUONG");
        var second = council("HD02", "DOT01", "BAO_VE_CHINH_THUC");
        var other = council("HD03", "DOT02", "DE_CUONG");
        var cycle = List.of("HD01", "HD02");
        when(hoiDongRepo.findByMaHoiDong("HD02")).thenReturn(Optional.of(second));
        when(hoiDongRepo.findByMaDotOrderByIdAsc("DOT01")).thenReturn(List.of(first, second));
        when(thanhVienRepo.findByMaHoiDongIn(cycle)).thenReturn(List.of(member("HD01", "GV01")));
        var incoming = List.of(assignment("HD02", "DT04"), assignment("HD02", "DT05"));
        when(phanCongRepo.findByMaHoiDong("HD02")).thenReturn(incoming);
        when(phanCongRepo.findByMaHoiDongIn(cycle)).thenReturn(List.of(
                assignment("HD01", "DT01"), assignment("HD01", "DT02"), assignment("HD01", "DT03"),
                incoming.get(0), incoming.get(1)));
        var request = new PhanCongGVRequest("GV01", "Giảng viên 1", "UY_VIEN");
        var error = assertThrows(IllegalStateException.class,
                () -> councilService.phanCongGiangVien("HD02", request, "QUAN_LY"));
        assertTrue(error.getMessage().contains("4 mã đề tài"));
        verify(thanhVienRepo, never()).save(any());

        when(hoiDongRepo.findByMaHoiDong("HD03")).thenReturn(Optional.of(other));
        when(hoiDongRepo.findByMaDotOrderByIdAsc("DOT02")).thenReturn(List.of(other));
        when(phanCongRepo.findByMaHoiDong("HD03")).thenReturn(List.of(
                assignment("HD03", "DT06"), assignment("HD03", "DT07")));
        when(thanhVienRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        assertEquals("GV01", councilService.phanCongGiangVien("HD03", request, "QUAN_LY").maGv());
        verify(phanCongRepo).findByMaHoiDongIn(List.of("HD03"));
    }

    @Test
    void assigningTopicChecksEveryMemberAndCountsRepeatedStagesOnce() {
        var first = council("HD01", "DOT01", "DE_CUONG");
        var second = council("HD02", "DOT01", "BAO_VE_CHINH_THUC");
        var cycle = List.of("HD01", "HD02");
        when(hoiDongRepo.findByMaHoiDong("HD02")).thenReturn(Optional.of(second));
        when(hoiDongRepo.findByMaDotOrderByIdAsc("DOT01")).thenReturn(List.of(first, second));
        var gv1 = member("HD02", "GV01");
        var gv2 = member("HD02", "GV02");
        when(thanhVienRepo.findByMaHoiDong("HD02")).thenReturn(List.of(gv1, gv2));
        when(thanhVienRepo.findByMaHoiDongIn(cycle)).thenReturn(List.of(member("HD01", "GV02"), gv1, gv2));
        var assigned = new java.util.ArrayList<>(List.of(assignment("HD01", "DT01"), assignment("HD01", "DT02"),
                assignment("HD02", "DT01"), assignment("HD02", "DT03")));
        when(phanCongRepo.findByMaHoiDongIn(cycle)).thenReturn(assigned);
        when(phanCongRepo.save(any())).thenAnswer(inv -> {
            PhanCongDeTai saved = inv.getArgument(0);
            assigned.add(saved);
            return saved;
        });
        for (String code : List.of("DT04", "DT05", "DT02")) {
            when(deTaiClient.getDeTai(code)).thenReturn(ApiResponse.ok(
                    new DeTaiClient.TopicSummary(code, code, "CHO_NGHIEM_THU", "GV03", "DOT01", "")));
            when(storageClient.getDocumentStatus(code)).thenReturn(ApiResponse.ok(
                    new StorageClient.DocumentStatus(true, true, true)));
        }
        when(phanCongRepo.findByMaDeTai(any())).thenAnswer(inv -> assigned.stream()
                .filter(item -> item.getMaDeTai().equals(inv.getArgument(0))).toList());
        when(hoiDongRepo.findByMaHoiDongIn(List.of("HD01"))).thenReturn(List.of(first));
        assertEquals("DT04", councilService.ganDeTai("HD02", new GanDeTaiRequest("DT04", ""), "QUAN_LY").maDeTai());
        var error = assertThrows(IllegalStateException.class,
                () -> councilService.ganDeTai("HD02", new GanDeTaiRequest("DT05", ""), "QUAN_LY"));
        assertTrue(error.getMessage().contains("GV02"));
        assertEquals(5, assigned.size());
        assertEquals("DT02", councilService.ganDeTai("HD02", new GanDeTaiRequest("DT02", ""), "QUAN_LY").maDeTai());
    }

    @Test
    void taoHoiDongAutoGeneratesCodeAndSerializesAliasFields() throws Exception {
        HoiDong hd2 = new HoiDong();
        hd2.setMaHoiDong("HD02");
        when(hoiDongRepo.findAll()).thenReturn(List.of(hd2));
        when(hoiDongRepo.existsByMaHoiDong("HD03")).thenReturn(false);
        when(hoiDongRepo.save(any(HoiDong.class))).thenAnswer(inv -> inv.getArgument(0));

        TaoHoiDongRequest req = new TaoHoiDongRequest(null, "Hội đồng Nghiệm thu Đợt 2", "BAO_VE_CHINH_THUC", null, null, null, null);
        HoiDongDTO created = councilService.taoHoiDong(req, "QUAN_LY");

        assertEquals("HD03", created.maHoiDong());
        assertEquals("DANG_HOAT_DONG", created.trangThai());

        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        String json = mapper.writeValueAsString(created);
        assertTrue(json.contains("\"thanhVienList\""));
        assertTrue(json.contains("\"thanhVien\""));
        assertTrue(json.contains("\"deTaiList\""));
        assertTrue(json.contains("\"deTaiPhanCong\""));
    }

    @Test
    void phanCongBlocksDuplicateUniqueRoleAndGanDeTaiEnforcesStatus() {
        HoiDong defenseCouncil = new HoiDong();
        defenseCouncil.setMaHoiDong("HD02");
        defenseCouncil.setLoaiHoiDong("BAO_VE_CHINH_THUC");
        defenseCouncil.setMaKhoa("CNTT");

        when(hoiDongRepo.findByMaHoiDong("HD02")).thenReturn(Optional.of(defenseCouncil));
        when(thanhVienRepo.existsByMaHoiDongAndMaGv("HD02", "GV002")).thenReturn(false);
        when(thanhVienRepo.existsByMaHoiDongAndVaiTro("HD02", "CHU_TICH")).thenReturn(true);

        PhanCongGVRequest dupChair = new PhanCongGVRequest("GV002", "PGS.TS. Lan", "CHU_TICH");
        assertThrows(IllegalStateException.class, () -> councilService.phanCongGiangVien("HD02", dupChair, "QUAN_LY"));

        when(phanCongRepo.existsByMaHoiDongAndMaDeTai("HD02", "DT02")).thenReturn(false);
        when(deTaiClient.getDeTai("DT02"))
                .thenReturn(ApiResponse.ok(new DeTaiClient.TopicSummary("DT02", "Deep Learning", "CHO_DUYET", "GV002", "", "")));
        when(storageClient.getDocumentStatus("DT02"))
                .thenReturn(ApiResponse.ok(new StorageClient.DocumentStatus(false, false, false)));
        assertThrows(IllegalStateException.class, () -> councilService.ganDeTai("HD02", new GanDeTaiRequest("DT02", "Deep Learning"), "QUAN_LY"));

        when(phanCongRepo.existsByMaHoiDongAndMaDeTai("HD02", "DT01")).thenReturn(false);
        when(deTaiClient.getDeTai("DT01"))
                .thenReturn(ApiResponse.ok(new DeTaiClient.TopicSummary("DT01", "IoT Smart Farm", "DA_DUYET", "GV001", "", "")));
        when(storageClient.getDocumentStatus("DT01"))
                .thenReturn(ApiResponse.ok(new StorageClient.DocumentStatus(true, false, false)));
        assertThrows(IllegalStateException.class, () -> councilService.ganDeTai("HD02", new GanDeTaiRequest("DT01", "IoT Smart Farm"), "QUAN_LY"));

        when(storageClient.getDocumentStatus("DT01"))
                .thenReturn(ApiResponse.ok(new StorageClient.DocumentStatus(true, true, true)));
        when(phanCongRepo.findByMaDeTai("DT01")).thenReturn(List.of());
        when(thanhVienRepo.findByMaHoiDong("HD02")).thenReturn(List.of());
        when(phanCongRepo.save(any(PhanCongDeTai.class))).thenAnswer(inv -> inv.getArgument(0));

        PhanCongDeTaiDTO assigned = councilService.ganDeTai("HD02", new GanDeTaiRequest("DT01", "IoT Smart Farm"), "QUAN_LY");
        assertEquals("DT01", assigned.maDeTai());

        councilService.xoaHoiDong("HD02", "QUAN_LY");
        verify(thanhVienRepo).deleteByMaHoiDong("HD02");
        verify(phanCongRepo).deleteByMaHoiDong("HD02");
        verify(hoiDongRepo).delete(defenseCouncil);
    }

    @Test
    void coiBlocksAdvisorFromJoiningCouncilOrAssigningOwnTopic() {
        HoiDong hd = new HoiDong();
        hd.setMaHoiDong("HD09");
        hd.setLoaiHoiDong("DE_CUONG");
        hd.setMaKhoa("CNTT");

        PhanCongDeTai existingTopic = new PhanCongDeTai();
        existingTopic.setMaHoiDong("HD09");
        existingTopic.setMaDeTai("DT01");
        when(hoiDongRepo.findByMaHoiDong("HD09")).thenReturn(Optional.of(hd));
        when(thanhVienRepo.existsByMaHoiDongAndMaGv("HD09", "GV001")).thenReturn(false);
        when(thanhVienRepo.existsByMaHoiDongAndVaiTro("HD09", "PHAN_BIEN_1")).thenReturn(false);
        when(phanCongRepo.findByMaHoiDong("HD09")).thenReturn(List.of(existingTopic));
        when(deTaiClient.getDeTai("DT01"))
                .thenReturn(ApiResponse.ok(new DeTaiClient.TopicSummary("DT01", "IoT", "CHO_DUYET", "GV001", "DOT01", "CNTT")));

        assertThrows(IllegalStateException.class,
                () -> councilService.phanCongGiangVien("HD09", new PhanCongGVRequest("GV001", "TS. Hùng", "PHAN_BIEN_1"), "QUAN_LY"));

        ThanhVienHoiDong member = new ThanhVienHoiDong();
        member.setMaHoiDong("HD09");
        member.setMaGv("GV002");
        when(phanCongRepo.existsByMaHoiDongAndMaDeTai("HD09", "DT02")).thenReturn(false);
        when(deTaiClient.getDeTai("DT02"))
                .thenReturn(ApiResponse.ok(new DeTaiClient.TopicSummary("DT02", "AI", "CHO_DUYET", "GV002", "DOT01", "CNTT")));
        when(storageClient.getDocumentStatus("DT02"))
                .thenReturn(ApiResponse.ok(new StorageClient.DocumentStatus(true, false, false)));
        when(phanCongRepo.findByMaDeTai("DT02")).thenReturn(List.of());
        when(thanhVienRepo.findByMaHoiDong("HD09")).thenReturn(List.of(member));

        assertThrows(IllegalStateException.class,
                () -> councilService.ganDeTai("HD09", new GanDeTaiRequest("DT02", "AI"), "QUAN_LY"));
    }
}
