package com.soa.task.service;

import com.soa.task.client.DeTaiClient;
import com.soa.task.dto.ApiResponse;
import com.soa.task.dto.TaskDTOs.*;
import com.soa.task.entity.CongViec;
import com.soa.task.repository.BinhLuanRepository;
import com.soa.task.repository.CongViecRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock private CongViecRepository congViecRepository;
    @Mock private BinhLuanRepository binhLuanRepository;
    @Mock private DeTaiClient deTaiClient;

    @InjectMocks
    private TaskService taskService;

    private DeTaiClientDTO sampleTopic() {
        DeTaiClientDTO dt = new DeTaiClientDTO();
        dt.setMaDeTai("DT01");
        dt.setMaGvhd("GV001");
        dt.setMaSvChuNhiem("SV001");
        dt.setMaKhoa("CNTT");
        dt.setTrangThai("DA_DUYET");

        ThanhVienClientDTO tv1 = new ThanhVienClientDTO();
        tv1.setMaSv("SV001");
        tv1.setHoTen("Võ Đại Lộc");

        ThanhVienClientDTO tv2 = new ThanhVienClientDTO();
        tv2.setMaSv("SV002");
        tv2.setHoTen("Quách Duy Khoa");

        dt.setThanhVienList(List.of(tv1, tv2));
        return dt;
    }

    @Test
    void moveTaskToDoneSetsProgressTo100AndComputesMemberStats() {
        when(deTaiClient.getDeTaiByMa("DT01")).thenReturn(ApiResponse.ok(sampleTopic()));

        CongViec cv1 = new CongViec();
        cv1.setId(1L);
        cv1.setMaDeTai("DT01");
        cv1.setTieuDe("Task 1");
        cv1.setCotTrangThai("DANG_LAM");
        cv1.setMaSvPhuTrach("SV001");
        cv1.setTienDoPhanTram(50);

        when(congViecRepository.findById(1L)).thenReturn(Optional.of(cv1));
        when(congViecRepository.save(any(CongViec.class))).thenAnswer(inv -> inv.getArgument(0));

        DiChuyenCongViecRequest moveReq = new DiChuyenCongViecRequest();
        moveReq.setCotTrangThai("HOAN_THANH");
        moveReq.setThuTu(0);

        CongViecDTO moved = taskService.moveTask(1L, moveReq, "SINH_VIEN", "SV001");
        assertEquals("HOAN_THANH", moved.getCotTrangThai());
        assertEquals(100, moved.getTienDoPhanTram());

        CongViec cv2 = new CongViec();
        cv2.setId(2L);
        cv2.setMaDeTai("DT01");
        cv2.setTieuDe("Task 2");
        cv2.setCotTrangThai("DANG_LAM");
        cv2.setMaSvPhuTrach("SV002");
        cv2.setTienDoPhanTram(40);

        when(congViecRepository.findByMaDeTaiOrderByCotTrangThaiAscThuTuAscIdAsc("DT01")).thenReturn(List.of(cv1, cv2));
        TienDoDeTaiDTO stats = taskService.getTienDoByDeTai("DT01", "GIANG_VIEN", "GV001");

        assertEquals(2, stats.getTongCongViec());
        assertEquals(70.0, stats.getPhanTramTongThe());
        assertEquals(2, stats.getTheoThanhVien().size());
    }

    @Test
    void nonMemberBlockedAndUniversityManagerAllowedOnTaskBoard() {
        when(deTaiClient.getDeTaiByMa("DT01")).thenReturn(ApiResponse.ok(sampleTopic()));
        when(congViecRepository.findByMaDeTaiOrderByCotTrangThaiAscThuTuAscIdAsc("DT01")).thenReturn(List.of());
        assertThrows(SecurityException.class,
                () -> taskService.getTasksByDeTai("DT01", "SINH_VIEN", "SV999"));
        assertDoesNotThrow(() -> taskService.getTasksByDeTai("DT01", "QUAN_LY", "QL01"));
    }

    @Test
    void unapprovedTopicBlockedFromTaskBoard() {
        DeTaiClientDTO pending = sampleTopic();
        pending.setTrangThai("CHO_DUYET");
        when(deTaiClient.getDeTaiByMa("DT01")).thenReturn(ApiResponse.ok(pending));
        assertThrows(IllegalStateException.class,
                () -> taskService.getTasksByDeTai("DT01", "SINH_VIEN", "SV001"));
    }
}
