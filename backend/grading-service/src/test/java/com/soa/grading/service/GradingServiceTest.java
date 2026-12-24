package com.soa.grading.service;

import com.soa.grading.client.CouncilClient;
import com.soa.grading.client.DeTaiClient;
import com.soa.grading.client.StorageClient;
import com.soa.grading.dto.ApiResponse;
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
    void nhapDiemRejectsOutOfRangeScore() {
        NhapDiemRequest req = new NhapDiemRequest();
        req.setMaDeTai("DT01");
        req.setMaGv("GV001");
        req.setDiemSo(10.5);

        assertThrows(IllegalArgumentException.class,
                () -> gradingService.nhapDiem(req, "GIANG_VIEN", "GV001", "TS. Hùng"));
    }

    @Test
    void nhapDiemRejectsUnassignedLecturer() {
        HoiDongClientDTO hd = new HoiDongClientDTO();
        hd.setMaHoiDong("HD01");
        hd.setLoaiHoiDong("BAO_VE_CHINH_THUC");
        ThanhVienHoiDongClientDTO tv = new ThanhVienHoiDongClientDTO();
        tv.setMaGv("GV001");
        PhanCongDeTaiClientDTO pc = new PhanCongDeTaiClientDTO();
        pc.setMaDeTai("DT01");
        hd.setThanhVienList(List.of(tv));
        hd.setDeTaiList(List.of(pc));

        DeTaiClientDTO dt = new DeTaiClientDTO();
        dt.setMaDeTai("DT01");
        dt.setMaGvhd("GV001");
        dt.setTrangThai("DA_DUYET");

        HoSoStatusClientDTO docOk = new HoSoStatusClientDTO();
        docOk.setMaDeTai("DT01");
        docOk.setHasBaoCaoNghiemThu(true);

        when(councilClient.getAllHoiDong()).thenReturn(ApiResponse.ok(List.of(hd)));
        when(deTaiClient.getDeTaiByMa("DT01")).thenReturn(ApiResponse.ok(dt));
        when(storageClient.getHoSoStatus("DT01")).thenReturn(ApiResponse.ok(docOk));

        NhapDiemRequest req = new NhapDiemRequest("DT01", "GV999", "Fake", "BAO_VE", 9.0, "Ok");
        assertThrows(SecurityException.class, () ->
                gradingService.nhapDiem(req, "GIANG_VIEN", "GV999", "Giảng viên ngoài"));

        assertThrows(SecurityException.class, () ->
                gradingService.nhapDiem(req, "ADMIN", "ADMIN01", "Quản trị viên"));
        assertThrows(SecurityException.class, () ->
                gradingService.nhapDiem(req, "QUAN_LY", "QL01", "Quản lý"));

        NhapDiemRequest gvhdSelfReq = new NhapDiemRequest("DT01", "GV001", "TS. Hùng", "BAO_VE", 9.5, "Self");
        assertThrows(SecurityException.class, () ->
                gradingService.nhapDiem(gvhdSelfReq, "GIANG_VIEN", "GV001", "TS. Hùng"));
    }

    @Test
    void nhapDiemAllowsAssignedCouncilMemberAndPreventsSpoofing() {
        HoiDongClientDTO hd = new HoiDongClientDTO();
        hd.setMaHoiDong("HD01");
        hd.setLoaiHoiDong("BAO_VE_CHINH_THUC");
        ThanhVienHoiDongClientDTO tv = new ThanhVienHoiDongClientDTO();
        tv.setMaGv("GV002");
        PhanCongDeTaiClientDTO pc = new PhanCongDeTaiClientDTO();
        pc.setMaDeTai("DT01");
        hd.setThanhVienList(List.of(tv));
        hd.setDeTaiList(List.of(pc));

        DeTaiClientDTO dt = new DeTaiClientDTO();
        dt.setMaDeTai("DT01");
        dt.setMaGvhd("GV001");
        dt.setTrangThai("DA_DUYET");

        HoSoStatusClientDTO docOk = new HoSoStatusClientDTO();
        docOk.setMaDeTai("DT01");
        docOk.setHasBaoCaoNghiemThu(true);

        when(councilClient.getAllHoiDong()).thenReturn(ApiResponse.ok(List.of(hd)));
        when(deTaiClient.getDeTaiByMa("DT01")).thenReturn(ApiResponse.ok(dt));
        when(storageClient.getHoSoStatus("DT01")).thenReturn(ApiResponse.ok(docOk));
        when(diemRepository.existsByMaDeTaiAndMaGvAndLoaiDiem("DT01", "GV002", "BAO_VE")).thenReturn(false);
        when(diemRepository.save(any(Diem.class))).thenAnswer(inv -> inv.getArgument(0));

        NhapDiemRequest req = new NhapDiemRequest("DT01", "GV001", "Spoofed Name", "BAO_VE", 8.5, "Tot");
        DiemDTO dto = gradingService.nhapDiem(req, "GIANG_VIEN", "GV002", "PGS.TS. Trần Thị Lan");

        assertEquals("GV002", dto.getMaGv());
        assertEquals("PGS.TS. Trần Thị Lan", dto.getTenGv());
    }

    @Test
    void nhapDiemBlocksDefenseGradeOnUnapprovedTopic() {
        HoiDongClientDTO hd = new HoiDongClientDTO();
        hd.setMaHoiDong("HD01");
        hd.setLoaiHoiDong("DE_CUONG");
        ThanhVienHoiDongClientDTO tv = new ThanhVienHoiDongClientDTO();
        tv.setMaGv("GV001");
        PhanCongDeTaiClientDTO pc = new PhanCongDeTaiClientDTO();
        pc.setMaDeTai("DT02");
        hd.setThanhVienList(List.of(tv));
        hd.setDeTaiList(List.of(pc));

        DeTaiClientDTO pending = new DeTaiClientDTO();
        pending.setMaDeTai("DT02");
        pending.setMaGvhd("GV002");
        pending.setTrangThai("CHO_DUYET");

        HoSoStatusClientDTO missingProposal = new HoSoStatusClientDTO();
        missingProposal.setMaDeTai("DT02");
        missingProposal.setHasThuyetMinh(false);

        when(councilClient.getAllHoiDong()).thenReturn(ApiResponse.ok(List.of(hd)));
        when(deTaiClient.getDeTaiByMa("DT02")).thenReturn(ApiResponse.ok(pending));
        when(storageClient.getHoSoStatus("DT02")).thenReturn(ApiResponse.ok(missingProposal));

        NhapDiemRequest defenseReq = new NhapDiemRequest("DT02", "GV001", "TS. Hùng", "BAO_VE", 8.0, "Ok");
        assertThrows(IllegalStateException.class,
                () -> gradingService.nhapDiem(defenseReq, "GIANG_VIEN", "GV001", "TS. Hùng"));

        NhapDiemRequest outlineReq = new NhapDiemRequest("DT02", "GV001", "TS. Hùng", "DE_CUONG", 8.5, "Đạt");
        assertThrows(IllegalStateException.class,
                () -> gradingService.nhapDiem(outlineReq, "GIANG_VIEN", "GV001", "TS. Hùng"));

        HoSoStatusClientDTO hasProposal = new HoSoStatusClientDTO();
        hasProposal.setMaDeTai("DT02");
        hasProposal.setHasThuyetMinh(true);
        when(storageClient.getHoSoStatus("DT02")).thenReturn(ApiResponse.ok(hasProposal));
        when(diemRepository.existsByMaDeTaiAndMaGvAndLoaiDiem("DT02", "GV001", "DE_CUONG")).thenReturn(false);
        when(diemRepository.save(any(Diem.class))).thenAnswer(inv -> inv.getArgument(0));
        DiemDTO saved = gradingService.nhapDiem(outlineReq, "GIANG_VIEN", "GV001", "TS. Hùng");
        assertEquals("DE_CUONG", saved.getLoaiDiem());

        pending.setTrangThai("DA_DUYET");
        assertThrows(IllegalStateException.class,
                () -> gradingService.nhapDiem(outlineReq, "GIANG_VIEN", "GV001", "TS. Hùng"));
    }

    @Test
    void tinhDiemTrungBinhComputesAverageAndRank() {
        Diem d1 = new Diem("DT01", "GV001", "GV 1", "DE_CUONG", 8.0, "Tot");
        Diem d2 = new Diem("DT01", "GV002", "GV 2", "DE_CUONG", 9.0, "Xuat sac");

        when(diemRepository.findByMaDeTai("DT01")).thenReturn(List.of(d1, d2));

        DiemTrungBinhDTO avg = gradingService.tinhDiemTrungBinh("DT01");
        assertEquals(8.5, avg.getDiemTrungBinh());
        assertEquals("GIOI", avg.getXepLoai());
        assertEquals(2, avg.getSoLuongGiangVienCham());
    }

    @Test
    void tinhDiemTrungBinhPrefersDefenseScoresOverOutlineScores() {
        Diem outline = new Diem("DT04", "GV002", "GV 2", "DE_CUONG", 8.5, "Tot");
        Diem defense = new Diem("DT04", "GV001", "GV 1", "BAO_VE", 1.0, "Chua dat");

        when(diemRepository.findByMaDeTai("DT04")).thenReturn(List.of(outline, defense));

        DiemTrungBinhDTO avg = gradingService.tinhDiemTrungBinh("DT04");
        assertEquals(1.0, avg.getDiemTrungBinh());
        assertEquals("KHONG_DAT", avg.getXepLoai());
        assertEquals(1, avg.getSoLuongGiangVienCham());

        DiemTrungBinhDTO outlineOnly = gradingService.tinhDiemTrungBinh("DT04", "DE_CUONG");
        assertEquals(8.5, outlineOnly.getDiemTrungBinh());
        assertEquals("GIOI", outlineOnly.getXepLoai());
        assertEquals(1, outlineOnly.getSoLuongGiangVienCham());

        DiemTrungBinhDTO defenseOnly = gradingService.tinhDiemTrungBinh("DT04", "BAO_VE");
        assertEquals(1.0, defenseOnly.getDiemTrungBinh());
        assertEquals("KHONG_DAT", defenseOnly.getXepLoai());
        assertEquals(1, defenseOnly.getSoLuongGiangVienCham());
    }

    @Test
    void nhapDiemRejectsInvalidLoaiDiemAndDuplicates() {
        HoiDongClientDTO hd = new HoiDongClientDTO();
        hd.setMaHoiDong("HD03");
        hd.setLoaiHoiDong("BAO_VE_CHINH_THUC");
        ThanhVienHoiDongClientDTO tv = new ThanhVienHoiDongClientDTO();
        tv.setMaGv("GV001");
        PhanCongDeTaiClientDTO pc = new PhanCongDeTaiClientDTO();
        pc.setMaDeTai("DT04");
        hd.setThanhVienList(List.of(tv));
        hd.setDeTaiList(List.of(pc));

        DeTaiClientDTO dt = new DeTaiClientDTO();
        dt.setMaDeTai("DT04");
        dt.setMaGvhd("GV002");
        dt.setTrangThai("DA_DUYET");

        HoSoStatusClientDTO docOk = new HoSoStatusClientDTO();
        docOk.setMaDeTai("DT04");
        docOk.setHasBaoCaoNghiemThu(true);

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
        DeTaiClientDTO openTopic = new DeTaiClientDTO();
        openTopic.setMaDeTai("DT04");
        openTopic.setMaGvhd("GV002");
        openTopic.setTrangThai("DA_DUYET");

        HoiDongClientDTO hd = new HoiDongClientDTO();
        hd.setMaHoiDong("HD03");
        hd.setLoaiHoiDong("BAO_VE_CHINH_THUC");
        ThanhVienHoiDongClientDTO tv = new ThanhVienHoiDongClientDTO();
        tv.setMaGv("GV001");
        PhanCongDeTaiClientDTO pc = new PhanCongDeTaiClientDTO();
        pc.setMaDeTai("DT04");
        hd.setThanhVienList(List.of(tv));
        hd.setDeTaiList(List.of(pc));

        when(diemRepository.findById(6L)).thenReturn(java.util.Optional.of(d));
        when(deTaiClient.getDeTaiByMa("DT04")).thenReturn(ApiResponse.ok(openTopic));
        when(councilClient.getAllHoiDong()).thenReturn(ApiResponse.ok(List.of(hd)));

        assertThrows(SecurityException.class, () -> gradingService.xoaDiem(6L, "ADMIN", "ADMIN01"));
        assertThrows(SecurityException.class, () -> gradingService.xoaDiem(6L, "QUAN_LY", "QL01"));

        gradingService.xoaDiem(6L, "GIANG_VIEN", "GV001");
        verify(diemRepository).delete(d);

        openTopic.setTrangThai("DA_NGHIEM_THU");
        assertThrows(IllegalStateException.class, () -> gradingService.xoaDiem(6L, "GIANG_VIEN", "GV001"));
    }

    @Test
    void tinhDiemTrungBinhHandlesEmptyList() {
        when(diemRepository.findByMaDeTai("DT99")).thenReturn(Collections.emptyList());

        DiemTrungBinhDTO avg = gradingService.tinhDiemTrungBinh("DT99");
        assertEquals(0.0, avg.getDiemTrungBinh());
        assertEquals("CHUA_CHAM", avg.getXepLoai());
    }
}
