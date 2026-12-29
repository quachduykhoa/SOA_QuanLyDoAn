package com.soa.auth.controller;

import com.soa.auth.dto.AuthDTOs.*;
import com.soa.auth.security.JwtService;
import com.soa.auth.service.AuthService;
import com.soa.common.dto.ApiResponse;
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
    private static final Duration REFRESH_TTL = Duration.ofDays(7);

    private final AuthService authService;
    private final JwtService jwtService;
    private final boolean cookieSecure;

    public AuthController(AuthService authService,
                          JwtService jwtService,
                          @Value("${app.jwt.cookie-secure:false}") boolean cookieSecure) {
        this.authService = authService;
        this.jwtService = jwtService;
        this.cookieSecure = cookieSecure;
    }

    @GetMapping("/.well-known/jwks.json")
    public Map<String, Object> jwks() {
        return jwtService.getJwks();
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request) {
        AuthSession session = authService.login(request);
        if (session.response().requires2fa()) {
            return ResponseEntity.ok(ApiResponse.ok("Vui lòng nhập mã 6 số từ ứng dụng Authenticator", session.response()));
        }
        return withRefreshCookie(HttpStatus.OK, session.refreshToken(), REFRESH_TTL, "Đăng nhập thành công", session.response());
    }

    @PostMapping("/verify-2fa")
    public ResponseEntity<ApiResponse<AuthResponse>> verify2fa(@Valid @RequestBody Verify2faRequest request) {
        AuthSession session = authService.verify2faLogin(request);
        return withRefreshCookie(HttpStatus.OK, session.refreshToken(), REFRESH_TTL, "Xác thực 2 lớp thành công", session.response());
    }

    @PostMapping("/2fa/setup")
    public ApiResponse<TotpSetupResponse> setup2fa(@RequestHeader(value = "X-Auth-User", required = false) String authUser) {
        return ApiResponse.ok("Đã tạo mã QR bảo mật 2 lớp", authService.setup2fa(authUser));
    }

    @PostMapping("/2fa/enable")
    public ApiResponse<Void> enable2fa(
            @RequestHeader(value = "X-Auth-User", required = false) String authUser,
            @Valid @RequestBody TotpCodeRequest request) {
        authService.enable2fa(authUser, request);
        return ApiResponse.ok("Đã bật bảo mật 2 lớp (Authenticator) thành công", null);
    }

    @PostMapping("/2fa/disable")
    public ApiResponse<Void> disable2fa(
            @RequestHeader(value = "X-Auth-User", required = false) String authUser,
            @Valid @RequestBody Disable2faRequest request) {
        authService.disable2fa(authUser, request);
        return ApiResponse.ok("Đã tắt bảo mật 2 lớp", null);
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest request) {
        AuthSession session = authService.register(request);
        return withRefreshCookie(HttpStatus.CREATED, session.refreshToken(), REFRESH_TTL, "Đăng ký tài khoản thành công", session.response());
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthResponse>> refresh(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        AuthSession session = authService.refresh(refreshToken);
        return withRefreshCookie(HttpStatus.OK, session.refreshToken(), REFRESH_TTL, "Làm mới phiên đăng nhập thành công", session.response());
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken,
            @RequestHeader(value = "X-Auth-User", required = false) String authUser) {
        authService.logout(refreshToken, authUser);
        return withRefreshCookie(HttpStatus.OK, "", Duration.ZERO, "Đăng xuất thành công", null);
    }

    @PostMapping("/doi-mat-khau")
    public ResponseEntity<ApiResponse<Void>> doiMatKhau(
            @RequestHeader(value = "X-Auth-User", required = false) String authUser,
            @Valid @RequestBody DoiMatKhauRequest request) {
        authService.doiMatKhau(authUser, request);
        return withRefreshCookie(HttpStatus.OK, "", Duration.ZERO, "Đổi mật khẩu thành công. Vui lòng đăng nhập lại.", null);
    }

    @PostMapping("/quen-mat-khau")
    public ApiResponse<QuenMatKhauResponse> quenMatKhau(@RequestBody QuenMatKhauRequest request) {
        return ApiResponse.ok("Đã tiếp nhận yêu cầu đặt lại mật khẩu", authService.quenMatKhau(request));
    }

    @PostMapping("/dat-lai-mat-khau")
    public ApiResponse<Void> datLaiMatKhau(@RequestBody XacNhanDatLaiMatKhauRequest request) {
        authService.datLaiMatKhau(request);
        return ApiResponse.ok("Đặt lại mật khẩu thành công", null);
    }

    @GetMapping("/accounts")
    public ApiResponse<List<AccountDTO>> getAllAccounts(@RequestHeader(value = "X-Auth-Role", required = false) String authRole) {
        return ApiResponse.ok(authService.getAllAccounts(authRole));
    }

    @PostMapping("/accounts")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ProvisionAccountResponse> provisionAccount(
            @RequestBody ProvisionAccountRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole) {
        return ApiResponse.ok("Cấp tài khoản mới thành công (mật khẩu tạm chỉ hiển thị 1 lần)",
                authService.provisionAccount(req, authRole));
    }

    @PostMapping("/accounts/{id}/reset-password")
    public ApiResponse<ProvisionAccountResponse> resetTemporaryPassword(
            @PathVariable Long id,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole) {
        return ApiResponse.ok("Đã cấp lại mật khẩu tạm và buộc đổi khi đăng nhập lần đầu",
                authService.resetTemporaryPassword(id, authRole));
    }

    @PutMapping("/accounts/{id}/status")
    public ApiResponse<AccountDTO> updateStatus(
            @PathVariable Long id,
            @RequestBody UpdateStatusRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-User", required = false) String authUser) {
        return ApiResponse.ok("Cập nhật trạng thái tài khoản thành công",
                authService.updateAccountStatus(id, req != null ? req.trangThai() : null, authRole, authUser));
    }

    @PutMapping("/accounts/{id}/role")
    public ApiResponse<AccountDTO> updateRole(
            @PathVariable Long id,
            @RequestBody UpdateRoleRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-User", required = false) String authUser) {
        return ApiResponse.ok("Cập nhật phân quyền tài khoản thành công",
                authService.updateAccountRole(id,
                        req != null ? req.vaiTro() : null,
                        req != null ? req.maKhoa() : null, authRole, authUser));
    }

    private <T> ResponseEntity<ApiResponse<T>> withRefreshCookie(
            HttpStatus status, String value, Duration maxAge, String message, T data) {
        ResponseCookie cookie = ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true).secure(cookieSecure).sameSite(cookieSecure ? "None" : "Lax")
                .path("/api/v1/auth").maxAge(maxAge).build();
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(ApiResponse.ok(message, data));
    }
}
