package com.soa.detai.service;

import com.soa.common.dto.ApiResponse;
import com.soa.detai.client.CouncilClient;
import com.soa.detai.client.GradingClient;
import com.soa.detai.client.StorageClient;
import com.soa.detai.client.UserClient;
import com.soa.detai.config.RedisCacheConfig;
import com.soa.detai.dto.DeTaiDTOs.*;
import com.soa.detai.entity.DangKy;
import com.soa.detai.entity.DeTai;
import com.soa.detai.repository.DangKyRepository;
import com.soa.detai.repository.DeTaiRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.nio.ByteBuffer;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DeTaiServiceTest {

    @Mock private DeTaiRepository deTaiRepository;
    @Mock private DangKyRepository dangKyRepository;
    @Mock private UserClient userClient;
    @Mock private GradingClient gradingClient;
    @Mock private StorageClient storageClient;
    @Mock private CouncilClient councilClient;

    private DeTaiService deTaiService;

    @BeforeEach
    void setUp() {
        deTaiService = new DeTaiService(
                deTaiRepository, dangKyRepository, userClient, gradingClient, storageClient, councilClient,
                null, null);
    }

    @Test
    void dangKyDeTaiCreatesPendingRequestAndRequiresApproval() {
        DeTai dt = new DeTai();
        dt.setMaDeTai("DT01");
        dt.setTenDeTai("Nghiên cứu IoT");
        dt.setLinhVuc("Công nghệ thông tin");
        dt.setMoTa("Mô tả chi tiết đề tài");
        dt.setMaGvhd("GV001");
        dt.setTenGvhd("TS. Nguyễn Văn Hùng");
        dt.setKinhPhiDuKien(15000000.0);
        dt.setSoLuongHienTai(1);
        dt.setSoLuongToiDa(3);

        when(deTaiRepository.findByMaDeTai("DT01")).thenReturn(Optional.of(dt));
        when(dangKyRepository.findByMaSvAndMaDeTai("SV002", "DT01")).thenReturn(Optional.empty());
        when(dangKyRepository.findByMaSv("SV002")).thenReturn(List.of());
        when(userClient.getSinhVienByMa("SV002"))
                .thenReturn(ApiResponse.ok(new SinhVienClientDTO("SV002", "SV B", "CNTT", "CNTT", "b@qnu.edu.vn", "DANG_HOC")));
        when(dangKyRepository.save(any(DangKy.class))).thenAnswer(inv -> {
            DangKy saved = inv.getArgument(0);
            saved.setId(99L);
            return saved;
        });

        DangKyDTO res = deTaiService.dangKyDeTai(new DangKyRequest("DT01", "SV002"));
        assertEquals("SV002", res.maSv());
        assertEquals("CHO_DUYET", res.trangThai());
        assertEquals(1, dt.getSoLuongHienTai());

        DangKy pending = new DangKy();
        pending.setId(99L);
        pending.setMaDeTai("DT01");
        pending.setMaSv("SV002");
        pending.setTrangThai("CHO_DUYET");
        when(dangKyRepository.findById(99L)).thenReturn(Optional.of(pending));

        assertThrows(SecurityException.class,
                () -> deTaiService.duyetThanhVien("DT01", 99L, true, "SINH_VIEN", "SV003"));

        deTaiService.duyetThanhVien("DT01", 99L, true, "GIANG_VIEN", "GV001");
        assertEquals("XAC_NHAN", pending.getTrangThai());
        assertEquals(2, dt.getSoLuongHienTai());
    }

    @Test
    void dangKyDeTaiBlockedWhenStudentHasUnfinishedTopic() {
        DeTai target = new DeTai();
        target.setMaDeTai("DT02");
        target.setTenDeTai("Đề tài 02");
        target.setLinhVuc("Trí tuệ nhân tạo");
        target.setMoTa("Mô tả đề tài 02");
        target.setMaGvhd("GV002");
        target.setTenGvhd("PGS.TS. Trần Thị Lan");
        target.setKinhPhiDuKien(18000000.0);
        target.setTrangThai("DA_DUYET");
        target.setSoLuongHienTai(1);
        target.setSoLuongToiDa(3);

        DeTai active = new DeTai();
        active.setMaDeTai("DT01");
        active.setTrangThai("DANG_THUC_HIEN");

        DangKy existingReg = new DangKy();
        existingReg.setMaDeTai("DT01");
        existingReg.setMaSv("SV002");
        existingReg.setTrangThai("XAC_NHAN");

        when(deTaiRepository.findByMaDeTai("DT02")).thenReturn(Optional.of(target));
        when(dangKyRepository.findByMaSvAndMaDeTai("SV002", "DT02")).thenReturn(Optional.empty());
        when(dangKyRepository.findByMaSv("SV002")).thenReturn(List.of(existingReg));
        when(deTaiRepository.findByMaDeTaiIn(any())).thenReturn(List.of(active));

        assertThrows(IllegalStateException.class, () -> deTaiService.dangKyDeTai(new DangKyRequest("DT02", "SV002")));
    }

    @Test
    void huyDangKyThrowsSecurityExceptionOnIdor() {
        DangKy dk = new DangKy();
        dk.setId(10L);
        dk.setMaDeTai("DT01");
        dk.setMaSv("SV001");
        when(dangKyRepository.findById(10L)).thenReturn(Optional.of(dk));

        assertThrows(SecurityException.class, () -> deTaiService.huyDangKy(10L, "SINH_VIEN", "SV999"));
        verify(dangKyRepository, never()).delete(any());
    }

    @Test
    void phanCongDaiDienByAssignedAdvisorUpdatesRepresentative() {
        DeTai dt = new DeTai();
        dt.setMaDeTai("DT01");
        dt.setMaGvhd("GV001");
        dt.setMaSvChuNhiem("SV001");

        DangKy dk1 = new DangKy();
        dk1.setId(1L); dk1.setMaDeTai("DT01"); dk1.setMaSv("SV001"); dk1.setVaiTroThanhVien("CHU_NHIEM"); dk1.setTrangThai("XAC_NHAN");
        DangKy dk2 = new DangKy();
        dk2.setId(2L); dk2.setMaDeTai("DT01"); dk2.setMaSv("SV002"); dk2.setVaiTroThanhVien("THANH_VIEN"); dk2.setTrangThai("XAC_NHAN");

        when(deTaiRepository.findByMaDeTai("DT01")).thenReturn(Optional.of(dt));
        when(dangKyRepository.findByMaDeTai("DT01")).thenReturn(List.of(dk1, dk2));
        when(deTaiRepository.save(any(DeTai.class))).thenAnswer(inv -> inv.getArgument(0));

        DeTaiDTO result = deTaiService.phanCongDaiDien("DT01", "SV002", "GIANG_VIEN", "GV001");
        assertEquals("THANH_VIEN", dk1.getVaiTroThanhVien());
        assertEquals("DAI_DIEN", dk2.getVaiTroThanhVien());
        assertEquals("SV002", result.maSvChuNhiem);

        assertThrows(SecurityException.class, () -> deTaiService.phanCongDaiDien("DT01", "SV002", "GIANG_VIEN", "GV999"));
        assertThrows(SecurityException.class, () -> deTaiService.phanCongDaiDien("DT01", "SV002", "SINH_VIEN", "SV001"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void timKiemDeTaiUsesDatabasePagination() {
        DeTai dt1 = new DeTai();
        dt1.setMaDeTai("DT01");
        dt1.setTenDeTai("Nghiên cứu ứng dụng IoT");
        dt1.setLinhVuc("Công nghệ phần mềm");
        dt1.setMaKhoa("CNTT");
        dt1.setTenGvhd("TS. Nguyễn Văn Hùng");

        when(deTaiRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(dt1)));
        when(dangKyRepository.findByMaDeTaiIn(any())).thenReturn(List.of());

        PageResult<DeTaiDTO> res = deTaiService.timKiemDeTai("iot", null, null, "CNTT", 0, 10, "QUAN_LY");
        assertEquals(1, res.totalElements);
        assertEquals("DT01", res.content.get(0).maDeTai);
        assertEquals("CNTT", res.content.get(0).maKhoa);
    }

    @Test
    void xetDuyetThuyetMinhRequiresCouncilProposalAndQuorum() {
        DeTai dt = new DeTai();
        dt.setMaDeTai("DT02");
        dt.setMaGvhd("GV002");
        dt.setTrangThai("CHO_DUYET");

        when(deTaiRepository.findByMaDeTai("DT02")).thenReturn(Optional.of(dt));
        when(councilClient.getAllHoiDong()).thenReturn(ApiResponse.ok(List.of()));
        assertThrows(SecurityException.class,
                () -> deTaiService.xetDuyetThuyetMinh("DT02", true, null, "GIANG_VIEN", "GV001"));

        HoiDongClientDTO proposalCouncil = new HoiDongClientDTO("HD01", "DE_CUONG",
                List.of(new ThanhVienHoiDongClientDTO("GV001", "CHU_TICH"),
                        new ThanhVienHoiDongClientDTO("GV003", "UY_VIEN")),
                List.of(new PhanCongDeTaiClientDTO("DT02")));
        when(councilClient.getAllHoiDong()).thenReturn(ApiResponse.ok(List.of(proposalCouncil)));
        when(storageClient.getHoSoStatus("DT02"))
                .thenReturn(ApiResponse.ok(new HoSoStatusClientDTO("DT02", false, false, false, 0, 0, 0)));
        assertThrows(IllegalStateException.class,
                () -> deTaiService.xetDuyetThuyetMinh("DT02", true, null, "GIANG_VIEN", "GV001"));

        when(storageClient.getHoSoStatus("DT02"))
                .thenReturn(ApiResponse.ok(new HoSoStatusClientDTO("DT02", true, false, false, 1, 0, 0)));
        when(gradingClient.getDiemByDeTai("DT02"))
                .thenReturn(ApiResponse.ok(List.of(new DiemClientDTO(1L, "DT02", "GV001", "DE_CUONG", 4.5))));
        assertThrows(IllegalStateException.class,
                () -> deTaiService.xetDuyetThuyetMinh("DT02", false, "Chưa đủ quorum", "GIANG_VIEN", "GV001"));

        when(gradingClient.getDiemByDeTai("DT02")).thenReturn(ApiResponse.ok(List.of(
                new DiemClientDTO(1L, "DT02", "GV001", "DE_CUONG", 4.5),
                new DiemClientDTO(2L, "DT02", "GV003", "DE_CUONG", 4.0))));
        when(deTaiRepository.save(any(DeTai.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThrows(IllegalStateException.class,
                () -> deTaiService.xetDuyetThuyetMinh("DT02", true, null, "GIANG_VIEN", "GV001"));
        DeTaiDTO rejected = deTaiService.xetDuyetThuyetMinh("DT02", false, "Mục tiêu chưa rõ ràng", "GIANG_VIEN", "GV001");
        assertEquals("TU_CHOI", rejected.trangThai);
        assertEquals("Mục tiêu chưa rõ ràng", rejected.lyDoTuChoi);

        dt.setTrangThai("CHO_DUYET");
        when(gradingClient.getDiemByDeTai("DT02")).thenReturn(ApiResponse.ok(List.of(
                new DiemClientDTO(3L, "DT02", "GV001", "DE_CUONG", 8.0),
                new DiemClientDTO(4L, "DT02", "GV003", "DE_CUONG", 8.5))));
        assertThrows(IllegalStateException.class,
                () -> deTaiService.xetDuyetThuyetMinh("DT02", false, "Không lý do", "GIANG_VIEN", "GV001"));
        DeTaiDTO accepted = deTaiService.xetDuyetThuyetMinh("DT02", true, null, "GIANG_VIEN", "GV001");
        assertEquals("DA_DUYET", accepted.trangThai);
        assertNull(accepted.lyDoTuChoi);

        dt.setTrangThai("CHO_DUYET");
        assertThrows(SecurityException.class,
                () -> deTaiService.xetDuyetThuyetMinh("DT02", true, null, "GIANG_VIEN", "GV002"));
    }

    @Test
    void nopBaoCaoAndNghiemThuRequireCompletedReportCouncilAndDefenseGrade() {
        DeTai dt = new DeTai();
        dt.setMaDeTai("DT03");
        dt.setMaSvChuNhiem("SV003");
        dt.setMaGvhd("GV001");
        dt.setTrangThai("DANG_THUC_HIEN");

        when(deTaiRepository.findByMaDeTai("DT03")).thenReturn(Optional.of(dt));
        when(storageClient.getHoSoStatus("DT03"))
                .thenReturn(ApiResponse.ok(new HoSoStatusClientDTO("DT03", true, false, false, 1, 0, 0)));
        assertThrows(IllegalStateException.class,
                () -> deTaiService.nopBaoCaoNghiemThu("DT03", "SINH_VIEN", "SV003"));

        when(storageClient.getHoSoStatus("DT03"))
                .thenReturn(ApiResponse.ok(new HoSoStatusClientDTO("DT03", true, true, true, 1, 1, 1)));
        when(deTaiRepository.save(any(DeTai.class))).thenAnswer(inv -> inv.getArgument(0));
        DeTaiDTO submitted = deTaiService.nopBaoCaoNghiemThu("DT03", "SINH_VIEN", "SV003");
        assertEquals("CHO_NGHIEM_THU", submitted.trangThai);

        HoiDongClientDTO defenseCouncil = new HoiDongClientDTO("HD02", "BAO_VE_CHINH_THUC",
                List.of(new ThanhVienHoiDongClientDTO("GV002", "CHU_TICH"),
                        new ThanhVienHoiDongClientDTO("GV003", "UY_VIEN")),
                List.of(new PhanCongDeTaiClientDTO("DT03")));
        when(councilClient.getAllHoiDong()).thenReturn(ApiResponse.ok(List.of(defenseCouncil)));

        when(gradingClient.getDiemByDeTai("DT03")).thenReturn(ApiResponse.ok(List.of(
                new DiemClientDTO(1L, "DT03", "GV002", "BAO_VE", 3.5),
                new DiemClientDTO(2L, "DT03", "GV003", "BAO_VE", 4.0))));
        assertThrows(IllegalStateException.class, () -> deTaiService.nghiemThuDeTai("DT03", "GIANG_VIEN", "GV002"));

        when(gradingClient.getDiemByDeTai("DT03"))
                .thenReturn(ApiResponse.ok(List.of(new DiemClientDTO(3L, "DT03", "GV002", "BAO_VE", 8.5))));
        assertThrows(IllegalStateException.class, () -> deTaiService.nghiemThuDeTai("DT03", "GIANG_VIEN", "GV002"));

        when(gradingClient.getDiemByDeTai("DT03")).thenReturn(ApiResponse.ok(List.of(
                new DiemClientDTO(3L, "DT03", "GV002", "BAO_VE", 8.5),
                new DiemClientDTO(4L, "DT03", "GV003", "BAO_VE", 9.0))));
        DeTaiDTO acceptedDefense = deTaiService.nghiemThuDeTai("DT03", "GIANG_VIEN", "GV002");
        assertEquals("DA_NGHIEM_THU", acceptedDefense.trangThai);
    }

    @Test
    void separationOfDutiesIdorAndQuotaAreEnforced() {
        DeTai cnttTopic = new DeTai();
        cnttTopic.setMaDeTai("DT50");
        cnttTopic.setMaKhoa("CNTT");
        cnttTopic.setMaGvhd("GV001");
        cnttTopic.setTrangThai("CHO_DUYET");
        when(deTaiRepository.findByMaDeTai("DT50")).thenReturn(Optional.of(cnttTopic));

        assertThrows(SecurityException.class, () -> deTaiService.xetDuyetThuyetMinh("DT50", true, null, "ADMIN", "ADMIN01"));
        assertThrows(SecurityException.class, () -> deTaiService.xetDuyetThuyetMinh("DT50", true, null, "GIANG_VIEN", "GV001"));

        TaoDeTaiRequest spoofReq = new TaoDeTaiRequest(null, "Fake", "Desc", "CNTT", 15000000.0, "SV999", "GV001", "GV", null, null, "CNTT", null, 3);
        assertThrows(SecurityException.class, () -> deTaiService.createDeTai(spoofReq, "SINH_VIEN", "SV001", "CNTT"));

        TaoDeTaiRequest overQuota = new TaoDeTaiRequest(null, "Over", "Desc", "CNTT", 15000000.0, null, "GV001", "GV", null, null, null, null, 6);
        assertThrows(IllegalArgumentException.class, () -> deTaiService.createDeTai(overQuota, null, null, null));
    }

    @Test
    void createDeTaiAutoGeneratesCodeAndKickMemberWorks() {
        DeTai existing = new DeTai();
        existing.setMaDeTai("DT03");
        when(deTaiRepository.findAll()).thenReturn(List.of(existing));
        when(deTaiRepository.existsByMaDeTai("DT04")).thenReturn(false);
        when(deTaiRepository.save(any(DeTai.class))).thenAnswer(inv -> inv.getArgument(0));

        TaoDeTaiRequest req = new TaoDeTaiRequest(null, "Đề tài tự động mã", "Mô tả chi tiết", "AI",
                15000000.0, null, "GV001", "TS. Nguyễn Văn Hùng", null, null, null, null, 3);
        DeTaiDTO created = deTaiService.createDeTai(req, null, null, null);
        assertEquals("DT04", created.maDeTai);

        TaoDeTaiRequest incompleteReq = new TaoDeTaiRequest(null, "Thiếu GVHD", null, "CNTT", null, null, null, null, null, null, null, null, null);
        assertThrows(IllegalArgumentException.class, () -> deTaiService.createDeTai(incompleteReq, null, null, null));

        DeTai dt = new DeTai();
        dt.setMaDeTai("DT01"); dt.setMaGvhd("GV001"); dt.setMaSvChuNhiem("SV001"); dt.setSoLuongHienTai(2);
        DangKy member = new DangKy();
        member.setId(5L); member.setMaDeTai("DT01"); member.setMaSv("SV002"); member.setVaiTroThanhVien("THANH_VIEN"); member.setTrangThai("XAC_NHAN");

        when(deTaiRepository.findByMaDeTai("DT01")).thenReturn(Optional.of(dt));
        when(dangKyRepository.findById(5L)).thenReturn(Optional.of(member));
        assertThrows(SecurityException.class, () -> deTaiService.kickThanhVien("DT01", 5L, "SINH_VIEN", "SV009"));

        deTaiService.kickThanhVien("DT01", 5L, "GIANG_VIEN", "GV001");
        assertEquals(1, dt.getSoLuongHienTai());
        verify(dangKyRepository).delete(member);
    }

    @Test
    void scheduledCancel24hCanBeRevertedAndPendingCancelIsImmediate() {
        DeTai pendingTopic = new DeTai();
        pendingTopic.setMaDeTai("DT09");
        pendingTopic.setMaSvChuNhiem("SV001");
        pendingTopic.setTrangThai("CHO_DUYET");
        when(deTaiRepository.findByMaDeTai("DT09")).thenReturn(Optional.of(pendingTopic));
        when(deTaiRepository.save(any(DeTai.class))).thenAnswer(inv -> inv.getArgument(0));

        DeTaiDTO immediateCancel = deTaiService.huyDeTai("DT09", "SINH_VIEN", "SV001");
        assertEquals("DA_HUY", immediateCancel.trangThai);
        assertNull(immediateCancel.huyHenLuc);

        assertThrows(SecurityException.class, () -> deTaiService.deleteDeTai("DT09", "SINH_VIEN", "SV999"));
        deTaiService.deleteDeTai("DT09", "SINH_VIEN", "SV001");
        verify(dangKyRepository).deleteByMaDeTai("DT09");
        verify(deTaiRepository).delete(pendingTopic);

        DeTai approvedTopic = new DeTai();
        approvedTopic.setMaDeTai("DT10");
        approvedTopic.setMaGvhd("GV001");
        approvedTopic.setTrangThai("DA_DUYET");
        when(deTaiRepository.findByMaDeTai("DT10")).thenReturn(Optional.of(approvedTopic));

        DeTaiDTO pendingCancel = deTaiService.huyDeTai("DT10", "GIANG_VIEN", "GV001");
        assertEquals("CHO_HUY", pendingCancel.trangThai);
        assertEquals("DA_DUYET", pendingCancel.trangThaiTruocHuy);
        assertNotNull(pendingCancel.huyHenLuc);

        DeTaiDTO reverted = deTaiService.boHuyDeTai("DT10", "GIANG_VIEN", "GV001");
        assertEquals("DA_DUYET", reverted.trangThai);
        assertNull(reverted.huyHenLuc);
    }

    @Test
    void lecturerTopicStartsWithZeroMembersAndAutoPromotesFirstApprovedStudent() {
        when(deTaiRepository.findAll()).thenReturn(List.of());
        when(deTaiRepository.existsByMaDeTai("DT01")).thenReturn(false);
        when(deTaiRepository.findByMaGvhd("GV001")).thenReturn(List.of());
        when(deTaiRepository.save(any(DeTai.class))).thenAnswer(inv -> inv.getArgument(0));

        TaoDeTaiRequest req = new TaoDeTaiRequest(null, "IoT Nông nghiệp", "Giảng viên đề xuất", "IoT",
                15000000.0, null, "GV999", "TS. Hùng", null, null, null, "SINH_VIEN", 5);
        DeTaiDTO created = deTaiService.createDeTai(req, "GIANG_VIEN", "GV001", "CNTT");
        assertEquals("GV001", created.maGvhd);
        assertEquals(0, created.soLuongHienTai);
        assertNull(created.maSvChuNhiem);

        DeTai persisted = new DeTai();
        persisted.setMaDeTai("DT01"); persisted.setMaGvhd("GV001"); persisted.setTrangThai("CHO_DUYET");
        persisted.setSoLuongHienTai(0); persisted.setSoLuongToiDa(5);

        DangKy pending = new DangKy();
        pending.setId(99L); pending.setMaDeTai("DT01"); pending.setMaSv("SV004");
        pending.setVaiTroThanhVien("THANH_VIEN"); pending.setTrangThai("CHO_DUYET");

        when(deTaiRepository.findByMaDeTai("DT01")).thenReturn(Optional.of(persisted));
        when(dangKyRepository.findById(99L)).thenReturn(Optional.of(pending));
        when(dangKyRepository.findByMaSv("SV004")).thenReturn(List.of(pending));
        when(dangKyRepository.save(any(DangKy.class))).thenAnswer(inv -> inv.getArgument(0));

        DeTaiDTO afterApprove = deTaiService.duyetThanhVien("DT01", 99L, true, "GIANG_VIEN", "GV001");
        assertEquals(1, afterApprove.soLuongHienTai);
        assertEquals("SV004", afterApprove.maSvChuNhiem);
        assertEquals("CHU_NHIEM", pending.getVaiTroThanhVien());
    }

    @Test
    @SuppressWarnings("unchecked")
    void redisCacheSerializerRoundTripsCachedDeTaiList() {
        var pair = new RedisCacheConfig().redisCacheConfiguration().getValueSerializationPair();
        DeTaiDTO dto = new DeTaiDTO();
        dto.maDeTai = "DT01";
        dto.tenDeTai = "Test Redis";
        dto.ngayTao = LocalDateTime.of(2026, 4, 1, 10, 0);
        dto.thanhVienList = new ArrayList<>(List.of(
                new ThanhVienDeTaiDTO(1L, "SV001", "Nguyen Van A", "K45", "CNTT", "a@qnu.edu.vn", "CHU_NHIEM", "XAC_NHAN", dto.ngayTao)));
        ArrayList<DeTaiDTO> list = new ArrayList<>(List.of(dto));

        ByteBuffer raw = pair.write(list);
        List<DeTaiDTO> restored = (List<DeTaiDTO>) pair.read(raw);
        assertEquals(1, restored.size());
        assertEquals("DT01", restored.get(0).maDeTai);
        assertEquals("SV001", restored.get(0).thanhVienList.get(0).maSv);
    }
}
