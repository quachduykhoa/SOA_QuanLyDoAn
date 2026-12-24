package com.soa.detai.client;

import com.soa.common.dto.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "notification-service", url = "${app.services.notification-url:http://localhost:8087}")
public interface NotificationClient {

    @PostMapping("/api/v1/thong-bao/gui")
    ApiResponse<Object> guiThongBao(@RequestBody ThongBaoPayload req);

    record ThongBaoPayload(String maNguoiNhan, String tieuDe, String noiDung, String loaiThongBao) {}
}
