package com.soa.task.controller;

import com.soa.task.dto.ApiResponse;
import com.soa.task.dto.TaskDTOs.*;
import com.soa.task.service.interfaces.ITaskService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

@RestController
@RequestMapping("/api/v1/cong-viec")
public class TaskController {

    private final ITaskService taskService;

    public TaskController(ITaskService taskService) {
        this.taskService = taskService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<CongViecDTO>>> getTasks(
            @RequestParam String maDeTai,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.ok(ApiResponse.ok(taskService.getTasksByDeTai(maDeTai, authRole, authMaDinhDanh)));
    }

    @GetMapping("/tien-do")
    public ResponseEntity<ApiResponse<TienDoDeTaiDTO>> getProgress(
            @RequestParam String maDeTai,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.ok(ApiResponse.ok(taskService.getTienDoByDeTai(maDeTai, authRole, authMaDinhDanh)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CongViecDTO>> createTask(
            @RequestBody TaoCongViecRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Tạo công việc thành công", taskService.createTask(req, authRole, authMaDinhDanh)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<CongViecDTO>> updateTask(
            @PathVariable Long id,
            @RequestBody TaoCongViecRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.ok(ApiResponse.ok("Cập nhật công việc thành công",
                taskService.updateTask(id, req, authRole, authMaDinhDanh)));
    }

    @PutMapping("/{id}/di-chuyen")
    public ResponseEntity<ApiResponse<CongViecDTO>> moveTask(
            @PathVariable Long id,
            @RequestBody DiChuyenCongViecRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.ok(ApiResponse.ok("Di chuyển công việc thành công",
                taskService.moveTask(id, req, authRole, authMaDinhDanh)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteTask(
            @PathVariable Long id,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        taskService.deleteTask(id, authRole, authMaDinhDanh);
        return ResponseEntity.ok(ApiResponse.ok("Xóa công việc thành công", null));
    }

    @GetMapping("/{id}/binh-luan")
    public ResponseEntity<ApiResponse<List<BinhLuanDTO>>> getComments(
            @PathVariable Long id,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.ok(ApiResponse.ok(taskService.getComments(id, authRole, authMaDinhDanh)));
    }

    private String decodeAuthName(String b64, String raw) {
        if (b64 != null && !b64.isBlank()) {
            try {
                return new String(Base64.getDecoder().decode(b64.trim()), StandardCharsets.UTF_8);
            } catch (IllegalArgumentException ignored) {}
        }
        if (raw != null && raw.contains("%")) {
            try {
                return URLDecoder.decode(raw, StandardCharsets.UTF_8);
            } catch (IllegalArgumentException ignored) {}
        }
        return raw;
    }

    @PostMapping("/{id}/binh-luan")
    public ResponseEntity<ApiResponse<BinhLuanDTO>> addComment(
            @PathVariable Long id,
            @RequestBody ThemBinhLuanRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh,
            @RequestHeader(value = "X-Auth-Name", required = false) String authName,
            @RequestHeader(value = "X-Auth-Name-B64", required = false) String authNameB64) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Đã thêm bình luận",
                        taskService.addComment(id, req, authRole, authMaDinhDanh, decodeAuthName(authNameB64, authName))));
    }
}
