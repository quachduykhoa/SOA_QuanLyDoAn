package com.soa.grading.service;

import com.soa.common.dto.ApiResponse;
import com.soa.grading.client.CouncilClient;
import com.soa.grading.client.DeTaiClient;
import com.soa.grading.client.StorageClient;
import com.soa.grading.dto.GradingDTOs.*;
import com.soa.grading.entity.Diem;
import com.soa.grading.repository.DiemRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GradingServiceTest {

    @Mock private DiemRepository diemRepository;
    @Mock private CouncilClient councilClient;
    @Mock private DeTaiClient deTaiClient;
    @Mock private StorageClient storageClient;

    @InjectMocks
    private GradingService gradingService;

    @Test
    void gradingHistoryUsesAuthenticatedLecturerEvenAfterCouncilMembershipEnds() {
        Diem grade = new Diem("DT01", "GV001", "GV 1", "DE_CUONG", 0.0, "Chưa đạt");
        when(diemRepository.findByMaGvOrderByNgayChamDescIdDesc("GV001")).thenReturn(List.of(grade));

        var history = gradingService.getDiemCuaToi("GIANG_VIEN", "GV001");
        assertEquals(1, history.size());
        assertEquals("DT01", history.getFirst().maDeTai());
        assertEquals(0.0, history.getFirst().diemSo());
        verifyNoInteractions(councilClient);
    }

    @Test
    void gradingHistoryRequiresLecturerIdentity() {
        assertThrows(SecurityException.class, () -> gradingService.getDiemCuaToi("SINH_VIEN", "GV001"));
        assertThrows(SecurityException.class, () -> gradingService.getDiemCuaToi("GIANG_VIEN", " "));
        verifyNoInteractions(diemRepository);
    }

    @Test
    void nhapDiemRejectsOutOfRangeScore() {
        NhapDiemRequest req = new NhapDiemRequest("DT01", "GV001", null, null, 10.5, null);
        assertThrows(IllegalArgumentException.class,
                () -> gradingService.nhapDiem(req, "GIANG_VIEN", "GV001", "TS. Hùng"));
    }

    @Test
    void nhapDiemRejectsUnassignedLecturer() {
        HoiDongClientDTO hd = new HoiDongClientDTO("HD01", "BAO_VE_CHINH_THUC",
                List.of(new ThanhVienHoiDongClientDTO("GV001", null)),
                List.of(new PhanCongDeTaiClientDTO("DT01")));
        DeTaiClientDTO dt = new DeTaiClientDTO("DT01", "GV001", "DA_DUYET", null);

        when(councilClient.getAllHoiDong()).thenReturn(ApiResponse.ok(List.of(hd)));
        when(deTaiClient.getDeTaiByMa("DT01")).thenReturn(ApiResponse.ok(dt));

        NhapDiemRequest req = new NhapDiemRequest("DT01", "GV999", "Fake", "BAO_VE", 9.0, "Ok");
        assertThrows(SecurityException.class, () -> gradingService.nhapDiem(req, "GIANG_VIEN", "GV999", "Giảng viên ngoài"));
        assertThrows(SecurityException.class, () -> gradingService.nhapDiem(req, "ADMIN", "ADMIN01", "Quản trị viên"));
        assertThrows(SecurityException.class, () -> gradingService.nhapDiem(req, "QUAN_LY", "QL01", "Quản lý"));

        NhapDiemRequest gvhdSelfReq = new NhapDiemRequest("DT01", "GV001", "TS. Hùng", "BAO_VE", 9.5, "Self");
        assertThrows(SecurityException.class, () -> gradingService.nhapDiem(gvhdSelfReq, "GIANG_VIEN", "GV001", "TS. Hùng"));
    }

    @Test
    void nhapDiemAllowsAssignedCouncilMemberAndPreventsSpoofing() {
        HoiDongClientDTO hd = new HoiDongClientDTO("HD01", "BAO_VE_CHINH_THUC",
                List.of(new ThanhVienHoiDongClientDTO("GV002", null)),
                List.of(new PhanCongDeTaiClientDTO("DT01")));
        DeTaiClientDTO dt = new DeTaiClientDTO("DT01", "GV001", "DA_DUYET", null);
        HoSoStatusClientDTO docOk = new HoSoStatusClientDTO("DT01", false, false, true);

        when(councilClient.getAllHoiDong()).thenReturn(ApiResponse.ok(List.of(hd)));
        when(deTaiClient.getDeTaiByMa("DT01")).thenReturn(ApiResponse.ok(dt));
        when(storageClient.getHoSoStatus("DT01")).thenReturn(ApiResponse.ok(docOk));
        when(diemRepository.existsByMaDeTaiAndMaGvAndLoaiDiem("DT01", "GV002", "BAO_VE")).thenReturn(false);
        when(diemRepository.save(any(Diem.class))).thenAnswer(inv -> inv.getArgument(0));

        NhapDiemRequest req = new NhapDiemRequest("DT01", "GV001", "Spoofed Name", "BAO_VE", 8.5, "Tot");
        DiemDTO dto = gradingService.nhapDiem(req, "GIANG_VIEN", "GV002", "PGS.TS. Trần Thị Lan");

        assertEquals("GV002", dto.maGv());
        assertEquals("PGS.TS. Trần Thị Lan", dto.tenGv());
    }

    @Test
    void nhapDiemBlocksDefenseGradeOnUnapprovedTopic() {
        HoiDongClientDTO hd = new HoiDongClientDTO("HD01", "DE_CUONG",
                List.of(new ThanhVienHoiDongClientDTO("GV001", null)),
                List.of(new PhanCongDeTaiClientDTO("DT02")));
        DeTaiClientDTO pending = new DeTaiClientDTO("DT02", "GV002", "CHO_DUYET", null);

        when(councilClient.getAllHoiDong()).thenReturn(ApiResponse.ok(List.of(hd)));
        when(deTaiClient.getDeTaiByMa("DT02")).thenReturn(ApiResponse.ok(pending));
        when(storageClient.getHoSoStatus("DT02")).thenReturn(ApiResponse.ok(new HoSoStatusClientDTO("DT02", false, false, false)));

        NhapDiemRequest defenseReq = new NhapDiemRequest("DT02", "GV001", "TS. Hùng", "BAO_VE", 8.0, "Ok");
        assertThrows(IllegalStateException.class,
                () -> gradingService.nhapDiem(defenseReq, "GIANG_VIEN", "GV001", "TS. Hùng"));

        NhapDiemRequest outlineReq = new NhapDiemRequest("DT02", "GV001", "TS. Hùng", "DE_CUONG", 8.5, "Đạt");
        assertThrows(IllegalStateException.class,
                () -> gradingService.nhapDiem(outlineReq, "GIANG_VIEN", "GV001", "TS. Hùng"));

        when(storageClient.getHoSoStatus("DT02")).thenReturn(ApiResponse.ok(new HoSoStatusClientDTO("DT02", true, false, false)));
        when(diemRepository.existsByMaDeTaiAndMaGvAndLoaiDiem("DT02", "GV001", "DE_CUONG")).thenReturn(false);
        when(diemRepository.save(any(Diem.class))).thenAnswer(inv -> inv.getArgument(0));
        DiemDTO saved = gradingService.nhapDiem(outlineReq, "GIANG_VIEN", "GV001", "TS. Hùng");
        assertEquals("DE_CUONG", saved.loaiDiem());

        when(deTaiClient.getDeTaiByMa("DT02")).thenReturn(ApiResponse.ok(new DeTaiClientDTO("DT02", "GV002", "DA_DUYET", null)));
        assertThrows(IllegalStateException.class,
                () -> gradingService.nhapDiem(outlineReq, "GIANG_VIEN", "GV001", "TS. Hùng"));
    }

    @Test
    void tinhDiemTrungBinhComputesAverageAndRank() {
        Diem d1 = new Diem("DT01", "GV001", "GV 1", "DE_CUONG", 8.0, "Tot");
        Diem d2 = new Diem("DT01", "GV002", "GV 2", "DE_CUONG", 9.0, "Xuat sac");
        when(diemRepository.findByMaDeTai("DT01")).thenReturn(List.of(d1, d2));

        DiemTrungBinhDTO avg = gradingService.tinhDiemTrungBinh("DT01", null);
        assertEquals(8.5, avg.diemTrungBinh());
        assertEquals("GIOI", avg.xepLoai());
        assertEquals(2, avg.soLuongGiangVienCham());
        assertEquals(2, avg.getSoLuongPhieuCham());
    }

    @Test
    void tinhDiemTrungBinhPrefersDefenseScoresOverOutlineScores() {
        Diem outline = new Diem("DT04", "GV002", "GV 2", "DE_CUONG", 8.5, "Tot");
        Diem defense = new Diem("DT04", "GV001", "GV 1", "BAO_VE", 1.0, "Chua dat");
        when(diemRepository.findByMaDeTai("DT04")).thenReturn(List.of(outline, defense));

        DiemTrungBinhDTO avg = gradingService.tinhDiemTrungBinh("DT04", null);
        assertEquals(1.0, avg.diemTrungBinh());
        assertEquals("KHONG_DAT", avg.xepLoai());
        assertEquals(1, avg.soLuongGiangVienCham());

        DiemTrungBinhDTO outlineOnly = gradingService.tinhDiemTrungBinh("DT04", "DE_CUONG");
        assertEquals(8.5, outlineOnly.diemTrungBinh());
        assertEquals("GIOI", outlineOnly.xepLoai());
        assertEquals(1, outlineOnly.soLuongGiangVienCham());

        DiemTrungBinhDTO defenseOnly = gradingService.tinhDiemTrungBinh("DT04", "BAO_VE");
        assertEquals(1.0, defenseOnly.diemTrungBinh());
        assertEquals("KHONG_DAT", defenseOnly.xepLoai());
        assertEquals(1, defenseOnly.soLuongGiangVienCham());
    }

    @Test
    void nhapDiemRejectsInvalidLoaiDiemAndDuplicates() {
        HoiDongClientDTO hd = new HoiDongClientDTO("HD03", "BAO_VE_CHINH_THUC",
                List.of(new ThanhVienHoiDongClientDTO("GV001", null)),
                List.of(new PhanCongDeTaiClientDTO("DT04")));
        DeTaiClientDTO dt = new DeTaiClientDTO("DT04", "GV002", "DA_DUYET", null);
        HoSoStatusClientDTO docOk = new HoSoStatusClientDTO("DT04", false, false, true);

        when(councilClient.getAllHoiDong()).thenReturn(ApiResponse.ok(List.of(hd)));
        when(deTaiClient.getDeTaiByMa("DT04")).thenReturn(ApiResponse.ok(dt));
        when(storageClient.getHoSoStatus("DT04")).thenReturn(ApiResponse.ok(docOk));

        NhapDiemRequest invalidType = new NhapDiemRequest("DT04", "GV001", "TS. Hùng", "TUY_Y", 8.0, "");
        assertThrows(IllegalArgumentException.class,
                () -> gradingService.nhapDiem(invalidType, "GIANG_VIEN", "GV001", "TS. Hùng"));

        when(diemRepository.existsByMaDeTaiAndMaGvAndLoaiDiem("DT04", "GV001", "BAO_VE")).thenReturn(true);
        NhapDiemRequest dupReq = new NhapDiemRequest("DT04", "GV001", "TS. Hùng", "BAO_VE", 8.0, "");
        assertThrows(IllegalArgumentException.class,
                () -> gradingService.nhapDiem(dupReq, "GIANG_VIEN", "GV001", "TS. Hùng"));
    }

    @Test
    void xoaDiemEnforcesSeparationOfDutiesAndBlocksClosedTopics() {
        Diem d = new Diem("DT04", "GV001", "TS. Hùng", "BAO_VE", 1.0, "");
        d.setId(6L);
        DeTaiClientDTO openTopic = new DeTaiClientDTO("DT04", "GV002", "DA_DUYET", null);
        HoiDongClientDTO hd = new HoiDongClientDTO("HD03", "BAO_VE_CHINH_THUC",
                List.of(new ThanhVienHoiDongClientDTO("GV001", null)),
                List.of(new PhanCongDeTaiClientDTO("DT04")));

        when(diemRepository.findById(6L)).thenReturn(Optional.of(d));
        when(deTaiClient.getDeTaiByMa("DT04")).thenReturn(ApiResponse.ok(openTopic));
        when(councilClient.getAllHoiDong()).thenReturn(ApiResponse.ok(List.of(hd)));

        assertThrows(SecurityException.class, () -> gradingService.xoaDiem(6L, "ADMIN", "ADMIN01"));
        assertThrows(SecurityException.class, () -> gradingService.xoaDiem(6L, "QUAN_LY", "QL01"));

        gradingService.xoaDiem(6L, "GIANG_VIEN", "GV001");
        verify(diemRepository).delete(d);

        when(deTaiClient.getDeTaiByMa("DT04")).thenReturn(ApiResponse.ok(new DeTaiClientDTO("DT04", "GV002", "DA_NGHIEM_THU", null)));
        assertThrows(IllegalStateException.class, () -> gradingService.xoaDiem(6L, "GIANG_VIEN", "GV001"));
    }

    @Test
    void tinhDiemTrungBinhHandlesEmptyList() {
        when(diemRepository.findByMaDeTai("DT99")).thenReturn(Collections.emptyList());
        DiemTrungBinhDTO avg = gradingService.tinhDiemTrungBinh("DT99", null);
        assertEquals(0.0, avg.diemTrungBinh());
        assertEquals("CHUA_CHAM", avg.xepLoai());
    }
}
