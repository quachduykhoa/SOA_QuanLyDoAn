package com.soa.auth.controller;

import com.soa.auth.dto.ApiResponse;
import com.soa.auth.dto.AuthDTOs.*;
import com.soa.auth.security.JwtService;
import com.soa.auth.service.interfaces.IAuthService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private static final String REFRESH_COOKIE = "qnu_refresh_token";

    private final IAuthService authService;
    private final JwtService jwtService;
    private final boolean cookieSecure;

    public AuthController(IAuthService authService,
                          JwtService jwtService,
                          @Value("${app.jwt.cookie-secure:false}") boolean cookieSecure) {
        this.authService = authService;
        this.jwtService = jwtService;
        this.cookieSecure = cookieSecure;
    }

    @GetMapping("/.well-known/jwks.json")
    public ResponseEntity<Map<String, Object>> jwks() {
        return ResponseEntity.ok(jwtService.getJwks());
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request) {
        AuthSession session = authService.login(request);
        if (session.response().isRequires2fa()) {
            return ResponseEntity.ok(ApiResponse.ok("Vui lòng nhập mã 6 số từ ứng dụng Authenticator", session.response()));
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, buildRefreshCookie(session.refreshToken(), Duration.ofDays(7)).toString())
                .body(ApiResponse.ok("Đăng nhập thành công", session.response()));
    }

    @PostMapping("/verify-2fa")
    public ResponseEntity<ApiResponse<AuthResponse>> verify2fa(@Valid @RequestBody Verify2faRequest request) {
        AuthSession session = authService.verify2faLogin(request);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, buildRefreshCookie(session.refreshToken(), Duration.ofDays(7)).toString())
                .body(ApiResponse.ok("Xác thực 2 lớp thành công", session.response()));
    }

    @PostMapping("/2fa/setup")
    public ResponseEntity<ApiResponse<TotpSetupResponse>> setup2fa(
            @RequestHeader(value = "X-Auth-User", required = false) String authUser) {
        return ResponseEntity.ok(ApiResponse.ok("Đã tạo mã QR bảo mật 2 lớp", authService.setup2fa(authUser)));
    }

    @PostMapping("/2fa/enable")
    public ResponseEntity<ApiResponse<Void>> enable2fa(
            @RequestHeader(value = "X-Auth-User", required = false) String authUser,
            @Valid @RequestBody TotpCodeRequest request) {
        authService.enable2fa(authUser, request);
        return ResponseEntity.ok(ApiResponse.ok("Đã bật bảo mật 2 lớp (Authenticator) thành công", null));
    }

    @PostMapping("/2fa/disable")
    public ResponseEntity<ApiResponse<Void>> disable2fa(
            @RequestHeader(value = "X-Auth-User", required = false) String authUser,
            @Valid @RequestBody Disable2faRequest request) {
        authService.disable2fa(authUser, request);
        return ResponseEntity.ok(ApiResponse.ok("Đã tắt bảo mật 2 lớp", null));
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest request) {
        AuthSession session = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .header(HttpHeaders.SET_COOKIE, buildRefreshCookie(session.refreshToken(), Duration.ofDays(7)).toString())
                .body(ApiResponse.ok("Đăng ký tài khoản thành công", session.response()));
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthResponse>> refresh(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        AuthSession session = authService.refresh(refreshToken);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, buildRefreshCookie(session.refreshToken(), Duration.ofDays(7)).toString())
                .body(ApiResponse.ok("Làm mới phiên đăng nhập thành công", session.response()));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken,
            @RequestHeader(value = "X-Auth-User", required = false) String authUser) {
        authService.logout(refreshToken, authUser);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, buildRefreshCookie("", Duration.ZERO).toString())
                .body(ApiResponse.ok("Đăng xuất thành công", null));
    }

    @PostMapping("/doi-mat-khau")
    public ResponseEntity<ApiResponse<Void>> doiMatKhau(
            @RequestHeader(value = "X-Auth-User", required = false) String authUser,
            @Valid @RequestBody DoiMatKhauRequest request) {
        authService.doiMatKhau(authUser, request);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, buildRefreshCookie("", Duration.ZERO).toString())
                .body(ApiResponse.ok("Đổi mật khẩu thành công. Vui lòng đăng nhập lại.", null));
    }

    @PostMapping("/quen-mat-khau")
    public ResponseEntity<ApiResponse<QuenMatKhauResponse>> quenMatKhau(@RequestBody QuenMatKhauRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Đã tiếp nhận yêu cầu đặt lại mật khẩu", authService.quenMatKhau(request)));
    }

    @PostMapping("/dat-lai-mat-khau")
    public ResponseEntity<ApiResponse<Void>> datLaiMatKhau(@RequestBody XacNhanDatLaiMatKhauRequest request) {
        authService.datLaiMatKhau(request);
        return ResponseEntity.ok(ApiResponse.ok("Đặt lại mật khẩu thành công", null));
    }

    @GetMapping("/accounts")
    public ResponseEntity<ApiResponse<List<AccountDTO>>> getAllAccounts(
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole) {
        return ResponseEntity.ok(ApiResponse.ok(authService.getAllAccounts(authRole)));
    }

    @PostMapping("/accounts")
    public ResponseEntity<ApiResponse<ProvisionAccountResponse>> provisionAccount(
            @RequestBody ProvisionAccountRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Cấp tài khoản mới thành công (mật khẩu tạm chỉ hiển thị 1 lần)",
                        authService.provisionAccount(req, authRole)));
    }

    @PostMapping("/accounts/{id}/reset-password")
    public ResponseEntity<ApiResponse<ProvisionAccountResponse>> resetTemporaryPassword(
            @PathVariable Long id,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole) {
        return ResponseEntity.ok(ApiResponse.ok("Đã cấp lại mật khẩu tạm và buộc đổi khi đăng nhập lần đầu",
                authService.resetTemporaryPassword(id, authRole)));
    }

    @PutMapping("/accounts/{id}/status")
    public ResponseEntity<ApiResponse<AccountDTO>> updateStatus(
            @PathVariable Long id,
            @RequestBody UpdateStatusRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-User", required = false) String authUser) {
        return ResponseEntity.ok(ApiResponse.ok("Cập nhật trạng thái tài khoản thành công",
                authService.updateAccountStatus(id, req != null ? req.getTrangThai() : null, authRole, authUser)));
    }

    @PutMapping("/accounts/{id}/role")
    public ResponseEntity<ApiResponse<AccountDTO>> updateRole(
            @PathVariable Long id,
            @RequestBody UpdateRoleRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-User", required = false) String authUser) {
        return ResponseEntity.ok(ApiResponse.ok("Cập nhật phân quyền tài khoản thành công",
                authService.updateAccountRole(id,
                        req != null ? req.getVaiTro() : null,
                        req != null ? req.getMaKhoa() : null, authRole, authUser)));
    }

    private ResponseCookie buildRefreshCookie(String value, Duration maxAge) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Strict")
                .path("/api/v1/auth")
                .maxAge(maxAge)
                .build();
    }
}
