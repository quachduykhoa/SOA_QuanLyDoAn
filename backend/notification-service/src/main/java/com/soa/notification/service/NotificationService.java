package com.soa.notification.service;

import com.soa.notification.dto.NotificationDTOs.*;
import com.soa.notification.entity.ThongBao;
import com.soa.notification.repository.ThongBaoRepository;
import com.soa.notification.service.interfaces.INotificationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
public class NotificationService implements INotificationService {

    private static final Set<String> ADMIN_ROLES = Set.of("ADMIN", "QUAN_LY");
    private final ThongBaoRepository thongBaoRepository;

    public NotificationService(ThongBaoRepository thongBaoRepository) {
        this.thongBaoRepository = thongBaoRepository;
    }

    private ThongBaoDTO toDto(ThongBao tb) {
        return new ThongBaoDTO(
                tb.getId(), tb.getMaNguoiNhan(), tb.getTieuDe(),
                tb.getNoiDung(), tb.getLoaiThongBao(), tb.getDaDoc(), tb.getNgayGui());
    }

    private void verifyOwnerOrAdmin(String ownerMa, String authRole, String authMaDinhDanh) {
        if (authRole != null && ADMIN_ROLES.contains(authRole)) return;
        if (authMaDinhDanh == null || authMaDinhDanh.isBlank() || !authMaDinhDanh.equals(ownerMa)) {
            throw new SecurityException("Bạn không có quyền truy cập thông báo của người dùng khác");
        }
    }

    @Override
    public List<ThongBaoDTO> getThongBaoByNguoiNhan(String maNguoiNhan, String authRole, String authMaDinhDanh) {
        verifyOwnerOrAdmin(maNguoiNhan, authRole, authMaDinhDanh);
        return thongBaoRepository.findByMaNguoiNhanOrderByNgayGuiDesc(maNguoiNhan)
                .stream().map(this::toDto).toList();
    }

    @Override
    @Transactional
    public void danhDauDaDoc(Long id, String authRole, String authMaDinhDanh) {
        ThongBao tb = thongBaoRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thông báo: " + id));
        verifyOwnerOrAdmin(tb.getMaNguoiNhan(), authRole, authMaDinhDanh);
        tb.setDaDoc(true);
        thongBaoRepository.save(tb);
    }

    @Override
    @Transactional
    public ThongBaoDTO guiThongBao(GuiThongBaoRequest req, String authRole, boolean isInternalCall) {
        if (!isInternalCall && (authRole == null || !ADMIN_ROLES.contains(authRole))) {
            throw new SecurityException("Chỉ ADMIN, QUAN_LY hoặc hệ thống nội bộ mới được phép gửi thông báo");
        }
        if (req == null || req.getMaNguoiNhan() == null || req.getMaNguoiNhan().isBlank()
                || req.getTieuDe() == null || req.getTieuDe().isBlank()
                || req.getNoiDung() == null || req.getNoiDung().isBlank()) {
            throw new IllegalArgumentException("Mã người nhận, tiêu đề và nội dung thông báo không được để trống");
        }
        String loai = req.getLoaiThongBao() != null && !req.getLoaiThongBao().isBlank()
                ? req.getLoaiThongBao().trim().toUpperCase()
                : "DE_TAI";
        ThongBao tb = new ThongBao(req.getMaNguoiNhan().trim(), req.getTieuDe().trim(), req.getNoiDung().trim(), loai);
        return toDto(thongBaoRepository.save(tb));
    }
}
