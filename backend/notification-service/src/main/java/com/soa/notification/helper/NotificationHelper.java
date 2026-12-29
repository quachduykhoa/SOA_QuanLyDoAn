package com.soa.notification.helper;

import com.soa.common.util.TopicAuthUtils;
import com.soa.notification.dto.NotificationDTOs.GuiThongBaoRequest;
import com.soa.notification.dto.NotificationDTOs.ThongBaoDTO;
import com.soa.notification.entity.ThongBao;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
public class NotificationHelper {

    public static final Set<String> ADMIN_ROLES = Set.of("ADMIN", "QUAN_LY");
    public static final Set<String> SEND_ROLES = Set.of("ADMIN", "QUAN_LY", "GIANG_VIEN");

    public ThongBaoDTO toDto(ThongBao tb) {
        return new ThongBaoDTO(tb.getId(), tb.getMaNguoiNhan(), tb.getTieuDe(),
                tb.getNoiDung(), tb.getLoaiThongBao(), tb.getDaDoc(), tb.getNgayGui());
    }

    public void checkOwnerOrAdmin(String ownerMa, String authRole, String authMaDinhDanh) {
        if (authRole != null && ADMIN_ROLES.contains(authRole)) return;
        if (TopicAuthUtils.isBlank(authMaDinhDanh) || !authMaDinhDanh.equals(ownerMa)) {
            throw new SecurityException("Bạn không có quyền truy cập thông báo của người dùng khác");
        }
    }

    public void checkCanSend(String authRole, boolean isInternalCall) {
        if (isInternalCall) return;
        if (authRole == null || !SEND_ROLES.contains(authRole)) {
            throw new SecurityException("Chỉ ADMIN, QUAN_LY, GIANG_VIEN hoặc hệ thống nội bộ mới được phép gửi thông báo");
        }
    }

    public ThongBao buildThongBao(GuiThongBaoRequest req) {
        if (req == null
                || TopicAuthUtils.isBlank(req.maNguoiNhan())
                || TopicAuthUtils.isBlank(req.tieuDe())
                || TopicAuthUtils.isBlank(req.noiDung())) {
            throw new IllegalArgumentException("Mã người nhận, tiêu đề và nội dung thông báo không được để trống");
        }
        String loai = TopicAuthUtils.upperOrDefault(req.loaiThongBao(), "DE_TAI");
        return new ThongBao(req.maNguoiNhan().trim(), req.tieuDe().trim(), req.noiDung().trim(), loai);
    }
}
