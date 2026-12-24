package com.soa.notification.dto;

import java.time.LocalDateTime;

public class NotificationDTOs {

    public record ThongBaoDTO(
            Long id, String maNguoiNhan, String tieuDe, String noiDung,
            String loaiThongBao, Boolean daDoc, LocalDateTime ngayGui) {}

    public record GuiThongBaoRequest(
            String maNguoiNhan, String tieuDe, String noiDung, String loaiThongBao) {}
}
