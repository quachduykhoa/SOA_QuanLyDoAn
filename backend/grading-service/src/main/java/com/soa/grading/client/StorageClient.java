package com.soa.grading.client;

import com.soa.grading.dto.ApiResponse;
import com.soa.grading.dto.GradingDTOs.HoSoStatusClientDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "storage-service", url = "${app.services.storage-url:http://localhost:8088}")
public interface StorageClient {
    @GetMapping("/api/v1/tai-lieu/trang-thai-ho-so/{maDeTai}")
    ApiResponse<HoSoStatusClientDTO> getHoSoStatus(@PathVariable("maDeTai") String maDeTai);
}
