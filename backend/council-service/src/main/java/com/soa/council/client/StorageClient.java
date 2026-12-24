package com.soa.council.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.soa.common.dto.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "storage-service", url = "${app.services.storage-url:${STORAGE_SERVICE_URL:http://localhost:8088}}")
public interface StorageClient {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record DocumentStatus(boolean hasThuyetMinh, boolean hasBaoCaoTienDo, boolean hasBaoCaoNghiemThu) {}

    @GetMapping("/api/v1/tai-lieu/trang-thai-ho-so/{maDeTai}")
    ApiResponse<DocumentStatus> getDocumentStatus(@PathVariable("maDeTai") String maDeTai);
}
