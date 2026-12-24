package com.soa.task.client;

import com.soa.common.dto.ApiResponse;
import com.soa.task.dto.TaskDTOs.DeTaiClientDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "detai-service", url = "${app.services.detai-url:http://localhost:8082}")
public interface DeTaiClient {
    @GetMapping("/api/v1/detai/{maDeTai}")
    ApiResponse<DeTaiClientDTO> getDeTaiByMa(@PathVariable("maDeTai") String maDeTai);
}
