package com.soa.notification.controller;

import com.soa.notification.dto.ApiResponse;
import com.soa.notification.dto.NotificationDTOs.*;
import com.soa.notification.service.interfaces.INotificationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/thong-bao")
public class NotificationController {

    private final INotificationService notificationService;

    public NotificationController(INotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping("/{maNguoiNhan}")
    public ResponseEntity<ApiResponse<List<ThongBaoDTO>>> getThongBao(
            @PathVariable String maNguoiNhan,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.ok(ApiResponse.ok(notificationService.getThongBaoByNguoiNhan(maNguoiNhan, authRole, authMaDinhDanh)));
    }

    @PutMapping("/{id}/da-doc")
    public ResponseEntity<ApiResponse<Void>> danhDauDaDoc(
            @PathVariable Long id,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        notificationService.danhDauDaDoc(id, authRole, authMaDinhDanh);
        return ResponseEntity.ok(ApiResponse.ok("Đã đánh dấu thông báo là đã đọc", null));
    }

    @PostMapping("/gui")
    public ResponseEntity<ApiResponse<ThongBaoDTO>> guiThongBao(
            @RequestBody GuiThongBaoRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Internal-Signature", required = false) String internalSig) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Gửi thông báo thành công",
                        notificationService.guiThongBao(req, authRole, internalSig != null && !internalSig.isBlank())));
    }
}
