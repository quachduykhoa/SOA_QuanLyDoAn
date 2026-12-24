package com.soa.detai.client;

import com.soa.common.dto.ApiResponse;
import com.soa.detai.dto.DeTaiDTOs.DiemClientDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient(name = "grading-service", url = "${app.services.grading-url:http://localhost:8085}")
public interface GradingClient {
    @GetMapping("/api/v1/diem")
    ApiResponse<List<DiemClientDTO>> getDiemByDeTai(@RequestParam("maDeTai") String maDeTai);
}
