package com.soa.detai.service;

import com.soa.detai.client.CouncilClient;
import com.soa.detai.client.GradingClient;
import com.soa.detai.client.StorageClient;
import com.soa.detai.client.UserClient;
import com.soa.detai.dto.ApiResponse;
import com.soa.detai.dto.DeTaiDTOs.*;
import com.soa.detai.entity.DangKy;
import com.soa.detai.entity.DeTai;
import com.soa.detai.repository.DangKyRepository;
import com.soa.detai.repository.DeTaiRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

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

    @InjectMocks
    private DeTaiService deTaiService;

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

        SinhVienClientDTO sv = new SinhVienClientDTO();
        sv.setMaSv("SV002");
        sv.setTrangThai("DANG_HOC");

        when(deTaiRepository.findByMaDeTai("DT01")).thenReturn(Optional.of(dt));
        when(dangKyRepository.findByMaSvAndMaDeTai("SV002", "DT01")).thenReturn(Optional.empty());
        when(dangKyRepository.findByMaSv("SV002")).thenReturn(List.of());
        when(userClient.getSinhVienByMa("SV002")).thenReturn(ApiResponse.ok(sv));
        when(dangKyRepository.save(any(DangKy.class))).thenAnswer(inv -> {
            DangKy saved = inv.getArgument(0);
            saved.setId(99L);
            return saved;
        });

        DangKyRequest req = new DangKyRequest();
        req.setMaDeTai("DT01");
        req.setMaSv("SV002");

        DangKyDTO res = deTaiService.dangKyDeTai(req);
        assertEquals("SV002", res.getMaSv());
        assertEquals("CHO_DUYET", res.getTrangThai());
        assertEquals(1, dt.getSoLuongHienTai());

        DangKy pending = new DangKy();
        pending.setId(99L);
        pending.setMaDeTai("DT01");
        pending.setMaSv("SV002");
        pending.setTrangThai("CHO_DUYET");

        when(dangKyRepository.findById(99L)).thenReturn(Optional.of(pending));
        // Regular THANH_VIEN cannot approve
        assertThrows(SecurityException.class,
                () -> deTaiService.duyetThanhVien("DT01", 99L, true, "SINH_VIEN", "SV003"));

        // Advisor approves -> XAC_NHAN and member count increments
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
        when(deTaiRepository.findByMaDeTai("DT01")).thenReturn(Optional.of(active));

        DangKyRequest req = new DangKyRequest();
        req.setMaDeTai("DT02");
        req.setMaSv("SV002");

        assertThrows(IllegalStateException.class, () -> deTaiService.dangKyDeTai(req));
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
        dk1.setId(1L);
        dk1.setMaDeTai("DT01");
        dk1.setMaSv("SV001");
        dk1.setVaiTroThanhVien("CHU_NHIEM");
        dk1.setTrangThai("XAC_NHAN");

        DangKy dk2 = new DangKy();
        dk2.setId(2L);
        dk2.setMaDeTai("DT01");
        dk2.setMaSv("SV002");
        dk2.setVaiTroThanhVien("THANH_VIEN");
        dk2.setTrangThai("XAC_NHAN");

        when(deTaiRepository.findByMaDeTai("DT01")).thenReturn(Optional.of(dt));
        when(dangKyRepository.findByMaDeTai("DT01")).thenReturn(List.of(dk1, dk2));
        when(deTaiRepository.save(any(DeTai.class))).thenAnswer(inv -> inv.getArgument(0));

        DeTaiDTO result = deTaiService.phanCongDaiDien("DT01", "SV002", "GIANG_VIEN", "GV001");

        assertEquals("THANH_VIEN", dk1.getVaiTroThanhVien());
        assertEquals("DAI_DIEN", dk2.getVaiTroThanhVien());
        assertEquals("SV002", result.getMaSvChuNhiem());
    }

    @Test
    void phanCongDaiDienRejectsUnauthorizedUser() {
        DeTai dt = new DeTai();
        dt.setMaDeTai("DT01");
        dt.setMaGvhd("GV001");

        when(deTaiRepository.findByMaDeTai("DT01")).thenReturn(Optional.of(dt));

        assertThrows(SecurityException.class,
                () -> deTaiService.phanCongDaiDien("DT01", "SV002", "GIANG_VIEN", "GV999"));
        assertThrows(SecurityException.class,
                () -> deTaiService.phanCongDaiDien("DT01", "SV002", "SINH_VIEN", "SV001"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void timKiemDeTaiMatchesVietnameseWithoutAccents() {
        DeTai dt1 = new DeTai();
        dt1.setMaDeTai("DT01");
        dt1.setTenDeTai("Nghiên cứu ứng dụng IoT");
        dt1.setLinhVuc("Công nghệ phần mềm");
        dt1.setTenGvhd("TS. Nguyễn Văn Hùng");

        DeTai dt2 = new DeTai();
        dt2.setMaDeTai("DT02");
        dt2.setTenDeTai("Phát triển Deep Learning");
        dt2.setLinhVuc("Trí tuệ nhân tạo");
        dt2.setTenGvhd("PGS.TS. Trần Thị Lan");

        when(deTaiRepository.findAll(any(Specification.class), any(Sort.class))).thenReturn(List.of(dt1, dt2));
        when(dangKyRepository.findByMaDeTai(anyString())).thenReturn(List.of());

        PageResult<DeTaiDTO> res = deTaiService.timKiemDeTai("nghien cuu iot", null, null, 0, 10);
        assertEquals(1, res.getTotalElements());
        assertEquals("DT01", res.getContent().get(0).getMaDeTai());
    }

    @Test
    void duyetDeTaiRejectsUnassignedLecturer() {
        DeTai dt = new DeTai();
        dt.setMaDeTai("DT02");
        dt.setMaGvhd("GV002");
        dt.setTrangThai("CHO_DUYET");

        when(deTaiRepository.findByMaDeTai("DT02")).thenReturn(Optional.of(dt));
        when(councilClient.getAllHoiDong()).thenReturn(ApiResponse.ok(List.of()));

        assertThrows(SecurityException.class,
                () -> deTaiService.duyetDeTai("DT02", "GIANG_VIEN", "GV001"));
    }

    @Test
    void xetDuyetThuyetMinhRequiresProposalAndCouncilAndSupportsAcceptOrReject() {
        DeTai dt = new DeTai();
        dt.setMaDeTai("DT02");
        dt.setMaGvhd("GV002");
        dt.setTrangThai("CHO_DUYET");

        HoiDongClientDTO proposalCouncil = new HoiDongClientDTO();
        proposalCouncil.setMaHoiDong("HD01");
        proposalCouncil.setLoaiHoiDong("DE_CUONG");
        ThanhVienHoiDongClientDTO reviewer = new ThanhVienHoiDongClientDTO();
        reviewer.setMaGv("GV001");
        PhanCongDeTaiClientDTO assigned = new PhanCongDeTaiClientDTO();
        assigned.setMaDeTai("DT02");
        proposalCouncil.setThanhVienList(List.of(reviewer));
        proposalCouncil.setDeTaiList(List.of(assigned));

        HoSoStatusClientDTO missingProposal = new HoSoStatusClientDTO();
        missingProposal.setMaDeTai("DT02");
        missingProposal.setHasThuyetMinh(false);

        when(deTaiRepository.findByMaDeTai("DT02")).thenReturn(Optional.of(dt));
        when(councilClient.getAllHoiDong()).thenReturn(ApiResponse.ok(List.of(proposalCouncil)));
        when(storageClient.getHoSoStatus("DT02")).thenReturn(ApiResponse.ok(missingProposal));

        // Missing THUYET_MINH -> blocked
        assertThrows(IllegalStateException.class,
                () -> deTaiService.xetDuyetThuyetMinh("DT02", true, null, "GIANG_VIEN", "GV001"));

        // With THUYET_MINH and outline council member, still blocked if DE_CUONG not yet graded
        HoSoStatusClientDTO hasProposal = new HoSoStatusClientDTO();
        hasProposal.setMaDeTai("DT02");
        hasProposal.setHasThuyetMinh(true);
        when(storageClient.getHoSoStatus("DT02")).thenReturn(ApiResponse.ok(hasProposal));
        when(gradingClient.getDiemByDeTai("DT02")).thenReturn(ApiResponse.ok(List.of()));
        assertThrows(IllegalStateException.class,
                () -> deTaiService.xetDuyetThuyetMinh("DT02", true, null, "GIANG_VIEN", "GV001"));

        // With DE_CUONG < 5.0 -> accept blocked, reject TU_CHOI succeeds
        DiemClientDTO lowGrade = new DiemClientDTO();
        lowGrade.setMaDeTai("DT02");
        lowGrade.setLoaiDiem("DE_CUONG");
        lowGrade.setDiemSo(4.5);
        when(gradingClient.getDiemByDeTai("DT02")).thenReturn(ApiResponse.ok(List.of(lowGrade)));
        when(deTaiRepository.save(any(DeTai.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThrows(IllegalStateException.class,
                () -> deTaiService.xetDuyetThuyetMinh("DT02", true, null, "GIANG_VIEN", "GV001"));
        DeTaiDTO rejected = deTaiService.xetDuyetThuyetMinh("DT02", false, "Mục tiêu chưa rõ ràng", "GIANG_VIEN", "GV001");
        assertEquals("TU_CHOI", rejected.getTrangThai());
        assertEquals("Mục tiêu chưa rõ ràng", rejected.getLyDoTuChoi());

        // Reset to CHO_DUYET and score >= 5.0 -> reject blocked, accept DA_DUYET succeeds
        dt.setTrangThai("CHO_DUYET");
        DiemClientDTO outlineGrade = new DiemClientDTO();
        outlineGrade.setMaDeTai("DT02");
        outlineGrade.setLoaiDiem("DE_CUONG");
        outlineGrade.setDiemSo(8.0);
        when(gradingClient.getDiemByDeTai("DT02")).thenReturn(ApiResponse.ok(List.of(outlineGrade)));

        assertThrows(IllegalStateException.class,
                () -> deTaiService.xetDuyetThuyetMinh("DT02", false, "Không lý do", "GIANG_VIEN", "GV001"));
        DeTaiDTO accepted = deTaiService.xetDuyetThuyetMinh("DT02", true, null, "GIANG_VIEN", "GV001");
        assertEquals("DA_DUYET", accepted.getTrangThai());
        assertNull(accepted.getLyDoTuChoi());
    }

    @Test
    void nopBaoCaoAndNghiemThuRequireCompletedReportCouncilAndDefenseGrade() {
        DeTai dt = new DeTai();
        dt.setMaDeTai("DT03");
        dt.setMaSvChuNhiem("SV003");
        dt.setMaGvhd("GV001");
        dt.setTrangThai("DANG_THUC_HIEN");

        HoSoStatusClientDTO noReport = new HoSoStatusClientDTO();
        noReport.setMaDeTai("DT03");
        noReport.setHasBaoCaoNghiemThu(false);

        when(deTaiRepository.findByMaDeTai("DT03")).thenReturn(Optional.of(dt));
        when(storageClient.getHoSoStatus("DT03")).thenReturn(ApiResponse.ok(noReport));
        assertThrows(IllegalStateException.class,
                () -> deTaiService.nopBaoCaoNghiemThu("DT03", "SINH_VIEN", "SV003"));

        HoSoStatusClientDTO hasReport = new HoSoStatusClientDTO();
        hasReport.setMaDeTai("DT03");
        hasReport.setHasBaoCaoNghiemThu(true);
        when(storageClient.getHoSoStatus("DT03")).thenReturn(ApiResponse.ok(hasReport));
        when(deTaiRepository.save(any(DeTai.class))).thenAnswer(inv -> inv.getArgument(0));

        DeTaiDTO submitted = deTaiService.nopBaoCaoNghiemThu("DT03", "SINH_VIEN", "SV003");
        assertEquals("CHO_NGHIEM_THU", submitted.getTrangThai());

        HoiDongClientDTO defenseCouncil = new HoiDongClientDTO();
        defenseCouncil.setMaHoiDong("HD02");
        defenseCouncil.setLoaiHoiDong("BAO_VE_CHINH_THUC");
        ThanhVienHoiDongClientDTO chair = new ThanhVienHoiDongClientDTO();
        chair.setMaGv("GV002");
        PhanCongDeTaiClientDTO assigned = new PhanCongDeTaiClientDTO();
        assigned.setMaDeTai("DT03");
        defenseCouncil.setThanhVienList(List.of(chair));
        defenseCouncil.setDeTaiList(List.of(assigned));
        when(councilClient.getAllHoiDong()).thenReturn(ApiResponse.ok(List.of(defenseCouncil)));

        DiemClientDTO lowDefense = new DiemClientDTO();
        lowDefense.setMaDeTai("DT03");
        lowDefense.setLoaiDiem("BAO_VE");
        lowDefense.setDiemSo(3.5);
        when(gradingClient.getDiemByDeTai("DT03")).thenReturn(ApiResponse.ok(List.of(lowDefense)));
        assertThrows(IllegalStateException.class,
                () -> deTaiService.nghiemThuDeTai("DT03", "GIANG_VIEN", "GV002"));

        DiemClientDTO defenseScore = new DiemClientDTO();
        defenseScore.setMaDeTai("DT03");
        defenseScore.setLoaiDiem("BAO_VE");
        defenseScore.setDiemSo(8.5);
        when(gradingClient.getDiemByDeTai("DT03")).thenReturn(ApiResponse.ok(List.of(defenseScore)));

        DeTaiDTO acceptedDefense = deTaiService.nghiemThuDeTai("DT03", "GIANG_VIEN", "GV002");
        assertEquals("DA_NGHIEM_THU", acceptedDefense.getTrangThai());
    }

    @Test
    void createDeTaiAutoGeneratesCodeAndKickMemberWorks() {
        DeTai existing = new DeTai();
        existing.setMaDeTai("DT03");
        when(deTaiRepository.findAll()).thenReturn(List.of(existing));
        when(deTaiRepository.existsByMaDeTai("DT04")).thenReturn(false);
        when(deTaiRepository.save(any(DeTai.class))).thenAnswer(inv -> inv.getArgument(0));

        TaoDeTaiRequest req = new TaoDeTaiRequest();
        req.setTenDeTai("Đề tài tự động mã");
        req.setLinhVuc("Trí tuệ nhân tạo");
        req.setMoTa("Mô tả chi tiết đề tài mới");
        req.setMaGvhd("GV001");
        req.setTenGvhd("TS. Nguyễn Văn Hùng");
        req.setKinhPhiDuKien(15000000.0);
        req.setSoLuongToiDa(3);
        DeTaiDTO created = deTaiService.createDeTai(req);
        assertEquals("DT04", created.getMaDeTai());

        // Incomplete topic creation and incomplete topic registration must be rejected
        TaoDeTaiRequest incompleteReq = new TaoDeTaiRequest();
        incompleteReq.setTenDeTai("Đề tài thiếu GVHD");
        incompleteReq.setLinhVuc("Công nghệ thông tin");
        assertThrows(IllegalArgumentException.class, () -> deTaiService.createDeTai(incompleteReq));

        DeTai incompleteTopic = new DeTai();
        incompleteTopic.setMaDeTai("DT99");
        incompleteTopic.setTenDeTai("Thiếu mô tả");
        incompleteTopic.setTrangThai("CHO_DUYET");
        incompleteTopic.setSoLuongHienTai(1);
        incompleteTopic.setSoLuongToiDa(3);
        when(deTaiRepository.findByMaDeTai("DT99")).thenReturn(Optional.of(incompleteTopic));
        DangKyRequest regIncomplete = new DangKyRequest();
        regIncomplete.setMaDeTai("DT99");
        regIncomplete.setMaSv("SV002");
        assertThrows(IllegalStateException.class, () -> deTaiService.dangKyDeTai(regIncomplete));

        DeTai dt = new DeTai();
        dt.setMaDeTai("DT01");
        dt.setMaGvhd("GV001");
        dt.setMaSvChuNhiem("SV001");
        dt.setSoLuongHienTai(2);

        DangKy member = new DangKy();
        member.setId(5L);
        member.setMaDeTai("DT01");
        member.setMaSv("SV002");
        member.setVaiTroThanhVien("THANH_VIEN");
        member.setTrangThai("XAC_NHAN");

        when(deTaiRepository.findByMaDeTai("DT01")).thenReturn(Optional.of(dt));
        when(dangKyRepository.findById(5L)).thenReturn(Optional.of(member));

        // Regular member cannot kick
        assertThrows(SecurityException.class,
                () -> deTaiService.kickThanhVien("DT01", 5L, "SINH_VIEN", "SV009"));

        // Advisor kicks SV002
        deTaiService.kickThanhVien("DT01", 5L, "GIANG_VIEN", "GV001");
        assertEquals(1, dt.getSoLuongHienTai());
        verify(dangKyRepository).delete(member);
    }

    @Test
    void scheduledCancel24hAndWithdraw3hCanBeRevertedAndFinalized() {
        DeTai pendingTopic = new DeTai();
        pendingTopic.setMaDeTai("DT09");
        pendingTopic.setMaSvChuNhiem("SV001");
        pendingTopic.setTrangThai("CHO_DUYET");
        when(deTaiRepository.findByMaDeTai("DT09")).thenReturn(Optional.of(pendingTopic));
        when(deTaiRepository.save(any(DeTai.class))).thenAnswer(inv -> inv.getArgument(0));

        // Unapproved (CHO_DUYET) topic cancels immediately -> DA_HUY without 24h wait
        DeTaiDTO immediateCancel = deTaiService.huyDeTai("DT09", "SINH_VIEN", "SV001");
        assertEquals("DA_HUY", immediateCancel.getTrangThai());
        assertNull(immediateCancel.getHuyHenLuc());

        // Outsider cannot delete cancelled topic; student leader can delete DA_HUY topic
        assertThrows(SecurityException.class,
                () -> deTaiService.deleteDeTai("DT09", "SINH_VIEN", "SV999"));
        deTaiService.deleteDeTai("DT09", "SINH_VIEN", "SV001");
        verify(dangKyRepository).deleteByMaDeTai("DT09");
        verify(deTaiRepository).delete(pendingTopic);

        DeTai approvedTopic = new DeTai();
        approvedTopic.setMaDeTai("DT10");
        approvedTopic.setMaGvhd("GV001");
        approvedTopic.setMaSvChuNhiem("SV001");
        approvedTopic.setTrangThai("DA_DUYET");
        approvedTopic.setSoLuongHienTai(2);
        when(deTaiRepository.findByMaDeTai("DT10")).thenReturn(Optional.of(approvedTopic));

        // Approved topic schedules 24h cancel -> CHO_HUY with +24h timestamp
        DeTaiDTO pendingCancel = deTaiService.huyDeTai("DT10", "GIANG_VIEN", "GV001");
        assertEquals("CHO_HUY", pendingCancel.getTrangThai());
        assertEquals("DA_DUYET", pendingCancel.getTrangThaiTruocHuy());
        assertNotNull(pendingCancel.getHuyHenLuc());

        // Advisor/Leader reverts cancel -> restored intact to DA_DUYET
        DeTaiDTO reverted = deTaiService.boHuyDeTai("DT10", "GIANG_VIEN", "GV001");
        assertEquals("DA_DUYET", reverted.getTrangThai());
        assertNull(reverted.getHuyHenLuc());

        // Member cannot self-withdraw once topic is already approved (DA_DUYET)
        DangKy reg = new DangKy();
        reg.setId(22L);
        reg.setMaDeTai("DT10");
        reg.setMaSv("SV002");
        reg.setVaiTroThanhVien("THANH_VIEN");
        reg.setTrangThai("XAC_NHAN");
        when(dangKyRepository.findById(22L)).thenReturn(Optional.of(reg));
        when(dangKyRepository.save(any(DangKy.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThrows(IllegalStateException.class,
                () -> deTaiService.yeuCauRutDangKy(22L, "SINH_VIEN", "SV002"));

        // While topic is still CHO_DUYET, member withdraws -> rutHenLuc set +3h, then reverts -> null
        approvedTopic.setTrangThai("CHO_DUYET");
        DangKyDTO withdrawReq = deTaiService.yeuCauRutDangKy(22L, "SINH_VIEN", "SV002");
        assertNotNull(withdrawReq.getRutHenLuc());
        DangKyDTO withdrawUndo = deTaiService.boRutDangKy(22L, "SINH_VIEN", "SV002");
        assertNull(withdrawUndo.getRutHenLuc());
    }
}
