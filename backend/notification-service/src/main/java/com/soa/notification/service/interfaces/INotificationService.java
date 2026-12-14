package com.soa.notification.service.interfaces;

import com.soa.notification.dto.NotificationDTOs.*;
import java.util.List;

public interface INotificationService {
    List<ThongBaoDTO> getThongBaoByNguoiNhan(String maNguoiNhan);
    List<ThongBaoDTO> getThongBaoByNguoiNhan(String maNguoiNhan, String authRole, String authMaDinhDanh);
    void danhDauDaDoc(Long id);
    void danhDauDaDoc(Long id, String authRole, String authMaDinhDanh);
    ThongBaoDTO guiThongBao(GuiThongBaoRequest req);
}
