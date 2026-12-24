package com.soa.chat.client;

import com.soa.chat.dto.ChatDTOs.DeTaiClientDTO;
import com.soa.common.dto.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.List;

@FeignClient(name = "detai-service", url = "${app.services.detai-url:http://localhost:8082}")
public interface DeTaiClient {
    @GetMapping("/api/v1/detai/{maDeTai}")
    ApiResponse<DeTaiClientDTO> getDeTaiByMa(@PathVariable("maDeTai") String maDeTai);

    @GetMapping("/api/v1/detai/cua-toi")
    ApiResponse<List<DeTaiClientDTO>> getDeTaiCuaToi(
            @RequestHeader("X-Auth-Role") String authRole,
            @RequestHeader("X-Auth-MaDinhDanh") String authMaDinhDanh);
}
