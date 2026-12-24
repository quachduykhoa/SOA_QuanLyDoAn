package com.soa.detai.client;

import com.soa.common.dto.ApiResponse;
import com.soa.detai.dto.DeTaiDTOs.GiangVienClientDTO;
import com.soa.detai.dto.DeTaiDTOs.SinhVienClientDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

@FeignClient(name = "user-service", url = "${app.services.user-url:http://localhost:8081}")
public interface UserClient {
    @GetMapping("/api/v1/sinhvien")
    ApiResponse<List<SinhVienClientDTO>> getAllSinhVien();

    @GetMapping("/api/v1/sinhvien/{maSv}")
    ApiResponse<SinhVienClientDTO> getSinhVienByMa(@PathVariable("maSv") String maSv);

    @GetMapping("/api/v1/giangvien")
    ApiResponse<List<GiangVienClientDTO>> getAllGiangVien();

    @GetMapping("/api/v1/giangvien/{maGv}")
    ApiResponse<GiangVienClientDTO> getGiangVienByMa(@PathVariable("maGv") String maGv);
}
