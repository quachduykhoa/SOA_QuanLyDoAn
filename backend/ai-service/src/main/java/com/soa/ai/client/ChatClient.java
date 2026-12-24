package com.soa.ai.client;

import com.soa.ai.dto.AiDTOs.TinNhanClientDTO;
import com.soa.common.dto.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.List;

@FeignClient(name = "chat-service", url = "${app.services.chat-url:http://localhost:8090}")
public interface ChatClient {
    @GetMapping("/api/v1/chat/{maDeTai}/chua-doc")
    ApiResponse<List<TinNhanClientDTO>> getUnreadMessages(
            @PathVariable("maDeTai") String maDeTai,
            @RequestHeader("X-Auth-Role") String authRole,
            @RequestHeader("X-Auth-MaDinhDanh") String authMaDinhDanh);
}
