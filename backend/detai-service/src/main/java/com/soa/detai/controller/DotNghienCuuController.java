package com.soa.detai.controller;

import com.soa.detai.dto.ApiResponse;
import com.soa.detai.dto.DeTaiDTOs.DotNghienCuuDTO;
import com.soa.detai.dto.DeTaiDTOs.TaoDotNghienCuuRequest;
import com.soa.detai.service.interfaces.IDotNghienCuuService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/dot-nckh")
public class DotNghienCuuController {

    private final IDotNghienCuuService dotService;

    public DotNghienCuuController(IDotNghienCuuService dotService) {
        this.dotService = dotService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<DotNghienCuuDTO>>> getAllDot() {
        return ResponseEntity.ok(ApiResponse.ok(dotService.getAllDot()));
    }

    @GetMapping("/hien-tai")
    public ResponseEntity<ApiResponse<DotNghienCuuDTO>> getDotHienTai() {
        return ResponseEntity.ok(ApiResponse.ok(dotService.getDotHienTai()));
    }

    @GetMapping("/{maDot}")
    public ResponseEntity<ApiResponse<DotNghienCuuDTO>> getDotByMa(@PathVariable String maDot) {
        return ResponseEntity.ok(ApiResponse.ok(dotService.getDotByMa(maDot)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<DotNghienCuuDTO>> createDot(
            @RequestBody TaoDotNghienCuuRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Tạo Đợt NCKH thành công", dotService.createDot(req, authRole)));
    }

    @PutMapping("/{maDot}")
    public ResponseEntity<ApiResponse<DotNghienCuuDTO>> updateDot(
            @PathVariable String maDot,
            @RequestBody TaoDotNghienCuuRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole) {
        return ResponseEntity.ok(ApiResponse.ok("Cập nhật Đợt NCKH thành công",
                dotService.updateDot(maDot, req, authRole)));
    }

    @PostMapping("/{maDot}/mo")
    public ResponseEntity<ApiResponse<DotNghienCuuDTO>> moDot(
            @PathVariable String maDot,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole) {
        return ResponseEntity.ok(ApiResponse.ok("Đã kích hoạt mở Đợt NCKH " + maDot,
                dotService.moDot(maDot, authRole)));
    }

    @PostMapping("/{maDot}/dong")
    public ResponseEntity<ApiResponse<DotNghienCuuDTO>> dongDot(
            @PathVariable String maDot,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole) {
        return ResponseEntity.ok(ApiResponse.ok("Đã đóng Đợt NCKH " + maDot,
                dotService.dongDot(maDot, authRole)));
    }

    @DeleteMapping("/{maDot}")
    public ResponseEntity<ApiResponse<Void>> deleteDot(
            @PathVariable String maDot,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole) {
        dotService.deleteDot(maDot, authRole);
        return ResponseEntity.ok(ApiResponse.ok("Đã xóa Đợt NCKH " + maDot, null));
    }
}
