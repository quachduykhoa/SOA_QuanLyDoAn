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
