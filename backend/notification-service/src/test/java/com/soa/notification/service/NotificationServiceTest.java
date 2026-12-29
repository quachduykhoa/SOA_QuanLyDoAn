package com.soa.notification.service;

import com.soa.notification.dto.NotificationDTOs.GuiThongBaoRequest;
import com.soa.notification.dto.NotificationDTOs.ThongBaoDTO;
import com.soa.notification.entity.ThongBao;
import com.soa.notification.repository.ThongBaoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock private ThongBaoRepository thongBaoRepository;

    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        notificationService = new NotificationService(thongBaoRepository);
    }

    @Test
    void getThongBao_blocksReadingOtherUsersNotifications() {
        assertThrows(SecurityException.class,
                () -> notificationService.getThongBaoByNguoiNhan("SV001", "SINH_VIEN", "SV002"));
        verify(thongBaoRepository, never()).findByMaNguoiNhanOrderByNgayGuiDesc(any());
    }

    @Test
    void getThongBao_allowsOwner() {
        ThongBao tb = new ThongBao("SV001", "Duyệt đề tài", "Đã duyệt", "DE_TAI");
        when(thongBaoRepository.findByMaNguoiNhanOrderByNgayGuiDesc("SV001")).thenReturn(List.of(tb));

        List<ThongBaoDTO> result = notificationService.getThongBaoByNguoiNhan("SV001", "SINH_VIEN", "SV001");

        assertEquals(1, result.size());
        assertEquals("Duyệt đề tài", result.get(0).tieuDe());
    }

    @Test
    void guiThongBao_blocksStudentExternalCall() {
        GuiThongBaoRequest req = new GuiThongBaoRequest("SV002", "Tiêu đề", "Nội dung", "DE_TAI");

        assertThrows(SecurityException.class,
                () -> notificationService.guiThongBao(req, "SINH_VIEN", false));
        verify(thongBaoRepository, never()).save(any());
    }

    @Test
    void guiThongBao_allowsInternalEventAndDefaultsType() {
        GuiThongBaoRequest req = new GuiThongBaoRequest("SV001", "Thông báo", "Nội dung mới", "");
        when(thongBaoRepository.save(any(ThongBao.class))).thenAnswer(inv -> inv.getArgument(0));

        ThongBaoDTO dto = notificationService.guiThongBao(req, null, true);

        assertEquals("SV001", dto.maNguoiNhan());
        assertEquals("DE_TAI", dto.loaiThongBao());
    }
}
