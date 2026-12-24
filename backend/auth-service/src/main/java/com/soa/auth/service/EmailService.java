package com.soa.auth.service;

import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String smtpUsername;

    public EmailService(@Autowired(required = false) JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public boolean hasSmtpConfig() {
        return mailSender != null && smtpUsername != null && !smtpUsername.isBlank();
    }

    public void sendPasswordResetOtpEmail(String toEmail, String hoTen, String otp) {
        if (!hasSmtpConfig()) {
            log.error("Từ chối gửi OTP vì máy chủ chưa cấu hình SMTP (SPRING_MAIL_USERNAME rỗng)");
            throw new IllegalStateException("Hệ thống chưa cấu hình máy chủ gửi email SMTP. Vui lòng liên hệ quản trị viên CNTT.");
        }

        String subject = "[Đại học Quy Nhơn] Mã xác nhận đặt lại mật khẩu NCKH";
        String content = String.format(
                "Kính gửi %s,\n\n" +
                "Hệ thống Quản lý Đề tài NCKH - Trường Đại học Quy Nhơn nhận được yêu cầu đặt lại mật khẩu cho tài khoản liên kết với email này.\n\n" +
                "Mã xác nhận (OTP) của bạn là: %s\n" +
                "Mã có hiệu lực trong vòng 5 phút (tối đa 5 lần nhập). Tuyệt đối không chia sẻ mã này cho người khác.\n\n" +
                "Nếu bạn không thực hiện yêu cầu này, vui lòng bỏ qua email này.\n\n" +
                "Trân trọng,\n" +
                "Phòng Khoa học Công nghệ & Hợp tác Quốc tế - Trường Đại học Quy Nhơn",
                hoTen != null ? hoTen : "Quý Thầy/Cô và Bạn",
                otp
        );

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(new InternetAddress(smtpUsername, "Cổng Thông Tin NCKH - ĐH Quy Nhơn", "UTF-8"));
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(content);
            mailSender.send(message);
            log.info("Đã gửi email OTP đặt lại mật khẩu tới địa chỉ đã đăng ký");
        } catch (Exception e) {
            log.error("Lỗi gửi email SMTP: {}", e.getMessage());
            throw new IllegalStateException("Không thể gửi email xác thực lúc này. Vui lòng thử lại sau.", e);
        }
    }
}
