package com.soa.ai.client;

import com.soa.ai.dto.AiDTOs.TaiLieuClientDTO;
import com.soa.common.dto.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.List;

@FeignClient(name = "storage-service", url = "${app.services.storage-url:http://localhost:8088}")
public interface StorageClient {
    @GetMapping("/api/v1/tai-lieu/tat-ca")
    ApiResponse<List<TaiLieuClientDTO>> getVisibleDocuments(
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh);

    @GetMapping("/api/v1/tai-lieu/{id}/tai-ve")
    byte[] downloadFileBytes(
            @PathVariable("id") Long id,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh);
}
