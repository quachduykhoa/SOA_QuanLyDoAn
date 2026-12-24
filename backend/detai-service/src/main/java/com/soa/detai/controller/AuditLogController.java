package com.soa.detai.controller;

import com.soa.common.dto.ApiResponse;
import com.soa.detai.entity.AuditLog;
import com.soa.detai.service.AuditLogService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/audit-log")
public class AuditLogController {

    private final AuditLogService auditLogService;

    public AuditLogController(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @GetMapping
    public ApiResponse<List<AuditLog>> getLogs(@RequestHeader(value = "X-Auth-Role", required = false) String authRole) {
        return ApiResponse.ok(auditLogService.getRecentLogs(authRole));
    }

    @GetMapping("/verify")
    public ApiResponse<Map<String, Object>> verifyChain(@RequestHeader(value = "X-Auth-Role", required = false) String authRole) {
        return ApiResponse.ok("Kiểm tra toàn vẹn chuỗi băm hoàn tất", auditLogService.verifyChain(authRole));
    }
}
