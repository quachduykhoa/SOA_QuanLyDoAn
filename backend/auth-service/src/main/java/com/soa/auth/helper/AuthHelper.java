package com.soa.auth.helper;

import com.soa.auth.client.UserClient;
import com.soa.auth.client.UserClient.SinhVienSyncDTO;
import com.soa.auth.dto.AuthDTOs.*;
import com.soa.auth.entity.RefreshToken;
import com.soa.auth.entity.TaiKhoan;
import com.soa.auth.repository.RefreshTokenRepository;
import com.soa.auth.repository.TaiKhoanRepository;
import com.soa.auth.security.JwtService;
import com.soa.auth.service.TokenBlacklistService;
import com.soa.common.dto.ApiResponse;
import com.soa.common.security.HmacSigner;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Locale;
import java.util.Set;

@Component
public class AuthHelper {

    private static final Logger log = LoggerFactory.getLogger(AuthHelper.class);
    public static final int MAX_FAILED_LOGINS = 5;
    public static final int LOCKOUT_MINUTES = 15;
    public static final int OTP_EXPIRY_MINUTES = 5;
    public static final int MAX_OTP_ATTEMPTS = 5;
    public static final int REFRESH_TOKEN_DAYS = 7;
    public static final Set<String> VALID_ROLES = Set.of("ADMIN", "QUAN_LY", "GIANG_VIEN", "SINH_VIEN");

    private final TaiKhoanRepository taiKhoanRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtService jwtService;
    private final UserClient userClient;
    private final TokenBlacklistService tokenBlacklistService;
    private final SecureRandom secureRandom = new SecureRandom();

    @Autowired
    public AuthHelper(TaiKhoanRepository taiKhoanRepository,
                      RefreshTokenRepository refreshTokenRepository,
                      JwtService jwtService,
                      UserClient userClient,
                      @Autowired(required = false) TokenBlacklistService tokenBlacklistService) {
        this.taiKhoanRepository = taiKhoanRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.jwtService = jwtService;
        this.userClient = userClient;
        this.tokenBlacklistService = tokenBlacklistService != null ? tokenBlacklistService : new TokenBlacklistService(null);
    }

    public AuthSession issueSession(TaiKhoan tk, String familyId) {
        String accessToken = jwtService.generateToken(tk.getTenDangNhap(), tk.getVaiTro(), tk.getHoTen(),
                tk.getMaDinhDanh(), tk.getMaKhoa(), tk.isMustChangePassword(), familyId);
        tokenBlacklistService.setActiveSession(tk.getTenDangNhap(), familyId);

        String rawRefresh = randomUrlToken(32);
        RefreshToken rt = new RefreshToken();
        rt.setTokenHash(HmacSigner.sha256Hex(rawRefresh));
        rt.setFamilyId(familyId);
        rt.setTenDangNhap(tk.getTenDangNhap());
        rt.setExpiresAt(LocalDateTime.now().plusDays(REFRESH_TOKEN_DAYS));
        rt.setRevoked(false);
        refreshTokenRepository.save(rt);

        return new AuthSession(AuthResponse.authenticated(accessToken, tk, jwtService.getExpirationSeconds()), rawRefresh);
    }

    public void revokeAllSessions(String username) {
        refreshTokenRepository.revokeAllByTenDangNhap(username);
        tokenBlacklistService.revokeUserTokens(username);
    }

    public TaiKhoan findUserOrThrow(String authUser) {
        if (isBlank(authUser)) {
            throw new SecurityException("Thiếu thông tin người dùng đăng nhập");
        }
        return taiKhoanRepository.findByTenDangNhap(authUser.trim())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản"));
    }

    public void checkAccountActive(TaiKhoan tk) {
        if (!"HOAT_DONG".equalsIgnoreCase(tk.getTrangThai())) {
            throw new SecurityException("Tài khoản đã bị khóa hoặc tạm ngừng hoạt động. Vui lòng liên hệ quản trị viên.");
        }
        if (tk.getLockedUntil() != null && LocalDateTime.now().isBefore(tk.getLockedUntil())) {
            throw new SecurityException("Tài khoản tạm khóa do nhập sai mật khẩu quá 5 lần. Vui lòng thử lại sau 15 phút.");
        }
    }

    public void checkUniqueAccount(String username, String email, String maDinhDanh, String dupIdMessage) {
        if (taiKhoanRepository.existsByTenDangNhap(username)) {
            throw new IllegalArgumentException("Tên đăng nhập đã tồn tại trong hệ thống");
        }
        if (email != null && taiKhoanRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email đã được sử dụng bởi tài khoản khác");
        }
        if (maDinhDanh != null && taiKhoanRepository.existsByMaDinhDanh(maDinhDanh)) {
            throw new IllegalArgumentException(dupIdMessage);
        }
    }

    public void dongBoHoSoSv(String maSv, String hoTen, String email) {
        SinhVienSyncDTO existing;
        try {
            ApiResponse<SinhVienSyncDTO> existingRes = userClient.getSinhVienByMa(maSv);
            existing = existingRes != null ? existingRes.data() : null;
        } catch (FeignException.NotFound e) {
            userClient.createSinhVien(new SinhVienSyncDTO(maSv, hoTen, email, "DANG_HOC"));
            return;
        } catch (Exception e) {
            throw new IllegalStateException("Không thể đồng bộ hồ sơ sinh viên với user-service: " + e.getMessage());
        }
        if (existing != null && !isBlank(existing.email()) && !existing.email().trim().equalsIgnoreCase(email)) {
            throw new SecurityException("Mã sinh viên " + maSv + " đã có hồ sơ trong trường với email khác. Không thể chiếm quyền đăng ký.");
        }
    }

    public void validatePasswordStrength(String password) {
        if (password == null || password.length() < 8 || !password.matches(".*[A-Za-z].*") || !password.matches(".*\\d.*")) {
            throw new IllegalArgumentException("Mật khẩu phải dài tối thiểu 8 ký tự, gồm cả chữ cái và chữ số");
        }
    }

    public void requireAdmin(String authRole) {
        if (!"ADMIN".equals(authRole)) {
            throw new SecurityException("Chỉ Quản trị viên hệ thống (ADMIN) mới có quyền quản lý tài khoản");
        }
    }

    public String generateOtp6Digits() {
        return String.format("%06d", secureRandom.nextInt(1_000_000));
    }

    public String generateTemporaryPassword() {
        String[] pools = {"ABCDEFGHJKLMNPQRSTUVWXYZ", "abcdefghijkmnpqrstuvwxyz", "23456789"};
        String all = pools[0] + pools[1] + pools[2];
        char[] chars = new char[12];
        for (int i = 0; i < 3; i++) chars[i] = pools[i].charAt(secureRandom.nextInt(pools[i].length()));
        for (int i = 3; i < 12; i++) chars[i] = all.charAt(secureRandom.nextInt(all.length()));
        for (int i = chars.length - 1; i > 0; i--) {
            int j = secureRandom.nextInt(i + 1);
            char tmp = chars[i];
            chars[i] = chars[j];
            chars[j] = tmp;
        }
        return new String(chars);
    }

    public String randomUrlToken(int bytes) {
        byte[] rand = new byte[bytes];
        secureRandom.nextBytes(rand);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(rand);
    }

    public String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "***";
        int at = email.indexOf('@');
        return email.substring(0, at <= 2 ? 1 : 2) + "***" + email.substring(at);
    }

    public boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    public void recordFailedLogin(TaiKhoan tk) {
        int fails = tk.getFailedLoginAttempts() + 1;
        if (fails >= MAX_FAILED_LOGINS) {
            tk.setFailedLoginAttempts(0);
            tk.setLockedUntil(LocalDateTime.now().plusMinutes(LOCKOUT_MINUTES));
        } else {
            tk.setFailedLoginAttempts(fails);
        }
        taiKhoanRepository.save(tk);
    }

    public void moKhoaDangNhap(TaiKhoan tk) {
        if (tk.getFailedLoginAttempts() > 0 || tk.getLockedUntil() != null) {
            tk.setFailedLoginAttempts(0);
            tk.setLockedUntil(null);
            taiKhoanRepository.save(tk);
        }
    }

    public void kiemTraMaOtp(TaiKhoan tk, String rawOtp) {
        if (tk.getResetOtp() == null || tk.getResetOtpExpiry() == null || LocalDateTime.now().isAfter(tk.getResetOtpExpiry())) {
            throw new IllegalArgumentException("Mã OTP đã hết hạn hoặc chưa được yêu cầu");
        }
        if (!HmacSigner.constantTimeEquals(tk.getResetOtp(), HmacSigner.sha256Hex(rawOtp.trim()))) {
            int attempts = tk.getResetOtpAttempts() + 1;
            tk.setResetOtpAttempts(attempts);
            if (attempts >= MAX_OTP_ATTEMPTS) {
                tk.setResetOtp(null);
                tk.setResetOtpExpiry(null);
            }
            taiKhoanRepository.save(tk);
            throw new IllegalArgumentException("Mã OTP không chính xác");
        }
    }

    public TaiKhoan buildStudentAccount(RegisterRequest req, String encodedPassword) {
        TaiKhoan tk = new TaiKhoan();
        tk.setTenDangNhap(req.tenDangNhap().trim());
        tk.setMatKhau(encodedPassword);
        tk.setHoTen(req.hoTen().trim());
        tk.setEmail(req.email().trim().toLowerCase(Locale.ROOT));
        tk.setVaiTro("SINH_VIEN");
        tk.setMaDinhDanh(req.maSinhVien().trim().toUpperCase(Locale.ROOT));
        tk.setMaKhoa(isBlank(req.maKhoa()) ? null : req.maKhoa().trim().toUpperCase(Locale.ROOT));
        tk.setTrangThai("HOAT_DONG");
        return tk;
    }

    public TaiKhoan taoTaiKhoanDuocCap(ProvisionAccountRequest req, String role, String encodedPassword) {
        TaiKhoan tk = new TaiKhoan();
        tk.setTenDangNhap(req.tenDangNhap().trim());
        tk.setMatKhau(encodedPassword);
        tk.setHoTen(req.hoTen().trim());
        tk.setEmail(isBlank(req.email()) ? null : req.email().trim().toLowerCase(Locale.ROOT));
        tk.setVaiTro(role);
        tk.setMaDinhDanh(isBlank(req.maDinhDanh()) ? null : req.maDinhDanh().trim().toUpperCase(Locale.ROOT));
        tk.setMaKhoa(isBlank(req.maKhoa()) ? null : req.maKhoa().trim().toUpperCase(Locale.ROOT));
        tk.setTrangThai("HOAT_DONG");
        tk.setMustChangePassword(true);
        return tk;
    }

    public void applyPasswordReset(TaiKhoan tk, String encodedPassword) {
        tk.setMatKhau(encodedPassword);
        tk.setMustChangePassword(false);
        tk.setResetOtp(null);
        tk.setResetOtpExpiry(null);
        tk.setResetOtpAttempts(0);
        tk.setFailedLoginAttempts(0);
        tk.setLockedUntil(null);
    }

    public void applyTemporaryPassword(TaiKhoan tk, String encodedPassword) {
        tk.setMatKhau(encodedPassword);
        tk.setMustChangePassword(true);
        tk.setFailedLoginAttempts(0);
        tk.setLockedUntil(null);
    }

    public void applyResetOtp(TaiKhoan tk, String otp) {
        tk.setResetOtp(HmacSigner.sha256Hex(otp));
        tk.setResetOtpExpiry(LocalDateTime.now().plusMinutes(OTP_EXPIRY_MINUTES));
        tk.setResetOtpAttempts(0);
    }

    public void validateLoginRequest(LoginRequest req) {
        if (req == null || isBlank(req.tenDangNhap()) || isBlank(req.matKhau())) {
            throw new IllegalArgumentException("Vui lòng nhập tên đăng nhập và mật khẩu");
        }
    }

    public void validateVerify2faRequest(Verify2faRequest req) {
        if (req == null || isBlank(req.mfaToken()) || isBlank(req.code())) {
            throw new IllegalArgumentException("Vui lòng nhập mã 6 số từ ứng dụng Authenticator");
        }
    }

    public void validateRegisterRequest(RegisterRequest req) {
        if (req == null || isBlank(req.tenDangNhap()) || isBlank(req.matKhau())
                || isBlank(req.hoTen()) || isBlank(req.email()) || isBlank(req.maSinhVien())) {
            throw new IllegalArgumentException("Vui lòng nhập đầy đủ tên đăng nhập, mật khẩu, họ tên, email và mã sinh viên");
        }
        validatePasswordStrength(req.matKhau());
    }

    public void kiemTraDoiMatKhau(String authUser, DoiMatKhauRequest req) {
        if (isBlank(authUser)) throw new SecurityException("Bạn cần đăng nhập để đổi mật khẩu");
        if (req == null || isBlank(req.matKhauCu()) || isBlank(req.matKhauMoi())) {
            throw new IllegalArgumentException("Vui lòng nhập đầy đủ mật khẩu cũ và mật khẩu mới");
        }
        validatePasswordStrength(req.matKhauMoi());
    }

    public String layDinhDanhQuenMk(QuenMatKhauRequest req) {
        String raw = req == null ? null : (!isBlank(req.email()) ? req.email() : req.tenDangNhap());
        if (isBlank(raw)) throw new IllegalArgumentException("Vui lòng cung cấp địa chỉ email hoặc tên đăng nhập");
        return raw.trim();
    }

    public void kiemTraDatLaiMatKhau(XacNhanDatLaiMatKhauRequest req) {
        if (req == null || isBlank(req.email()) || isBlank(req.otp()) || isBlank(req.matKhauMoi())) {
            throw new IllegalArgumentException("Vui lòng nhập đầy đủ email/tên đăng nhập, mã OTP và mật khẩu mới");
        }
        validatePasswordStrength(req.matKhauMoi());
    }

    public String validateProvisionRole(ProvisionAccountRequest req) {
        if (req == null || isBlank(req.tenDangNhap()) || isBlank(req.hoTen()) || isBlank(req.vaiTro())) {
            throw new IllegalArgumentException("Vui lòng nhập đầy đủ tên đăng nhập, họ tên và vai trò");
        }
        return normalizeValidRole(req.vaiTro());
    }

    public String normalizeValidRole(String vaiTro) {
        String role = vaiTro != null ? vaiTro.trim().toUpperCase(Locale.ROOT) : "";
        if (!VALID_ROLES.contains(role)) {
            throw new IllegalArgumentException("Vai trò không hợp lệ. Chỉ chấp nhận: " + VALID_ROLES);
        }
        return role;
    }

    public String normalizeAccountStatus(String trangThai) {
        String status = trangThai != null ? trangThai.trim().toUpperCase(Locale.ROOT) : "";
        if (!"HOAT_DONG".equals(status) && !"BI_KHOA".equals(status)) {
            throw new IllegalArgumentException("Trạng thái chỉ nhận HOAT_DONG hoặc BI_KHOA");
        }
        return status;
    }

    public void checkNotSelfLock(TaiKhoan tk, String status, String authUser) {
        if ("BI_KHOA".equals(status) && tk.getTenDangNhap().equalsIgnoreCase(authUser)) {
            throw new IllegalStateException("Không thể tự khóa tài khoản Quản trị viên đang đăng nhập");
        }
    }

    public void camTuHaQuyenAdmin(TaiKhoan tk, String role, String authUser) {
        if (!"ADMIN".equals(role) && tk.getTenDangNhap().equalsIgnoreCase(authUser)) {
            throw new IllegalStateException("Không thể tự hạ quyền Quản trị viên đang đăng nhập");
        }
    }

    public void checkPasswordMatches(boolean matches, TaiKhoan tk) {
        if (!matches) {
            recordFailedLogin(tk);
            throw new IllegalArgumentException("Tên đăng nhập hoặc mật khẩu không chính xác");
        }
    }

    public void kiemTraMatKhauMoi(boolean matches, String oldPwd, String newPwd) {
        if (!matches) throw new IllegalArgumentException("Mật khẩu cũ không chính xác");
        if (oldPwd.equals(newPwd)) throw new IllegalArgumentException("Mật khẩu mới phải khác mật khẩu hiện tại");
    }

    public void checkTotpSecretReady(TaiKhoan tk) {
        if (isBlank(tk.getTotpSecret())) {
            throw new IllegalStateException("Vui lòng tạo mã QR trước khi bật bảo mật 2 lớp");
        }
    }

    public void checkValidTotp(boolean ok, String message) {
        if (!ok) throw new IllegalArgumentException(message);
    }

    public void validateStoredRefreshToken(RefreshToken stored) {
        if (stored.isRevoked()) {
            log.warn("Phát hiện Refresh Token reuse cho '{}' (family={}) — thu hồi toàn bộ phiên!",
                    stored.getTenDangNhap(), stored.getFamilyId());
            refreshTokenRepository.revokeAllByFamilyId(stored.getFamilyId());
            revokeAllSessions(stored.getTenDangNhap());
            throw new SecurityException("Phát hiện bất thường phiên đăng nhập. Tất cả phiên đã được đăng xuất để bảo vệ tài khoản.");
        }
        if (LocalDateTime.now().isAfter(stored.getExpiresAt())) {
            stored.setRevoked(true);
            refreshTokenRepository.save(stored);
            throw new SecurityException("Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.");
        }
    }

    public void checkActiveForRefresh(TaiKhoan tk) {
        if (!"HOAT_DONG".equalsIgnoreCase(tk.getTrangThai())) {
            revokeAllSessions(tk.getTenDangNhap());
            throw new SecurityException("Tài khoản đã bị khóa");
        }
    }
}
