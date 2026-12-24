package com.soa.user.controller;

import com.soa.common.dto.ApiResponse;
import com.soa.user.dto.UserDTOs.*;
import com.soa.user.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/sinhvien")
    public ApiResponse<List<SinhVienDTO>> getAllSinhVien() {
        return ApiResponse.ok(userService.getAllSinhVien());
    }

    @GetMapping("/sinhvien/{maSv}")
    public ApiResponse<SinhVienDTO> getSinhVienByMa(@PathVariable String maSv) {
        return ApiResponse.ok(userService.getSinhVienByMa(maSv));
    }

    @PostMapping("/sinhvien")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<SinhVienDTO> createSinhVien(@RequestBody SinhVienDTO dto) {
        return ApiResponse.ok("Thêm sinh viên thành công", userService.createSinhVien(dto));
    }

    @PutMapping("/sinhvien/{maSv}")
    public ApiResponse<SinhVienDTO> updateSinhVien(@PathVariable String maSv, @RequestBody SinhVienDTO dto) {
        return ApiResponse.ok("Cập nhật thông tin sinh viên thành công", userService.updateSinhVien(maSv, dto));
    }

    @DeleteMapping("/sinhvien/{maSv}")
    public ApiResponse<Void> deleteSinhVien(@PathVariable String maSv) {
        userService.deleteSinhVien(maSv);
        return ApiResponse.ok("Xóa sinh viên thành công", null);
    }

    @GetMapping("/giangvien")
    public ApiResponse<List<GiangVienDTO>> getAllGiangVien() {
        return ApiResponse.ok(userService.getAllGiangVien());
    }

    @GetMapping("/giangvien/{maGv}")
    public ApiResponse<GiangVienDTO> getGiangVienByMa(@PathVariable String maGv) {
        return ApiResponse.ok(userService.getGiangVienByMa(maGv));
    }

    @PostMapping("/giangvien")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<GiangVienDTO> createGiangVien(@RequestBody GiangVienDTO dto) {
        return ApiResponse.ok("Thêm giảng viên thành công", userService.createGiangVien(dto));
    }

    @GetMapping("/khoa")
    public ApiResponse<List<KhoaDTO>> getAllKhoa() {
        return ApiResponse.ok(userService.getAllKhoa());
    }

    @GetMapping("/lop")
    public ApiResponse<List<LopDTO>> getLopByKhoa(@RequestParam(required = false) String maKhoa) {
        return ApiResponse.ok(userService.getLopByKhoa(maKhoa));
    }
}
