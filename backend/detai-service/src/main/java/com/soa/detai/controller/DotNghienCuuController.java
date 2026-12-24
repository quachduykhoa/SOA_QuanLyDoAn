package com.soa.detai.controller;

import com.soa.common.dto.ApiResponse;
import com.soa.detai.dto.DeTaiDTOs.DotNghienCuuDTO;
import com.soa.detai.dto.DeTaiDTOs.TaoDotNghienCuuRequest;
import com.soa.detai.service.DotNghienCuuService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/dot-nckh")
public class DotNghienCuuController {

    private final DotNghienCuuService dotService;

    public DotNghienCuuController(DotNghienCuuService dotService) {
        this.dotService = dotService;
    }

    @GetMapping
    public ApiResponse<List<DotNghienCuuDTO>> getAllDot() {
        return ApiResponse.ok(dotService.getAllDot());
    }

    @GetMapping("/hien-tai")
    public ApiResponse<DotNghienCuuDTO> getDotHienTai() {
        return ApiResponse.ok(dotService.getDotHienTai());
    }

    @GetMapping("/{maDot}")
    public ApiResponse<DotNghienCuuDTO> getDotByMa(@PathVariable String maDot) {
        return ApiResponse.ok(dotService.getDotByMa(maDot));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<DotNghienCuuDTO>> createDot(
            @RequestBody TaoDotNghienCuuRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Tạo Đợt NCKH thành công", dotService.createDot(req, authRole)));
    }

    @PutMapping("/{maDot}")
    public ApiResponse<DotNghienCuuDTO> updateDot(
            @PathVariable String maDot, @RequestBody TaoDotNghienCuuRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole) {
        return ApiResponse.ok("Cập nhật Đợt NCKH thành công", dotService.updateDot(maDot, req, authRole));
    }

    @PostMapping("/{maDot}/mo")
    public ApiResponse<DotNghienCuuDTO> moDot(
            @PathVariable String maDot,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole) {
        return ApiResponse.ok("Đã kích hoạt mở Đợt NCKH " + maDot, dotService.setTrangThai(maDot, "DANG_MO", authRole));
    }

    @PostMapping("/{maDot}/dong")
    public ApiResponse<DotNghienCuuDTO> dongDot(
            @PathVariable String maDot,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole) {
        return ApiResponse.ok("Đã đóng Đợt NCKH " + maDot, dotService.setTrangThai(maDot, "DONG", authRole));
    }

    @DeleteMapping("/{maDot}")
    public ApiResponse<Void> deleteDot(
            @PathVariable String maDot,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole) {
        dotService.deleteDot(maDot, authRole);
        return ApiResponse.ok("Đã xóa Đợt NCKH " + maDot, null);
    }
}
