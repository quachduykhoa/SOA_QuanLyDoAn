package com.soa.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDateTime;

public class AuthDTOs {

    public static class LoginRequest {
        @NotBlank(message = "Tên đăng nhập không được để trống")
        private String tenDangNhap;
        @NotBlank(message = "Mật khẩu không được để trống")
        private String matKhau;

        public LoginRequest() {}
        public LoginRequest(String tenDangNhap, String matKhau) {
            this.tenDangNhap = tenDangNhap;
            this.matKhau = matKhau;
        }

        public String getTenDangNhap() { return tenDangNhap; }
        public void setTenDangNhap(String tenDangNhap) { this.tenDangNhap = tenDangNhap; }
        public String getMatKhau() { return matKhau; }
        public void setMatKhau(String matKhau) { this.matKhau = matKhau; }
    }

    public static class RegisterRequest {
        @NotBlank(message = "Tên đăng nhập không được để trống")
        private String tenDangNhap;
        @NotBlank(message = "Mật khẩu không được để trống")
        private String matKhau;
        @NotBlank(message = "Họ tên không được để trống")
        private String hoTen;
        @NotBlank(message = "Email không được để trống")
        @Email(message = "Email không đúng định dạng")
        private String email;
        private String maSinhVien;
        private String maKhoa;

        public RegisterRequest() {}

        public String getTenDangNhap() { return tenDangNhap; }
        public void setTenDangNhap(String tenDangNhap) { this.tenDangNhap = tenDangNhap; }
        public String getMatKhau() { return matKhau; }
        public void setMatKhau(String matKhau) { this.matKhau = matKhau; }
        public String getHoTen() { return hoTen; }
        public void setHoTen(String hoTen) { this.hoTen = hoTen; }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getMaSinhVien() { return maSinhVien; }
        public void setMaSinhVien(String maSinhVien) { this.maSinhVien = maSinhVien; }
        public String getMaKhoa() { return maKhoa; }
        public void setMaKhoa(String maKhoa) { this.maKhoa = maKhoa; }
    }

    public static class AuthResponse {
        private String token;
        private String tokenType = "Bearer";
        private String tenDangNhap;
        private String hoTen;
        private String vaiTro;
        private String maDinhDanh;
        private String maKhoa;
        private long expiresIn;
        private boolean mustChangePassword;
        private boolean totpEnabled;
        private boolean requires2fa;
        private String mfaToken;

        public AuthResponse() {}

        public static AuthResponse require2fa(String mfaToken, String tenDangNhap) {
            AuthResponse r = new AuthResponse();
            r.setTenDangNhap(tenDangNhap);
            r.setRequires2fa(true);
            r.setMfaToken(mfaToken);
            return r;
        }

        public AuthResponse(String token, String tokenType, String tenDangNhap, String hoTen,
                            String vaiTro, String maDinhDanh, String maKhoa, long expiresIn) {
            this(token, tokenType, tenDangNhap, hoTen, vaiTro, maDinhDanh, maKhoa, expiresIn, false);
        }

        public AuthResponse(String token, String tokenType, String tenDangNhap, String hoTen,
                            String vaiTro, String maDinhDanh, String maKhoa, long expiresIn, boolean mustChangePassword) {
            this.token = token;
            this.tokenType = tokenType != null ? tokenType : "Bearer";
            this.tenDangNhap = tenDangNhap;
            this.hoTen = hoTen;
            this.vaiTro = vaiTro;
            this.maDinhDanh = maDinhDanh;
            this.maKhoa = maKhoa;
            this.expiresIn = expiresIn;
            this.mustChangePassword = mustChangePassword;
        }

        public String getToken() { return token; }
        public void setToken(String token) { this.token = token; }
        public String getAccessToken() { return token; }
        public String getTokenType() { return tokenType; }
        public void setTokenType(String tokenType) { this.tokenType = tokenType; }
        public String getTenDangNhap() { return tenDangNhap; }
        public void setTenDangNhap(String tenDangNhap) { this.tenDangNhap = tenDangNhap; }
        public String getHoTen() { return hoTen; }
        public void setHoTen(String hoTen) { this.hoTen = hoTen; }
        public String getVaiTro() { return vaiTro; }
        public void setVaiTro(String vaiTro) { this.vaiTro = vaiTro; }
        public String getMaDinhDanh() { return maDinhDanh; }
        public void setMaDinhDanh(String maDinhDanh) { this.maDinhDanh = maDinhDanh; }
        public String getMaKhoa() { return maKhoa; }
        public void setMaKhoa(String maKhoa) { this.maKhoa = maKhoa; }
        public long getExpiresIn() { return expiresIn; }
        public void setExpiresIn(long expiresIn) { this.expiresIn = expiresIn; }
        public boolean isMustChangePassword() { return mustChangePassword; }
        public void setMustChangePassword(boolean mustChangePassword) { this.mustChangePassword = mustChangePassword; }
        public boolean isTotpEnabled() { return totpEnabled; }
        public void setTotpEnabled(boolean totpEnabled) { this.totpEnabled = totpEnabled; }
        public boolean isRequires2fa() { return requires2fa; }
        public void setRequires2fa(boolean requires2fa) { this.requires2fa = requires2fa; }
        public String getMfaToken() { return mfaToken; }
        public void setMfaToken(String mfaToken) { this.mfaToken = mfaToken; }
    }

    public record TotpSetupResponse(String secret, String qrImageBase64, String otpAuthUri) {}

    public static class Verify2faRequest {
        @NotBlank(message = "Phiên xác thực 2FA không hợp lệ")
        private String mfaToken;
        @NotBlank(message = "Vui lòng nhập mã 6 số từ ứng dụng Authenticator")
        private String code;

        public String getMfaToken() { return mfaToken; }
        public void setMfaToken(String mfaToken) { this.mfaToken = mfaToken; }
        public String getCode() { return code; }
        public void setCode(String code) { this.code = code; }
    }

    public static class TotpCodeRequest {
        @NotBlank(message = "Vui lòng nhập mã 6 số từ ứng dụng Authenticator")
        private String code;

        public String getCode() { return code; }
        public void setCode(String code) { this.code = code; }
    }

    public static class Disable2faRequest {
        @NotBlank(message = "Vui lòng nhập mật khẩu hiện tại")
        private String matKhau;
        @NotBlank(message = "Vui lòng nhập mã 6 số từ ứng dụng Authenticator")
        private String code;

        public String getMatKhau() { return matKhau; }
        public void setMatKhau(String matKhau) { this.matKhau = matKhau; }
        public String getCode() { return code; }
        public void setCode(String code) { this.code = code; }
    }

    public record AuthSession(AuthResponse response, String refreshToken) {}

    public static class DoiMatKhauRequest {
        @NotBlank(message = "Mật khẩu cũ không được để trống")
        private String matKhauCu;
        @NotBlank(message = "Mật khẩu mới không được để trống")
        private String matKhauMoi;

        public DoiMatKhauRequest() {}
        public String getMatKhauCu() { return matKhauCu; }
        public void setMatKhauCu(String matKhauCu) { this.matKhauCu = matKhauCu; }
        public String getMatKhauMoi() { return matKhauMoi; }
        public void setMatKhauMoi(String matKhauMoi) { this.matKhauMoi = matKhauMoi; }
    }

    public static class QuenMatKhauRequest {
        private String email;
        private String tenDangNhap;

        public QuenMatKhauRequest() {}
        public QuenMatKhauRequest(String email) { this.email = email; }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getTenDangNhap() { return tenDangNhap; }
        public void setTenDangNhap(String tenDangNhap) { this.tenDangNhap = tenDangNhap; }
    }

    public static class QuenMatKhauResponse {
        private String email;
        private String thongBao;

        public QuenMatKhauResponse() {}
        public QuenMatKhauResponse(String email, String thongBao) {
            this.email = email;
            this.thongBao = thongBao;
        }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getThongBao() { return thongBao; }
        public void setThongBao(String thongBao) { this.thongBao = thongBao; }
    }

    public static class XacNhanDatLaiMatKhauRequest {
        private String email;
        private String otp;
        private String matKhauMoi;

        public XacNhanDatLaiMatKhauRequest() {}
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getOtp() { return otp; }
        public void setOtp(String otp) { this.otp = otp; }
        public String getMatKhauMoi() { return matKhauMoi; }
        public void setMatKhauMoi(String matKhauMoi) { this.matKhauMoi = matKhauMoi; }
    }

    public static class AccountDTO {
        private Long id;
        private String tenDangNhap;
        private String hoTen;
        private String email;
        private String vaiTro;
        private String maDinhDanh;
        private String maKhoa;
        private String trangThai;
        private boolean mustChangePassword;
        private LocalDateTime lockedUntil;
        private LocalDateTime createdAt;

        public AccountDTO(Long id, String tenDangNhap, String hoTen, String email, String vaiTro,
                          String maDinhDanh, String maKhoa, String trangThai, boolean mustChangePassword,
                          LocalDateTime lockedUntil, LocalDateTime createdAt) {
            this.id = id;
            this.tenDangNhap = tenDangNhap;
            this.hoTen = hoTen;
            this.email = email;
            this.vaiTro = vaiTro;
            this.maDinhDanh = maDinhDanh;
            this.maKhoa = maKhoa;
            this.trangThai = trangThai;
            this.mustChangePassword = mustChangePassword;
            this.lockedUntil = lockedUntil;
            this.createdAt = createdAt;
        }

        public Long getId() { return id; }
        public String getTenDangNhap() { return tenDangNhap; }
        public String getHoTen() { return hoTen; }
        public String getEmail() { return email; }
        public String getVaiTro() { return vaiTro; }
        public String getMaDinhDanh() { return maDinhDanh; }
        public String getMaKhoa() { return maKhoa; }
        public String getTrangThai() { return trangThai; }
        public boolean isMustChangePassword() { return mustChangePassword; }
        public LocalDateTime getLockedUntil() { return lockedUntil; }
        public LocalDateTime getCreatedAt() { return createdAt; }
    }

    public static class ProvisionAccountRequest {
        private String tenDangNhap;
        private String hoTen;
        private String email;
        private String vaiTro;
        private String maDinhDanh;
        private String maKhoa;

        public String getTenDangNhap() { return tenDangNhap; }
        public void setTenDangNhap(String tenDangNhap) { this.tenDangNhap = tenDangNhap; }
        public String getHoTen() { return hoTen; }
        public void setHoTen(String hoTen) { this.hoTen = hoTen; }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getVaiTro() { return vaiTro; }
        public void setVaiTro(String vaiTro) { this.vaiTro = vaiTro; }
        public String getMaDinhDanh() { return maDinhDanh; }
        public void setMaDinhDanh(String maDinhDanh) { this.maDinhDanh = maDinhDanh; }
        public String getMaKhoa() { return maKhoa; }
        public void setMaKhoa(String maKhoa) { this.maKhoa = maKhoa; }
    }

    public record ProvisionAccountResponse(AccountDTO account, String temporaryPassword, String note) {}

    public static class UpdateStatusRequest {
        private String trangThai;
        public String getTrangThai() { return trangThai; }
        public void setTrangThai(String trangThai) { this.trangThai = trangThai; }
    }

    public static class UpdateRoleRequest {
        private String vaiTro;
        private String maKhoa;
        public String getVaiTro() { return vaiTro; }
        public void setVaiTro(String vaiTro) { this.vaiTro = vaiTro; }
        public String getMaKhoa() { return maKhoa; }
        public void setMaKhoa(String maKhoa) { this.maKhoa = maKhoa; }
    }
}
