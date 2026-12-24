package com.soa.auth.client;

import com.soa.common.dto.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "user-service", url = "${app.services.user-url:http://localhost:8081}")
public interface UserClient {

    @GetMapping("/api/v1/sinhvien/{maSv}")
    ApiResponse<SinhVienSyncDTO> getSinhVienByMa(@PathVariable("maSv") String maSv);

    @PostMapping("/api/v1/sinhvien")
    ApiResponse<SinhVienSyncDTO> createSinhVien(@RequestBody SinhVienSyncDTO dto);

    record SinhVienSyncDTO(String maSv, String hoTen, String email, String trangThai) {}
}
