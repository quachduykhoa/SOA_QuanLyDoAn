package com.soa.task.service;

import com.soa.common.dto.ApiResponse;
import com.soa.task.client.DeTaiClient;
import com.soa.task.dto.TaskDTOs.*;
import com.soa.task.entity.CongViec;
import com.soa.task.repository.BinhLuanRepository;
import com.soa.task.repository.CongViecRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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

    private TaskService taskService;

    @BeforeEach
    void setUp() {
        taskService = new TaskService(congViecRepository, binhLuanRepository, deTaiClient);
    }

    private DeTaiClientDTO sampleTopic(String status) {
        return new DeTaiClientDTO("DT01", null, "SV001", "GV001", "CNTT", status, List.of(
                new ThanhVienClientDTO("SV001", "Nguyễn Minh Quân", null),
                new ThanhVienClientDTO("SV002", "Trần Hoàng Nam", null)));
    }

    @Test
    void lecturerCanViewAndAddNewTasksOnly() {
        when(deTaiClient.getDeTaiByMa("DT01")).thenReturn(ApiResponse.ok(sampleTopic("DANG_THUC_HIEN")));
        when(congViecRepository.save(any(CongViec.class))).thenAnswer(inv -> inv.getArgument(0));
        var request = new TaoCongViecRequest("DT01", "Soạn đề cương", "", "CAN_LAM", null, null, null, null, null);
        var created = taskService.createTask(request, "GIANG_VIEN", "GV001");
        assertEquals("CAN_LAM", created.cotTrangThai());
        assertEquals(0, created.tienDoPhanTram());
        assertDoesNotThrow(() -> taskService.getTasksByDeTai("DT01", "GIANG_VIEN", "GV001"));

        var done = new TaoCongViecRequest("DT01", "Báo cáo", "", "HOAN_THANH", null, null, null, null, 100);
        assertThrows(SecurityException.class, () -> taskService.createTask(done, "GIANG_VIEN", "GV001"));
        assertThrows(SecurityException.class, () -> taskService.updateTask(1L, request, "GIANG_VIEN", "GV001"));
        assertThrows(SecurityException.class, () -> taskService.moveTask(1L,
                new DiChuyenCongViecRequest("DANG_LAM", 0), "GIANG_VIEN", "GV001"));
        assertThrows(SecurityException.class, () -> taskService.deleteTask(1L, "GIANG_VIEN", "GV001"));
        assertThrows(SecurityException.class, () -> taskService.addComment(1L,
                new ThemBinhLuanRequest("Ok"), "GIANG_VIEN", "GV001", "GV"));
    }

    @Test
    void moveTaskToDoneSetsProgressTo100AndComputesMemberStats() {
        when(deTaiClient.getDeTaiByMa("DT01")).thenReturn(ApiResponse.ok(sampleTopic("DA_DUYET")));

        CongViec cv1 = new CongViec();
        cv1.setId(1L);
        cv1.setMaDeTai("DT01");
        cv1.setTieuDe("Task 1");
        cv1.setCotTrangThai("DANG_LAM");
        cv1.setMaSvPhuTrach("SV001");
        cv1.setTienDoPhanTram(50);

        when(congViecRepository.findById(1L)).thenReturn(Optional.of(cv1));
        when(congViecRepository.save(any(CongViec.class))).thenAnswer(inv -> inv.getArgument(0));

        CongViecDTO moved = taskService.moveTask(1L, new DiChuyenCongViecRequest("HOAN_THANH", 0), "SINH_VIEN", "SV001");
        assertEquals("HOAN_THANH", moved.cotTrangThai());
        assertEquals(100, moved.tienDoPhanTram());

        CongViec cv2 = new CongViec();
        cv2.setId(2L);
        cv2.setMaDeTai("DT01");
        cv2.setTieuDe("Task 2");
        cv2.setCotTrangThai("DANG_LAM");
        cv2.setMaSvPhuTrach("SV002");
        cv2.setTienDoPhanTram(40);

        when(congViecRepository.findByMaDeTaiOrderByCotTrangThaiAscThuTuAscIdAsc("DT01")).thenReturn(List.of(cv1, cv2));
        TienDoDeTaiDTO stats = taskService.getTienDoByDeTai("DT01", "GIANG_VIEN", "GV001");

        assertEquals(2, stats.tongCongViec());
        assertEquals(70.0, stats.phanTramTongThe());
        assertEquals(2, stats.theoThanhVien().size());
    }

    @Test
    void nonMemberBlockedAndUniversityManagerAllowedOnTaskBoard() {
        when(deTaiClient.getDeTaiByMa("DT01")).thenReturn(ApiResponse.ok(sampleTopic("DA_DUYET")));
        when(congViecRepository.findByMaDeTaiOrderByCotTrangThaiAscThuTuAscIdAsc("DT01")).thenReturn(List.of());
        assertThrows(SecurityException.class,
                () -> taskService.getTasksByDeTai("DT01", "SINH_VIEN", "SV999"));
        assertDoesNotThrow(() -> taskService.getTasksByDeTai("DT01", "QUAN_LY", "QL01"));
    }

    @Test
    void unapprovedTopicBlockedFromTaskBoard() {
        when(deTaiClient.getDeTaiByMa("DT01")).thenReturn(ApiResponse.ok(sampleTopic("CHO_DUYET")));
        assertThrows(IllegalStateException.class,
                () -> taskService.getTasksByDeTai("DT01", "SINH_VIEN", "SV001"));
    }
}
