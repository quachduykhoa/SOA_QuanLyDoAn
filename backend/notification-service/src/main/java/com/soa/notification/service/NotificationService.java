package com.soa.notification.service;

import com.soa.notification.config.RabbitMqConfig;
import com.soa.notification.dto.NotificationDTOs.*;
import com.soa.notification.entity.ThongBao;
import com.soa.notification.repository.ThongBaoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private static final Set<String> ADMIN_ROLES = Set.of("ADMIN", "QUAN_LY");

    private final ThongBaoRepository thongBaoRepository;

    public NotificationService(ThongBaoRepository thongBaoRepository) {
        this.thongBaoRepository = thongBaoRepository;
    }

    private ThongBaoDTO toDto(ThongBao tb) {
        return new ThongBaoDTO(tb.getId(), tb.getMaNguoiNhan(), tb.getTieuDe(),
                tb.getNoiDung(), tb.getLoaiThongBao(), tb.getDaDoc(), tb.getNgayGui());
    }

    private void verifyOwnerOrAdmin(String ownerMa, String authRole, String authMaDinhDanh) {
        if (authRole != null && ADMIN_ROLES.contains(authRole)) return;
        if (authMaDinhDanh == null || authMaDinhDanh.isBlank() || !authMaDinhDanh.equals(ownerMa)) {
            throw new SecurityException("Bạn không có quyền truy cập thông báo của người dùng khác");
        }
    }

    public List<ThongBaoDTO> getThongBaoByNguoiNhan(String maNguoiNhan, String authRole, String authMaDinhDanh) {
        verifyOwnerOrAdmin(maNguoiNhan, authRole, authMaDinhDanh);
        return thongBaoRepository.findByMaNguoiNhanOrderByNgayGuiDesc(maNguoiNhan).stream().map(this::toDto).toList();
    }

    @Transactional
    public void danhDauDaDoc(Long id, String authRole, String authMaDinhDanh) {
        ThongBao tb = thongBaoRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thông báo: " + id));
        verifyOwnerOrAdmin(tb.getMaNguoiNhan(), authRole, authMaDinhDanh);
        tb.setDaDoc(true);
        thongBaoRepository.save(tb);
    }

    @Transactional
    public ThongBaoDTO guiThongBao(GuiThongBaoRequest req, String authRole, boolean isInternalCall) {
        if (!isInternalCall && (authRole == null || !ADMIN_ROLES.contains(authRole))) {
            throw new SecurityException("Chỉ ADMIN, QUAN_LY hoặc hệ thống nội bộ mới được phép gửi thông báo");
        }
        if (req == null || req.maNguoiNhan() == null || req.maNguoiNhan().isBlank()
                || req.tieuDe() == null || req.tieuDe().isBlank()
                || req.noiDung() == null || req.noiDung().isBlank()) {
            throw new IllegalArgumentException("Mã người nhận, tiêu đề và nội dung thông báo không được để trống");
        }
        String loai = (req.loaiThongBao() != null && !req.loaiThongBao().isBlank())
                ? req.loaiThongBao().trim().toUpperCase() : "DE_TAI";
        return toDto(thongBaoRepository.save(
                new ThongBao(req.maNguoiNhan().trim(), req.tieuDe().trim(), req.noiDung().trim(), loai)));
    }

    @Transactional
    @RabbitListener(queues = RabbitMqConfig.NOTIFICATION_QUEUE)
    public void onNotificationEvent(GuiThongBaoRequest req) {
        if (req == null || req.maNguoiNhan() == null || req.maNguoiNhan().isBlank()) return;
        guiThongBao(req, null, true);
        log.info("Đã xử lý thông báo RabbitMQ cho {}", req.maNguoiNhan());
    }
}
