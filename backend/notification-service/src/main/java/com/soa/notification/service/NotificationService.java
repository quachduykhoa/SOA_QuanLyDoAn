package com.soa.notification.service;

import com.soa.notification.dto.NotificationDTOs.*;
import com.soa.notification.entity.ThongBao;
import com.soa.notification.repository.ThongBaoRepository;
import com.soa.notification.service.interfaces.INotificationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class NotificationService implements INotificationService {

    private static final Set<String> ADMIN_ROLES = Set.of("ADMIN", "QUAN_LY");
    private final ThongBaoRepository thongBaoRepository;

    public NotificationService(ThongBaoRepository thongBaoRepository) {
        this.thongBaoRepository = thongBaoRepository;
    }

    private ThongBaoDTO toDto(ThongBao tb) {
        return new ThongBaoDTO(
                tb.getId(),
                tb.getMaNguoiNhan(),
                tb.getTieuDe(),
                tb.getNoiDung(),
                tb.getLoaiThongBao(),
                tb.getDaDoc(),
                tb.getNgayGui()
        );
    }

    private void verifyOwnerOrAdmin(String ownerMa, String authRole, String authMaDinhDanh) {
        if (ADMIN_ROLES.contains(authRole)) {
            return;
        }
        if (authMaDinhDanh == null || authMaDinhDanh.isBlank() || !authMaDinhDanh.equals(ownerMa)) {
            throw new SecurityException("Bạn không có quyền truy cập thông báo của người dùng khác");
        }
    }

    @Override
    public List<ThongBaoDTO> getThongBaoByNguoiNhan(String maNguoiNhan) {
        return getThongBaoByNguoiNhan(maNguoiNhan, "ADMIN", maNguoiNhan);
    }

    @Override
    public List<ThongBaoDTO> getThongBaoByNguoiNhan(String maNguoiNhan, String authRole, String authMaDinhDanh) {
        verifyOwnerOrAdmin(maNguoiNhan, authRole, authMaDinhDanh);
        return thongBaoRepository.findByMaNguoiNhanOrderByNgayGuiDesc(maNguoiNhan)
                .stream().map(this::toDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void danhDauDaDoc(Long id) {
        danhDauDaDoc(id, "ADMIN", null);
    }

    @Override
    @Transactional
    public void danhDauDaDoc(Long id, String authRole, String authMaDinhDanh) {
        thongBaoRepository.findById(id).ifPresent(tb -> {
            verifyOwnerOrAdmin(tb.getMaNguoiNhan(), authRole, authMaDinhDanh);
            tb.setDaDoc(true);
            thongBaoRepository.save(tb);
        });
    }

    @Override
    @Transactional
    public ThongBaoDTO guiThongBao(GuiThongBaoRequest req) {
        ThongBao tb = new ThongBao(
                req.getMaNguoiNhan(),
                req.getTieuDe(),
                req.getNoiDung(),
                req.getLoaiThongBao()
        );
        return toDto(thongBaoRepository.save(tb));
    }
}
