package com.soa.grading.client;

import com.soa.grading.dto.ApiResponse;
import com.soa.grading.dto.GradingDTOs.HoiDongClientDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

@FeignClient(name = "council-service", url = "${app.services.council-url:http://localhost:8083}")
public interface CouncilClient {
    @GetMapping("/api/v1/hoi-dong")
    ApiResponse<List<HoiDongClientDTO>> getAllHoiDong();
}
