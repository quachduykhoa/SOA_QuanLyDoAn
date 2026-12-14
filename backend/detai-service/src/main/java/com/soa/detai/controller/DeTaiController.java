package com.soa.detai.controller;

import com.soa.detai.dto.ApiResponse;
import com.soa.detai.dto.DeTaiDTOs.*;
import com.soa.detai.service.interfaces.IDeTaiService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/detai")
public class DeTaiController {

    private final IDeTaiService deTaiService;

    public DeTaiController(IDeTaiService deTaiService) {
        this.deTaiService = deTaiService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<DeTaiDTO>>> getAllDeTai(
            @RequestParam(required = false) String trangThai,
            @RequestParam(required = false) String maDot) {
        List<DeTaiDTO> result = deTaiService.getAllDeTai(trangThai);
        if (maDot != null && !maDot.isBlank()) {
            String target = maDot.trim();
            result = result.stream().filter(dt -> target.equals(dt.getMaDot())).toList();
        }
        return ResponseEntity.ok(ApiResponse.ok(result));
    }

    @GetMapping("/tim-kiem")
    public ResponseEntity<ApiResponse<PageResult<DeTaiDTO>>> timKiemDeTai(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String trangThai,
            @RequestParam(required = false) String linhVuc,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.ok(deTaiService.timKiemDeTai(q, trangThai, linhVuc, page, size)));
    }

    @GetMapping("/cua-toi")
    public ResponseEntity<ApiResponse<List<DeTaiDTO>>> getDeTaiCuaToi(
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.ok(ApiResponse.ok(deTaiService.getDeTaiCuaToi(authMaDinhDanh, authRole)));
    }

    @GetMapping("/{maDeTai}")
    public ResponseEntity<ApiResponse<DeTaiDTO>> getDeTaiByMa(@PathVariable String maDeTai) {
        return ResponseEntity.ok(ApiResponse.ok(deTaiService.getDeTaiByMa(maDeTai)));
    }

    @GetMapping("/{maDeTai}/thanh-vien")
    public ResponseEntity<ApiResponse<List<ThanhVienDeTaiDTO>>> getThanhVienDeTai(@PathVariable String maDeTai) {
        return ResponseEntity.ok(ApiResponse.ok(deTaiService.getThanhVienDeTai(maDeTai)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<DeTaiDTO>> createDeTai(@RequestBody TaoDeTaiRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Tạo đề tài thành công", deTaiService.createDeTai(req)));
    }

    @PutMapping("/{maDeTai}")
    public ResponseEntity<ApiResponse<DeTaiDTO>> updateDeTai(
            @PathVariable String maDeTai,
            @RequestBody TaoDeTaiRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.ok(ApiResponse.ok("Cập nhật đề tài thành công",
                deTaiService.updateDeTai(maDeTai, req, authRole, authMaDinhDanh)));
    }

    @DeleteMapping("/{maDeTai}")
    public ResponseEntity<ApiResponse<Void>> deleteDeTai(
            @PathVariable String maDeTai,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        deTaiService.deleteDeTai(maDeTai, authRole, authMaDinhDanh);
        return ResponseEntity.ok(ApiResponse.ok("Xóa đề tài khỏi hệ thống thành công", null));
    }

    @PostMapping("/{maDeTai}/duyet")
    public ResponseEntity<ApiResponse<DeTaiDTO>> duyetDeTai(
            @PathVariable String maDeTai,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.ok(ApiResponse.ok("Duyệt đề tài theo thuyết minh thành công",
                deTaiService.duyetDeTai(maDeTai, authRole, authMaDinhDanh)));
    }

    @PostMapping("/{maDeTai}/xet-duyet-thuyet-minh")
    public ResponseEntity<ApiResponse<DeTaiDTO>> xetDuyetThuyetMinh(
            @PathVariable String maDeTai,
            @RequestBody XetDuyetThuyetMinhRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        boolean chapNhan = req != null && req.isChapNhan();
        String lyDo = req != null ? req.getLyDo() : null;
        String msg = chapNhan
                ? "Hội đồng đã chấp nhận đề tài theo bản thuyết minh"
                : "Hội đồng đã kết luận không chấp nhận đề tài";
        return ResponseEntity.ok(ApiResponse.ok(msg,
                deTaiService.xetDuyetThuyetMinh(maDeTai, chapNhan, lyDo, authRole, authMaDinhDanh)));
    }

    @PostMapping("/{maDeTai}/nop-nghiem-thu")
    public ResponseEntity<ApiResponse<DeTaiDTO>> nopBaoCaoNghiemThu(
            @PathVariable String maDeTai,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.ok(ApiResponse.ok("Đã xác nhận nộp báo cáo hoàn thành đề tài — sẵn sàng lập Hội đồng nghiệm thu",
                deTaiService.nopBaoCaoNghiemThu(maDeTai, authRole, authMaDinhDanh)));
    }

    @PostMapping("/{maDeTai}/huy")
    public ResponseEntity<ApiResponse<DeTaiDTO>> huyDeTai(
            @PathVariable String maDeTai,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        DeTaiDTO result = deTaiService.huyDeTai(maDeTai, authRole, authMaDinhDanh);
        String msg = "DA_HUY".equals(result.getTrangThai())
                ? "Đã hủy đề tài thành công (đề tài chưa duyệt được hủy ngay lập tức)"
                : "Đã đặt lịch hủy đề tài sau 24 giờ (có thể bỏ hủy trước thời hạn)";
        return ResponseEntity.ok(ApiResponse.ok(msg, result));
    }

    @PostMapping("/{maDeTai}/bo-huy")
    public ResponseEntity<ApiResponse<DeTaiDTO>> boHuyDeTai(
            @PathVariable String maDeTai,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.ok(ApiResponse.ok("Đã khôi phục đề tài, hủy thao tác hủy thành công",
                deTaiService.boHuyDeTai(maDeTai, authRole, authMaDinhDanh)));
    }

    @PostMapping("/{maDeTai}/gia-han")
    public ResponseEntity<ApiResponse<DeTaiDTO>> giaHanDeTai(
            @PathVariable String maDeTai,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.ok(ApiResponse.ok("Gia hạn đề tài thành công",
                deTaiService.giaHanDeTai(maDeTai, authRole, authMaDinhDanh)));
    }

    @PostMapping("/{maDeTai}/nghiem-thu")
    public ResponseEntity<ApiResponse<DeTaiDTO>> nghiemThuDeTai(
            @PathVariable String maDeTai,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.ok(ApiResponse.ok("Hoàn thành nghiệm thu đề tài thành công",
                deTaiService.nghiemThuDeTai(maDeTai, authRole, authMaDinhDanh)));
    }

    @GetMapping("/{maDeTai}/dang-ky-cho-duyet")
    public ResponseEntity<ApiResponse<List<ThanhVienDeTaiDTO>>> getDanhSachChoDuyet(
            @PathVariable String maDeTai,
            @RequestParam(required = false) String q,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.ok(ApiResponse.ok(
                deTaiService.getDanhSachChoDuyet(maDeTai, q, authRole, authMaDinhDanh)
        ));
    }

    @PutMapping("/{maDeTai}/dang-ky/{dangKyId}/duyet")
    public ResponseEntity<ApiResponse<DeTaiDTO>> duyetThanhVien(
            @PathVariable String maDeTai,
            @PathVariable Long dangKyId,
            @RequestBody DuyetThanhVienRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        boolean chapNhan = req != null && req.isChapNhan();
        String msg = chapNhan ? "Đã đồng ý cho sinh viên tham gia nhóm đề tài" : "Đã từ chối yêu cầu tham gia nhóm";
        return ResponseEntity.ok(ApiResponse.ok(msg,
                deTaiService.duyetThanhVien(maDeTai, dangKyId, chapNhan, authRole, authMaDinhDanh)));
    }

    @PutMapping("/{maDeTai}/phan-cong-dai-dien")
    public ResponseEntity<ApiResponse<DeTaiDTO>> phanCongDaiDien(
            @PathVariable String maDeTai,
            @RequestBody PhanCongDaiDienRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Phân công sinh viên đại diện nhóm thành công",
                deTaiService.phanCongDaiDien(maDeTai, req != null ? req.getMaSv() : null, authRole, authMaDinhDanh)
        ));
    }

    @DeleteMapping("/{maDeTai}/thanh-vien/{dangKyId}")
    public ResponseEntity<ApiResponse<DeTaiDTO>> kickThanhVien(
            @PathVariable String maDeTai,
            @PathVariable Long dangKyId,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.ok(ApiResponse.ok("Đã xóa thành viên khỏi nhóm đề tài",
                deTaiService.kickThanhVien(maDeTai, dangKyId, authRole, authMaDinhDanh)));
    }

    @PostMapping("/dang-ky")
    public ResponseEntity<ApiResponse<DangKyDTO>> dangKyDeTai(
            @RequestBody DangKyRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaSv) {
        if ("SINH_VIEN".equals(authRole) && authMaSv != null && !authMaSv.isBlank() && !authMaSv.equals(req.getMaSv())) {
            throw new SecurityException("Không được phép đăng ký thay cho sinh viên khác");
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Đăng ký giữ chỗ thành công", deTaiService.dangKyDeTai(req)));
    }

    @PostMapping("/dang-ky/{id}/rut")
    public ResponseEntity<ApiResponse<DangKyDTO>> yeuCauRutDangKy(
            @PathVariable Long id,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaSv) {
        return ResponseEntity.ok(ApiResponse.ok("Đã gửi yêu cầu rút khỏi đề tài (tự hoàn tất sau 3 giờ, có thể bỏ rút)",
                deTaiService.yeuCauRutDangKy(id, authRole, authMaSv)));
    }

    @PostMapping("/dang-ky/{id}/bo-rut")
    public ResponseEntity<ApiResponse<DangKyDTO>> boRutDangKy(
            @PathVariable Long id,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaSv) {
        return ResponseEntity.ok(ApiResponse.ok("Đã hủy thao tác rút khỏi đề tài",
                deTaiService.boRutDangKy(id, authRole, authMaSv)));
    }

    @DeleteMapping("/dang-ky/{id}")
    public ResponseEntity<ApiResponse<Void>> huyDangKy(
            @PathVariable Long id,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaSv) {
        deTaiService.huyDangKy(id, authRole, authMaSv);
        return ResponseEntity.ok(ApiResponse.ok("Hủy đăng ký thành công", null));
    }
}
