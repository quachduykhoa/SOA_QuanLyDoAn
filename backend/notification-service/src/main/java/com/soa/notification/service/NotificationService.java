package com.soa.notification.service;

import com.soa.common.util.TopicAuthUtils;
import com.soa.notification.config.RabbitMqConfig;
import com.soa.notification.dto.NotificationDTOs.*;
import com.soa.notification.entity.ThongBao;
import com.soa.notification.helper.NotificationHelper;
import com.soa.notification.repository.ThongBaoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final ThongBaoRepository thongBaoRepository;
    private final NotificationHelper notificationHelper;

    @Autowired
    public NotificationService(ThongBaoRepository thongBaoRepository, NotificationHelper notificationHelper) {
        this.thongBaoRepository = thongBaoRepository;
        this.notificationHelper = notificationHelper;
    }

    public NotificationService(ThongBaoRepository thongBaoRepository) {
        this(thongBaoRepository, new NotificationHelper());
    }

    public List<ThongBaoDTO> getThongBaoByNguoiNhan(String maNguoiNhan, String authRole, String authMaDinhDanh) {
        notificationHelper.checkOwnerOrAdmin(maNguoiNhan, authRole, authMaDinhDanh);
        return thongBaoRepository.findByMaNguoiNhanOrderByNgayGuiDesc(maNguoiNhan)
                .stream().map(notificationHelper::toDto).toList();
    }

    @Transactional
    public void danhDauDaDoc(Long id, String authRole, String authMaDinhDanh) {
        ThongBao tb = thongBaoRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thông báo: " + id));
        notificationHelper.checkOwnerOrAdmin(tb.getMaNguoiNhan(), authRole, authMaDinhDanh);
        tb.setDaDoc(true);
        thongBaoRepository.save(tb);
    }

    @Transactional
    public ThongBaoDTO guiThongBao(GuiThongBaoRequest req, String authRole, boolean isInternalCall) {
        notificationHelper.checkCanSend(authRole, isInternalCall);
        ThongBao tb = notificationHelper.buildThongBao(req);
        return notificationHelper.toDto(thongBaoRepository.save(tb));
    }

    @Transactional
    @RabbitListener(queues = RabbitMqConfig.NOTIFICATION_QUEUE)
    public void onNotificationEvent(GuiThongBaoRequest req) {
        if (req == null || TopicAuthUtils.isBlank(req.maNguoiNhan())) return;
        guiThongBao(req, null, true);
        log.info("Đã xử lý thông báo RabbitMQ cho {}", req.maNguoiNhan());
    }
}
