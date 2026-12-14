package com.soa.ai.controller;

import com.soa.ai.dto.AiDTOs.*;
import com.soa.ai.dto.ApiResponse;
import com.soa.ai.service.interfaces.IAiService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/ai")
public class AiController {

    private final IAiService aiService;

    public AiController(IAiService aiService) {
        this.aiService = aiService;
    }

    @PostMapping("/semantic-search")
    public ResponseEntity<ApiResponse<List<SemanticSearchItem>>> semanticSearch(
            @RequestBody SemanticSearchRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.ok(ApiResponse.ok("Tìm kiếm ngữ nghĩa thành công",
                aiService.semanticSearch(req, authRole, authMaDinhDanh)));
    }

    @PostMapping("/reindex")
    public ResponseEntity<ApiResponse<Integer>> reindexAll(
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        int total = aiService.reindexAll(authRole, authMaDinhDanh);
        return ResponseEntity.ok(ApiResponse.ok("Đã đồng bộ " + total + " vector embedding", total));
    }

    @PostMapping("/tom-tat/{maDeTai}")
    public ResponseEntity<ApiResponse<TomTatChatResponse>> summarizeUnreadChat(
            @PathVariable String maDeTai,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.ok(ApiResponse.ok("Tóm tắt tin nhắn chưa đọc thành công",
                aiService.summarizeUnreadChat(maDeTai, authRole, authMaDinhDanh)));
    }
}
