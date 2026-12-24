package com.soa.storage.service;

import com.soa.storage.client.CouncilClient;
import com.soa.storage.client.DeTaiClient;
import com.soa.storage.dto.ApiResponse;
import com.soa.storage.dto.StorageDTOs.*;
import com.soa.storage.entity.TaiLieu;
import com.soa.storage.repository.TaiLieuQuyenXemRepository;
import com.soa.storage.repository.TaiLieuRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StorageServiceTest {

    @Mock private TaiLieuRepository taiLieuRepository;
    @Mock private TaiLieuQuyenXemRepository quyenXemRepository;
    @Mock private DeTaiClient deTaiClient;
    @Mock private CouncilClient councilClient;

    @TempDir
    Path tempDir;

    private StorageService storageService;

    @BeforeEach
    void setUp() {
        storageService = new StorageService(taiLieuRepository, quyenXemRepository, deTaiClient, councilClient);
        ReflectionTestUtils.setField(storageService, "uploadDir", tempDir.toString());
        storageService.init();
    }

    private DeTaiClientDTO sampleTopic() {
        DeTaiClientDTO dt = new DeTaiClientDTO();
        dt.setMaDeTai("DT01");
        dt.setMaGvhd("GV001");
        dt.setMaSvChuNhiem("SV001");
        dt.setMaKhoa("CNTT");

        ThanhVienClientDTO tv1 = new ThanhVienClientDTO();
        tv1.setMaSv("SV001");
        tv1.setVaiTroThanhVien("DAI_DIEN");

        ThanhVienClientDTO tv2 = new ThanhVienClientDTO();
        tv2.setMaSv("SV002");
        tv2.setVaiTroThanhVien("THANH_VIEN");

        dt.setThanhVienList(List.of(tv1, tv2));
        return dt;
    }

    @Test
    void uploadAllowedForAdvisorAndRepresentativeButBlockedForRegularMember() {
        when(deTaiClient.getDeTaiByMa("DT01")).thenReturn(ApiResponse.ok(sampleTopic()));
        when(taiLieuRepository.save(any(TaiLieu.class))).thenAnswer(inv -> {
            TaiLieu t = inv.getArgument(0);
            t.setId(1L);
            return t;
        });

        MockMultipartFile file = new MockMultipartFile("file", "bao-cao.pdf", "application/pdf", "%PDF-1.4\nhello".getBytes());

        TaiLieuDTO byRep = storageService.uploadFile("DT01", "THUYET_MINH", "CHI_MINH_TOI", null,
                "SINH_VIEN", "SV001", "sv1", file);
        assertEquals("SV001", byRep.getNguoiUpload());

        TaiLieuDTO byAdvisor = storageService.uploadFile("DT01", "BAO_CAO_TIEN_DO", "CONG_KHAI", null,
                "GIANG_VIEN", "GV001", "gv1", file);
        assertEquals("GV001", byAdvisor.getNguoiUpload());

        assertThrows(SecurityException.class, () ->
                storageService.uploadFile("DT01", "THUYET_MINH", "CHI_MINH_TOI", null,
                        "SINH_VIEN", "SV002", "sv2", file));

        MockMultipartFile fakePdf = new MockMultipartFile("file", "evil.pdf", "application/pdf", "<script>alert(1)</script>".getBytes());
        assertThrows(IllegalArgumentException.class, () ->
                storageService.uploadFile("DT01", "THUYET_MINH", "CHI_MINH_TOI", null,
                        "SINH_VIEN", "SV001", "sv1", fakePdf));
    }

    @Test
    void visibilityRulesEnforcedAcrossThreeModes() {
        when(deTaiClient.getDeTaiByMa("DT01")).thenReturn(ApiResponse.ok(sampleTopic()));

        TaiLieu pub = new TaiLieu("DT01", "public.pdf", "p.pdf", "THUYET_MINH", 10L, "SV001", "CONG_KHAI");
        pub.setId(1L);
        TaiLieu priv = new TaiLieu("DT01", "private.pdf", "pr.pdf", "BAO_CAO_TIEN_DO", 10L, "SV001", "CHI_MINH_TOI");
        priv.setId(2L);
        TaiLieu designated = new TaiLieu("DT01", "shared.pdf", "s.pdf", "BAO_CAO_NGHIEM_THU", 10L, "SV001", "CHI_DINH");
        designated.setId(3L);

        when(taiLieuRepository.findByMaDeTaiOrderByNgayUploadDesc("DT01")).thenReturn(List.of(pub, priv, designated));
        when(quyenXemRepository.existsByTaiLieuIdAndMaNguoiDung(3L, "SV999")).thenReturn(true);
        when(quyenXemRepository.existsByTaiLieuIdAndMaNguoiDung(3L, "SV888")).thenReturn(false);

        assertEquals(3, storageService.getTaiLieuByDeTai("DT01", "SINH_VIEN", "SV002").size());

        List<TaiLieuDTO> forSV999 = storageService.getTaiLieuByDeTai("DT01", "SINH_VIEN", "SV999");
        assertEquals(2, forSV999.size());

        List<TaiLieuDTO> forSV888 = storageService.getTaiLieuByDeTai("DT01", "SINH_VIEN", "SV888");
        assertEquals(1, forSV888.size());
        assertEquals("public.pdf", forSV888.get(0).getTenFile());

        assertEquals(3, storageService.getTaiLieuByDeTai("DT01", "QUAN_LY", "QL001").size());

        when(taiLieuRepository.findById(2L)).thenReturn(Optional.of(priv));
        assertThrows(SecurityException.class, () -> storageService.downloadFile(2L, "SINH_VIEN", "SV888"));
    }

    @Test
    void councilMemberCanViewPrivateProposalAndReportForAssignedTopic() {
        when(deTaiClient.getDeTaiByMa("DT01")).thenReturn(ApiResponse.ok(sampleTopic()));

        HoiDongClientDTO hd = new HoiDongClientDTO();
        hd.setMaHoiDong("HD01");
        hd.setLoaiHoiDong("DE_CUONG");
        ThanhVienHoiDongClientDTO tv = new ThanhVienHoiDongClientDTO();
        tv.setMaGv("GV002");
        tv.setVaiTro("PHAN_BIEN_1");
        PhanCongDeTaiClientDTO pc = new PhanCongDeTaiClientDTO();
        pc.setMaDeTai("DT01");
        hd.setThanhVienList(List.of(tv));
        hd.setDeTaiList(List.of(pc));
        when(councilClient.getAllHoiDong()).thenReturn(ApiResponse.ok(List.of(hd)));

        TaiLieu proposal = new TaiLieu("DT01", "thuyet_minh.pdf", "tm.pdf", "THUYET_MINH", 100L, "SV001", "CHI_MINH_TOI");
        proposal.setId(10L);
        TaiLieu report = new TaiLieu("DT01", "bao_cao_nghiem_thu.pdf", "bc.pdf", "BAO_CAO_NGHIEM_THU", 200L, "SV001", "CHI_MINH_TOI");
        report.setId(11L);
        when(taiLieuRepository.findByMaDeTaiOrderByNgayUploadDesc("DT01")).thenReturn(List.of(proposal, report));

        assertEquals(2, storageService.getTaiLieuByDeTai("DT01", "GIANG_VIEN", "GV002").size());
        assertEquals(0, storageService.getTaiLieuByDeTai("DT01", "GIANG_VIEN", "GV999").size());

        HoSoDeTaiStatusDTO status = storageService.getHoSoStatus("DT01");
        assertTrue(status.isHasThuyetMinh());
        assertTrue(status.isHasBaoCaoNghiemThu());
        assertFalse(status.isHasBaoCaoTienDo());

        when(taiLieuRepository.findById(10L)).thenReturn(Optional.of(proposal));
        assertThrows(IllegalStateException.class, () -> storageService.deleteFile(10L, "SINH_VIEN", "SV001"));

        DeTaiClientDTO rejectedTopic = sampleTopic();
        rejectedTopic.setTrangThai("TU_CHOI");
        when(deTaiClient.getDeTaiByMa("DT01")).thenReturn(ApiResponse.ok(rejectedTopic));
        storageService.deleteFile(10L, "SINH_VIEN", "SV001");
        verify(quyenXemRepository).deleteByTaiLieuId(10L);
        verify(taiLieuRepository).delete(proposal);
    }
}
