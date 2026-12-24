package com.soa.detai.service;

import com.soa.detai.client.NotificationClient;
import com.soa.detai.config.RabbitMqConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class NotificationEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(NotificationEventPublisher.class);
    private final RabbitTemplate rabbitTemplate;
    private final NotificationClient notificationClient;

    public NotificationEventPublisher(
            @Autowired(required = false) RabbitTemplate rabbitTemplate,
            @Autowired(required = false) NotificationClient notificationClient) {
        this.rabbitTemplate = rabbitTemplate;
        this.notificationClient = notificationClient;
    }

    public void publish(String maNguoiNhan, String tieuDe, String noiDung) {
        if (maNguoiNhan == null || maNguoiNhan.isBlank()) return;
        NotificationClient.ThongBaoPayload payload =
                new NotificationClient.ThongBaoPayload(maNguoiNhan, tieuDe, noiDung, "DE_TAI");
        if (rabbitTemplate != null) {
            try {
                rabbitTemplate.convertAndSend(RabbitMqConfig.EXCHANGE, RabbitMqConfig.NOTIFICATION_ROUTING_KEY, payload);
                return;
            } catch (Exception e) {
                log.warn("RabbitMQ lỗi khi phát thông báo tới {}, chuyển sang fallback HTTP: {}", maNguoiNhan, e.getMessage());
            }
        }
        if (notificationClient != null) {
            try {
                notificationClient.guiThongBao(payload);
            } catch (Exception e) {
                log.warn("Fallback HTTP thông báo tới {} thất bại: {}", maNguoiNhan, e.getMessage());
            }
        }
    }
}
