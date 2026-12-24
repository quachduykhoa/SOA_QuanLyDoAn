package com.soa.detai.controller;

import com.soa.common.dto.ApiResponse;
import com.soa.detai.dto.DeTaiDTOs.*;
import com.soa.detai.service.DeTaiService;
import com.soa.detai.service.TopicDuplicateService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/detai")
public class DeTaiController {

    private final DeTaiService deTaiService;
    private final TopicDuplicateService topicDuplicateService;

    public DeTaiController(DeTaiService deTaiService,
                           @Autowired(required = false) TopicDuplicateService topicDuplicateService) {
        this.deTaiService = deTaiService;
        this.topicDuplicateService = topicDuplicateService;
    }

    @GetMapping
    public ApiResponse<List<DeTaiDTO>> getAllDeTai(
            @RequestParam(required = false) String trangThai,
            @RequestParam(required = false) String maDot,
            @RequestParam(required = false) String maKhoa,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole) {
        List<DeTaiDTO> result = deTaiService.getAllDeTai(trangThai, maKhoa, authRole);
        if (maDot != null && !maDot.isBlank()) {
            String target = maDot.trim();
            result = result.stream().filter(dt -> target.equals(dt.maDot)).toList();
        }
        return ApiResponse.ok(result);
    }

    @GetMapping("/tim-kiem")
    public ApiResponse<PageResult<DeTaiDTO>> timKiemDeTai(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String trangThai,
            @RequestParam(required = false) String linhVuc,
            @RequestParam(required = false) String maKhoa,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole) {
        return ApiResponse.ok(deTaiService.timKiemDeTai(q, trangThai, linhVuc, maKhoa, page, size, authRole));
    }

    @GetMapping("/cua-toi")
    public ApiResponse<List<DeTaiDTO>> getDeTaiCuaToi(
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ApiResponse.ok(deTaiService.getDeTaiCuaToi(authMaDinhDanh, authRole));
    }

    @GetMapping("/{maDeTai}")
    public ApiResponse<DeTaiDTO> getDeTaiByMa(@PathVariable String maDeTai) {
        return ApiResponse.ok(deTaiService.getDeTaiByMa(maDeTai));
    }

    @GetMapping("/{maDeTai}/thanh-vien")
    public ApiResponse<List<ThanhVienDeTaiDTO>> getThanhVienDeTai(@PathVariable String maDeTai) {
        return ApiResponse.ok(deTaiService.getThanhVienDeTai(maDeTai));
    }

    @PostMapping("/kiem-tra-trung")
    public ApiResponse<DuplicateCheckResult> kiemTraTrung(@RequestBody DuplicateCheckRequest req) {
        if (topicDuplicateService == null) {
            DuplicateCheckResult fallback = new DuplicateCheckResult(
                    "AN_TOAN", false, 0.0, "Dịch vụ kiểm tra trùng lặp hiện không khả dụng.", List.of());
            return ApiResponse.ok(fallback.thongDiep(), fallback);
        }
        DuplicateCheckResult result = topicDuplicateService.checkDuplicate(
                req != null ? req.tenDeTai() : null,
                req != null ? req.moTa() : null,
                req != null ? req.excludeMaDeTai() : null);
        return ApiResponse.ok(result.thongDiep(), result);
    }

    @PostMapping
    public ResponseEntity<ApiResponse<DeTaiDTO>> createDeTai(
            @RequestBody TaoDeTaiRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh,
            @RequestHeader(value = "X-Auth-MaKhoa", required = false) String authMaKhoa) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Tạo đề tài thành công",
                        deTaiService.createDeTai(req, authRole, authMaDinhDanh, authMaKhoa)));
    }

    @PutMapping("/{maDeTai}")
    public ApiResponse<DeTaiDTO> updateDeTai(
            @PathVariable String maDeTai, @RequestBody TaoDeTaiRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ApiResponse.ok("Cập nhật đề tài thành công",
                deTaiService.updateDeTai(maDeTai, req, authRole, authMaDinhDanh));
    }

    @DeleteMapping("/{maDeTai}")
    public ApiResponse<Void> deleteDeTai(
            @PathVariable String maDeTai,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        deTaiService.deleteDeTai(maDeTai, authRole, authMaDinhDanh);
        return ApiResponse.ok("Xóa đề tài khỏi hệ thống thành công", null);
    }

    @PostMapping("/{maDeTai}/xet-duyet-thuyet-minh")
    public ApiResponse<DeTaiDTO> xetDuyetThuyetMinh(
            @PathVariable String maDeTai, @RequestBody XetDuyetThuyetMinhRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        String msg = req.chapNhan()
                ? "Hội đồng đã chấp nhận đề tài theo bản thuyết minh"
                : "Hội đồng đã kết luận không chấp nhận đề tài";
        return ApiResponse.ok(msg,
                deTaiService.xetDuyetThuyetMinh(maDeTai, req.chapNhan(), req.lyDo(), authRole, authMaDinhDanh));
    }

    @PostMapping("/{maDeTai}/nop-nghiem-thu")
    public ApiResponse<DeTaiDTO> nopBaoCaoNghiemThu(
            @PathVariable String maDeTai,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ApiResponse.ok("Đã xác nhận nộp báo cáo hoàn thành đề tài — sẵn sàng lập Hội đồng nghiệm thu",
                deTaiService.nopBaoCaoNghiemThu(maDeTai, authRole, authMaDinhDanh));
    }

    @PostMapping("/{maDeTai}/huy")
    public ApiResponse<DeTaiDTO> huyDeTai(
            @PathVariable String maDeTai,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        DeTaiDTO result = deTaiService.huyDeTai(maDeTai, authRole, authMaDinhDanh);
        String msg = "DA_HUY".equals(result.trangThai)
                ? "Đã hủy đề tài thành công (đề tài chưa duyệt được hủy ngay lập tức)"
                : "Đã đặt lịch hủy đề tài sau 24 giờ (có thể bỏ hủy trước thời hạn)";
        return ApiResponse.ok(msg, result);
    }

    @PostMapping("/{maDeTai}/bo-huy")
    public ApiResponse<DeTaiDTO> boHuyDeTai(
            @PathVariable String maDeTai,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ApiResponse.ok("Đã khôi phục đề tài, hủy thao tác hủy thành công",
                deTaiService.boHuyDeTai(maDeTai, authRole, authMaDinhDanh));
    }

    @PostMapping("/{maDeTai}/gia-han")
    public ApiResponse<DeTaiDTO> giaHanDeTai(
            @PathVariable String maDeTai,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ApiResponse.ok("Gia hạn đề tài thành công",
                deTaiService.giaHanDeTai(maDeTai, authRole, authMaDinhDanh));
    }

    @PostMapping("/{maDeTai}/nghiem-thu")
    public ApiResponse<DeTaiDTO> nghiemThuDeTai(
            @PathVariable String maDeTai,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ApiResponse.ok("Hoàn thành nghiệm thu đề tài thành công",
                deTaiService.nghiemThuDeTai(maDeTai, authRole, authMaDinhDanh));
    }

    @GetMapping("/{maDeTai}/dang-ky-cho-duyet")
    public ApiResponse<List<ThanhVienDeTaiDTO>> getDanhSachChoDuyet(
            @PathVariable String maDeTai, @RequestParam(required = false) String q,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ApiResponse.ok(deTaiService.getDanhSachChoDuyet(maDeTai, q, authRole, authMaDinhDanh));
    }

    @PutMapping("/{maDeTai}/dang-ky/{dangKyId}/duyet")
    public ApiResponse<DeTaiDTO> duyetThanhVien(
            @PathVariable String maDeTai, @PathVariable Long dangKyId,
            @RequestBody DuyetThanhVienRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        String msg = req.chapNhan() ? "Đã đồng ý cho sinh viên tham gia nhóm đề tài" : "Đã từ chối yêu cầu tham gia nhóm";
        return ApiResponse.ok(msg, deTaiService.duyetThanhVien(maDeTai, dangKyId, req.chapNhan(), authRole, authMaDinhDanh));
    }

    @PutMapping("/{maDeTai}/phan-cong-dai-dien")
    public ApiResponse<DeTaiDTO> phanCongDaiDien(
            @PathVariable String maDeTai, @RequestBody PhanCongDaiDienRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ApiResponse.ok("Phân công sinh viên đại diện nhóm thành công",
                deTaiService.phanCongDaiDien(maDeTai, req.maSv(), authRole, authMaDinhDanh));
    }

    @DeleteMapping("/{maDeTai}/thanh-vien/{dangKyId}")
    public ApiResponse<DeTaiDTO> kickThanhVien(
            @PathVariable String maDeTai, @PathVariable Long dangKyId,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ApiResponse.ok("Đã xóa thành viên khỏi nhóm đề tài",
                deTaiService.kickThanhVien(maDeTai, dangKyId, authRole, authMaDinhDanh));
    }

    @PostMapping("/dang-ky")
    public ResponseEntity<ApiResponse<DangKyDTO>> dangKyDeTai(
            @RequestBody DangKyRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaSv) {
        if ("SINH_VIEN".equals(authRole) && authMaSv != null && !authMaSv.isBlank()
                && !authMaSv.trim().equals(req.maSv() != null ? req.maSv().trim() : "")) {
            throw new SecurityException("Không được phép đăng ký thay cho sinh viên khác");
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Đăng ký giữ chỗ thành công", deTaiService.dangKyDeTai(req)));
    }

    @DeleteMapping("/dang-ky/{id}")
    public ApiResponse<Void> huyDangKy(
            @PathVariable Long id,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaSv) {
        deTaiService.huyDangKy(id, authRole, authMaSv);
        return ApiResponse.ok("Hủy đăng ký thành công", null);
    }
}
