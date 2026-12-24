package com.soa.auth.dto;

import com.soa.auth.entity.TaiKhoan;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDateTime;

public class AuthDTOs {

    public record LoginRequest(
            @NotBlank(message = "Tên đăng nhập không được để trống") String tenDangNhap,
            @NotBlank(message = "Mật khẩu không được để trống") String matKhau) {}

    public record RegisterRequest(
            @NotBlank(message = "Tên đăng nhập không được để trống") String tenDangNhap,
            @NotBlank(message = "Mật khẩu không được để trống") String matKhau,
            @NotBlank(message = "Họ tên không được để trống") String hoTen,
            @NotBlank(message = "Email không được để trống")
            @Email(message = "Email không đúng định dạng") String email,
            String maSinhVien,
            String maKhoa) {}

    public record AuthResponse(
            String token, String tokenType, String tenDangNhap, String hoTen, String vaiTro,
            String maDinhDanh, String maKhoa, long expiresIn, boolean mustChangePassword,
            boolean totpEnabled, boolean requires2fa, String mfaToken) {

        public AuthResponse {
            if (tokenType == null) tokenType = "Bearer";
        }

        public String getAccessToken() {
            return token;
        }

        public static AuthResponse require2fa(String mfaToken, String tenDangNhap) {
            return new AuthResponse(null, "Bearer", tenDangNhap, null, null, null, null, 0, false, false, true, mfaToken);
        }

        public static AuthResponse authenticated(String token, TaiKhoan tk, long expiresIn) {
            return new AuthResponse(token, "Bearer", tk.getTenDangNhap(), tk.getHoTen(), tk.getVaiTro(),
                    tk.getMaDinhDanh(), tk.getMaKhoa(), expiresIn, tk.isMustChangePassword(), tk.isTotpEnabled(), false, null);
        }
    }

    public record TotpSetupResponse(String secret, String qrImageBase64, String otpAuthUri) {}

    public record Verify2faRequest(
            @NotBlank(message = "Phiên xác thực 2FA không hợp lệ") String mfaToken,
            @NotBlank(message = "Vui lòng nhập mã 6 số từ ứng dụng Authenticator") String code) {}

    public record TotpCodeRequest(
            @NotBlank(message = "Vui lòng nhập mã 6 số từ ứng dụng Authenticator") String code) {}

    public record Disable2faRequest(
            @NotBlank(message = "Vui lòng nhập mật khẩu hiện tại") String matKhau,
            @NotBlank(message = "Vui lòng nhập mã 6 số từ ứng dụng Authenticator") String code) {}

    public record AuthSession(AuthResponse response, String refreshToken) {}

    public record DoiMatKhauRequest(
            @NotBlank(message = "Mật khẩu cũ không được để trống") String matKhauCu,
            @NotBlank(message = "Mật khẩu mới không được để trống") String matKhauMoi) {}

    public record QuenMatKhauRequest(String email, String tenDangNhap) {}

    public record QuenMatKhauResponse(String email, String thongBao) {}

    public record XacNhanDatLaiMatKhauRequest(String email, String otp, String matKhauMoi) {}

    public record AccountDTO(
            Long id, String tenDangNhap, String hoTen, String email, String vaiTro,
            String maDinhDanh, String maKhoa, String trangThai, boolean mustChangePassword,
            LocalDateTime lockedUntil, LocalDateTime createdAt) {
        public static AccountDTO from(TaiKhoan tk) {
            return new AccountDTO(tk.getId(), tk.getTenDangNhap(), tk.getHoTen(), tk.getEmail(),
                    tk.getVaiTro(), tk.getMaDinhDanh(), tk.getMaKhoa(), tk.getTrangThai(),
                    tk.isMustChangePassword(), tk.getLockedUntil(), tk.getCreatedAt());
        }
    }

    public record ProvisionAccountRequest(
            String tenDangNhap, String hoTen, String email, String vaiTro, String maDinhDanh, String maKhoa) {}

    public record ProvisionAccountResponse(AccountDTO account, String temporaryPassword, String note) {}

    public record UpdateStatusRequest(String trangThai) {}

    public record UpdateRoleRequest(String vaiTro, String maKhoa) {}
}
