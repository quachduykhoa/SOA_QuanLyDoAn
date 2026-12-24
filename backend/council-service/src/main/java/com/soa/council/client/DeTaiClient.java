package com.soa.council.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.soa.common.dto.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "detai-service", url = "${app.services.detai-url:${DETAI_SERVICE_URL:http://localhost:8082}}")
public interface DeTaiClient {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TopicSummary(String maDeTai, String tenDeTai, String trangThai, String maGvhd, String maDot, String maKhoa) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record DotSummary(String maDot, String trangThai) {}

    @GetMapping("/api/v1/detai/{maDeTai}")
    ApiResponse<TopicSummary> getDeTai(@PathVariable("maDeTai") String maDeTai);

    @GetMapping("/api/v1/dot-nckh/hien-tai")
    ApiResponse<DotSummary> getActiveDot();

    @GetMapping("/api/v1/dot-nckh/{maDot}")
    ApiResponse<DotSummary> getDot(@PathVariable("maDot") String maDot);
}
