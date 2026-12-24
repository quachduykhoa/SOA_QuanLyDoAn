package com.soa.council.service;

import com.soa.council.client.DeTaiLookupClient;
import com.soa.council.client.StorageLookupClient;
import com.soa.council.dto.CouncilDTOs.*;
import com.soa.council.entity.HoiDong;
import com.soa.council.entity.PhanCongDeTai;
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

    @Mock private HoiDongRepository hoiDongRepository;
    @Mock private ThanhVienHoiDongRepository thanhVienHoiDongRepository;
    @Mock private PhanCongDeTaiRepository phanCongDeTaiRepository;
    @Mock private DeTaiLookupClient deTaiLookupClient;
    @Mock private StorageLookupClient storageLookupClient;

    @InjectMocks
    private CouncilService councilService;

    @Test
    void taoHoiDongAutoGeneratesCodeWhenBlank() {
        HoiDong hd2 = new HoiDong();
        hd2.setMaHoiDong("HD02");
        when(hoiDongRepository.findAll()).thenReturn(List.of(hd2));
        when(hoiDongRepository.existsByMaHoiDong("HD03")).thenReturn(false);
        when(hoiDongRepository.save(any(HoiDong.class))).thenAnswer(inv -> inv.getArgument(0));
        when(thanhVienHoiDongRepository.findByMaHoiDong("HD03")).thenReturn(List.of());
        when(phanCongDeTaiRepository.findByMaHoiDong("HD03")).thenReturn(List.of());

        TaoHoiDongRequest req = new TaoHoiDongRequest();
        req.setTenHoiDong("Hội đồng Nghiệm thu Đợt 2");
        req.setLoaiHoiDong("BAO_VE_CHINH_THUC");

        HoiDongDTO created = councilService.taoHoiDong(req, "QUAN_LY");
        assertEquals("HD03", created.getMaHoiDong());
        assertEquals("DANG_HOAT_DONG", created.getTrangThai());
    }

    @Test
    void phanCongBlocksDuplicateUniqueRoleAndGanDeTaiEnforcesStatus() {
        HoiDong defenseCouncil = new HoiDong();
        defenseCouncil.setMaHoiDong("HD02");
        defenseCouncil.setLoaiHoiDong("BAO_VE_CHINH_THUC");
        defenseCouncil.setMaKhoa("CNTT");

        when(hoiDongRepository.findByMaHoiDong("HD02")).thenReturn(Optional.of(defenseCouncil));
        when(thanhVienHoiDongRepository.existsByMaHoiDongAndMaGv("HD02", "GV002")).thenReturn(false);
        when(thanhVienHoiDongRepository.existsByMaHoiDongAndVaiTro("HD02", "CHU_TICH")).thenReturn(true);

        PhanCongGVRequest dupChair = new PhanCongGVRequest();
        dupChair.setMaGv("GV002");
        dupChair.setTenGv("PGS.TS. Lan");
        dupChair.setVaiTro("CHU_TICH");
        assertThrows(IllegalStateException.class, () -> councilService.phanCongGiangVien("HD02", dupChair, "QUAN_LY"));

        when(phanCongDeTaiRepository.existsByMaHoiDongAndMaDeTai("HD02", "DT02")).thenReturn(false);
        when(deTaiLookupClient.getTopicSummary("DT02"))
                .thenReturn(Optional.of(new DeTaiLookupClient.TopicSummary("DT02", "Deep Learning", "CHO_DUYET", "GV002")));
        when(storageLookupClient.getDocumentStatus("DT02"))
                .thenReturn(new StorageLookupClient.DocumentStatus(false, false, false));

        GanDeTaiRequest invalidStatus = new GanDeTaiRequest();
        invalidStatus.setMaDeTai("DT02");
        invalidStatus.setTenDeTai("Deep Learning");
        assertThrows(IllegalStateException.class, () -> councilService.ganDeTai("HD02", invalidStatus, "QUAN_LY"));

        when(phanCongDeTaiRepository.existsByMaHoiDongAndMaDeTai("HD02", "DT01")).thenReturn(false);
        when(deTaiLookupClient.getTopicSummary("DT01"))
                .thenReturn(Optional.of(new DeTaiLookupClient.TopicSummary("DT01", "IoT Smart Farm", "DA_DUYET", "GV001")));
        when(storageLookupClient.getDocumentStatus("DT01"))
                .thenReturn(new StorageLookupClient.DocumentStatus(true, false, false));
        assertThrows(IllegalStateException.class, () -> councilService.ganDeTai("HD02", new GanDeTaiRequest() {{
            setMaDeTai("DT01");
            setTenDeTai("IoT Smart Farm");
        }}, "QUAN_LY"));

        when(storageLookupClient.getDocumentStatus("DT01"))
                .thenReturn(new StorageLookupClient.DocumentStatus(true, true, true));
        when(phanCongDeTaiRepository.findByMaDeTai("DT01")).thenReturn(List.of());
        when(thanhVienHoiDongRepository.findByMaHoiDong("HD02")).thenReturn(List.of());
        when(phanCongDeTaiRepository.save(any(PhanCongDeTai.class))).thenAnswer(inv -> inv.getArgument(0));

        PhanCongDeTaiDTO assigned = councilService.ganDeTai("HD02", new GanDeTaiRequest() {{
            setMaDeTai("DT01");
            setTenDeTai("IoT Smart Farm");
        }}, "QUAN_LY");
        assertEquals("DT01", assigned.getMaDeTai());

        councilService.xoaHoiDong("HD02", "QUAN_LY");
        verify(thanhVienHoiDongRepository).deleteByMaHoiDong("HD02");
        verify(phanCongDeTaiRepository).deleteByMaHoiDong("HD02");
        verify(hoiDongRepository).delete(defenseCouncil);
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
        when(hoiDongRepository.findByMaHoiDong("HD09")).thenReturn(Optional.of(hd));
        when(thanhVienHoiDongRepository.existsByMaHoiDongAndMaGv("HD09", "GV001")).thenReturn(false);
        when(thanhVienHoiDongRepository.existsByMaHoiDongAndVaiTro("HD09", "PHAN_BIEN_1")).thenReturn(false);
        when(phanCongDeTaiRepository.findByMaHoiDong("HD09")).thenReturn(List.of(existingTopic));
        when(deTaiLookupClient.getTopicSummary("DT01"))
                .thenReturn(Optional.of(new DeTaiLookupClient.TopicSummary("DT01", "IoT", "CHO_DUYET", "GV001", "DOT01", "CNTT")));

        PhanCongGVRequest coiMember = new PhanCongGVRequest();
        coiMember.setMaGv("GV001");
        coiMember.setTenGv("TS. Hùng");
        coiMember.setVaiTro("PHAN_BIEN_1");
        assertThrows(IllegalStateException.class, () -> councilService.phanCongGiangVien("HD09", coiMember, "QUAN_LY"));

        com.soa.council.entity.ThanhVienHoiDong member = new com.soa.council.entity.ThanhVienHoiDong();
        member.setMaHoiDong("HD09");
        member.setMaGv("GV002");
        when(phanCongDeTaiRepository.existsByMaHoiDongAndMaDeTai("HD09", "DT02")).thenReturn(false);
        when(deTaiLookupClient.getTopicSummary("DT02"))
                .thenReturn(Optional.of(new DeTaiLookupClient.TopicSummary("DT02", "AI", "CHO_DUYET", "GV002", "DOT01", "CNTT")));
        when(storageLookupClient.getDocumentStatus("DT02"))
                .thenReturn(new StorageLookupClient.DocumentStatus(true, false, false));
        when(phanCongDeTaiRepository.findByMaDeTai("DT02")).thenReturn(List.of());
        when(thanhVienHoiDongRepository.findByMaHoiDong("HD09")).thenReturn(List.of(member));

        GanDeTaiRequest coiTopic = new GanDeTaiRequest();
        coiTopic.setMaDeTai("DT02");
        coiTopic.setTenDeTai("AI");
        assertThrows(IllegalStateException.class, () -> councilService.ganDeTai("HD09", coiTopic, "QUAN_LY"));
    }
}
