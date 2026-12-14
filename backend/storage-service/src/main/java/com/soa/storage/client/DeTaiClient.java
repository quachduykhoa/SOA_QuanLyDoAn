package com.soa.storage.client;

import com.soa.storage.dto.ApiResponse;
import com.soa.storage.dto.StorageDTOs.DeTaiClientDTO;
import com.soa.storage.dto.StorageDTOs.DotNghienCuuClientDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "detai-service", url = "${app.services.detai-url:http://localhost:8082}")
public interface DeTaiClient {
    @GetMapping("/api/v1/detai/{maDeTai}")
    ApiResponse<DeTaiClientDTO> getDeTaiByMa(@PathVariable("maDeTai") String maDeTai);

    @GetMapping("/api/v1/dot-nckh/{maDot}")
    ApiResponse<DotNghienCuuClientDTO> getDotByMa(@PathVariable("maDot") String maDot);
}
