package com.soa.notification.service;

import com.soa.notification.config.RabbitMqConfig;
import com.soa.notification.dto.NotificationDTOs.GuiThongBaoRequest;
import com.soa.notification.service.interfaces.INotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class NotificationEventListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationEventListener.class);
    private final INotificationService notificationService;

    public NotificationEventListener(INotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @RabbitListener(queues = RabbitMqConfig.NOTIFICATION_QUEUE)
    public void onNotificationEvent(GuiThongBaoRequest req) {
        if (req == null || req.getMaNguoiNhan() == null || req.getMaNguoiNhan().isBlank()) return;
        notificationService.guiThongBao(req, null, true);
        log.info("Đã xử lý thông báo RabbitMQ cho {}", req.getMaNguoiNhan());
    }
}
