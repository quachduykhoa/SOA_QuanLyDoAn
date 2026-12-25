package com.soa.auth.service;

import com.soa.auth.client.UserClient;
import com.soa.auth.client.UserClient.SinhVienSyncDTO;
import com.soa.auth.dto.AuthDTOs.*;
import com.soa.auth.entity.RefreshToken;
import com.soa.auth.entity.TaiKhoan;
import com.soa.auth.repository.RefreshTokenRepository;
import com.soa.auth.repository.TaiKhoanRepository;
import com.soa.auth.security.JwtService;
import com.soa.auth.security.TotpService;
import com.soa.common.dto.ApiResponse;
import com.soa.common.security.HmacSigner;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final int MAX_FAILED_LOGINS = 5;
    private static final int LOCKOUT_MINUTES = 15;
    private static final int OTP_EXPIRY_MINUTES = 5;
    private static final int MAX_OTP_ATTEMPTS = 5;
    private static final int REFRESH_TOKEN_DAYS = 7;
    private static final Set<String> VALID_ROLES = Set.of("ADMIN", "QUAN_LY", "GIANG_VIEN", "SINH_VIEN");

    private final TaiKhoanRepository taiKhoanRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final EmailService emailService;
    private final UserClient userClient;
    private final TokenBlacklistService tokenBlacklistService;
    private final TotpService totpService;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(TaiKhoanRepository taiKhoanRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       EmailService emailService,
                       UserClient userClient,
                       @Autowired(required = false) TokenBlacklistService tokenBlacklistService,
                       @Autowired(required = false) TotpService totpService) {
        this.taiKhoanRepository = taiKhoanRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.emailService = emailService;
        this.userClient = userClient;
        this.tokenBlacklistService = tokenBlacklistService != null ? tokenBlacklistService : new TokenBlacklistService(null);
        this.totpService = totpService != null ? totpService : new TotpService();
    }

    @Transactional(noRollbackFor = {IllegalArgumentException.class, SecurityException.class})
    public AuthSession login(LoginRequest request) {
        if (request == null || isBlank(request.tenDangNhap()) || isBlank(request.matKhau())) {
            throw new IllegalArgumentException("Vui lòng nhập tên đăng nhập và mật khẩu");
        }
        TaiKhoan tk = taiKhoanRepository.findByTenDangNhap(request.tenDangNhap().trim())
                .orElseThrow(() -> new IllegalArgumentException("Tên đăng nhập hoặc mật khẩu không chính xác"));

        assertAccountActive(tk);

        if (!passwordEncoder.matches(request.matKhau(), tk.getMatKhau())) {
            int fails = tk.getFailedLoginAttempts() + 1;
            if (fails >= MAX_FAILED_LOGINS) {
                tk.setFailedLoginAttempts(0);
                tk.setLockedUntil(LocalDateTime.now().plusMinutes(LOCKOUT_MINUTES));
            } else {
                tk.setFailedLoginAttempts(fails);
            }
            taiKhoanRepository.save(tk);
            throw new IllegalArgumentException("Tên đăng nhập hoặc mật khẩu không chính xác");
        }

        if (tk.getFailedLoginAttempts() > 0 || tk.getLockedUntil() != null) {
            tk.setFailedLoginAttempts(0);
            tk.setLockedUntil(null);
            taiKhoanRepository.save(tk);
        }

        if (tk.isTotpEnabled()) {
            String mfaToken = randomUrlToken(24);
            tokenBlacklistService.saveMfaChallenge(mfaToken, tk.getTenDangNhap());
            return new AuthSession(AuthResponse.require2fa(mfaToken, tk.getTenDangNhap()), null);
        }

        refreshTokenRepository.revokeAllByTenDangNhap(tk.getTenDangNhap());
        return issueSession(tk, UUID.randomUUID().toString());
    }

    @Transactional
    public AuthSession verify2faLogin(Verify2faRequest request) {
        if (request == null || isBlank(request.mfaToken()) || isBlank(request.code())) {
            throw new IllegalArgumentException("Vui lòng nhập mã 6 số từ ứng dụng Authenticator");
        }
        String mfaToken = request.mfaToken().trim();
        String username = tokenBlacklistService.getMfaUsername(mfaToken);
        if (username == null) {
            throw new IllegalArgumentException("Phiên xác thực 2FA đã hết hạn, vui lòng đăng nhập lại");
        }
        TaiKhoan tk = taiKhoanRepository.findByTenDangNhap(username)
                .orElseThrow(() -> new IllegalArgumentException("Tài khoản không tồn tại"));
        assertAccountActive(tk);
        if (!tk.isTotpEnabled() || !totpService.verifyCode(tk.getTotpSecret(), request.code())) {
            throw new IllegalArgumentException("Mã xác thực 6 số không đúng hoặc đã hết hạn");
        }
        tokenBlacklistService.deleteMfaChallenge(mfaToken);
        refreshTokenRepository.revokeAllByTenDangNhap(tk.getTenDangNhap());
        return issueSession(tk, UUID.randomUUID().toString());
    }

    @Transactional
    public TotpSetupResponse setup2fa(String authUser) {
        TaiKhoan tk = findUserOrThrow(authUser);
        TotpSetupResponse setup = totpService.createSetup(tk.getTenDangNhap());
        tk.setTotpSecret(setup.secret());
        tk.setTotpEnabled(false);
        taiKhoanRepository.save(tk);
        return setup;
    }

    @Transactional
    public void enable2fa(String authUser, TotpCodeRequest request) {
        TaiKhoan tk = findUserOrThrow(authUser);
        if (isBlank(tk.getTotpSecret())) {
            throw new IllegalStateException("Vui lòng tạo mã QR trước khi bật bảo mật 2 lớp");
        }
        if (request == null || !totpService.verifyCode(tk.getTotpSecret(), request.code())) {
            throw new IllegalArgumentException("Mã 6 số không đúng. Vui lòng kiểm tra lại ứng dụng Authenticator");
        }
        tk.setTotpEnabled(true);
        taiKhoanRepository.save(tk);
    }

    @Transactional
    public void disable2fa(String authUser, Disable2faRequest request) {
        TaiKhoan tk = findUserOrThrow(authUser);
        if (request == null || !passwordEncoder.matches(request.matKhau(), tk.getMatKhau())) {
            throw new IllegalArgumentException("Mật khẩu hiện tại không đúng");
        }
        if (!tk.isTotpEnabled() || !totpService.verifyCode(tk.getTotpSecret(), request.code())) {
            throw new IllegalArgumentException("Mã 6 số không đúng");
        }
        tk.setTotpEnabled(false);
        tk.setTotpSecret(null);
        taiKhoanRepository.save(tk);
    }

    @Transactional
    public AuthSession register(RegisterRequest request) {
        if (request == null || isBlank(request.tenDangNhap()) || isBlank(request.matKhau())
                || isBlank(request.hoTen()) || isBlank(request.email()) || isBlank(request.maSinhVien())) {
            throw new IllegalArgumentException("Vui lòng nhập đầy đủ tên đăng nhập, mật khẩu, họ tên, email và mã sinh viên");
        }
        if (!request.email().contains("@")) {
            throw new IllegalArgumentException("Địa chỉ email không hợp lệ");
        }
        validatePasswordStrength(request.matKhau());

        String username = request.tenDangNhap().trim();
        String maSv = request.maSinhVien().trim().toUpperCase(Locale.ROOT);
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String hoTen = request.hoTen().trim();

        checkUniqueAccount(username, email, maSv, "Mã sinh viên này đã có tài khoản trong hệ thống");
        ensureStudentProfileSafe(maSv, hoTen, email);

        TaiKhoan tk = new TaiKhoan();
        tk.setTenDangNhap(username);
        tk.setMatKhau(passwordEncoder.encode(request.matKhau()));
        tk.setHoTen(hoTen);
        tk.setEmail(email);
        tk.setVaiTro("SINH_VIEN");
        tk.setMaDinhDanh(maSv);
        tk.setMaKhoa(isBlank(request.maKhoa()) ? null : request.maKhoa().trim().toUpperCase(Locale.ROOT));
        tk.setTrangThai("HOAT_DONG");
        taiKhoanRepository.save(tk);

        refreshTokenRepository.revokeAllByTenDangNhap(tk.getTenDangNhap());
        return issueSession(tk, UUID.randomUUID().toString());
    }

    @Transactional(noRollbackFor = SecurityException.class)
    public AuthSession refresh(String rawRefreshToken) {
        if (isBlank(rawRefreshToken)) {
            throw new SecurityException("Phiên đăng nhập không hợp lệ hoặc đã hết hạn");
        }
        RefreshToken stored = refreshTokenRepository.findByTokenHash(HmacSigner.sha256Hex(rawRefreshToken.trim()))
                .orElseThrow(() -> new SecurityException("Phiên đăng nhập không hợp lệ"));

        if (stored.isRevoked()) {
            log.warn("Phát hiện Refresh Token reuse cho tài khoản '{}' (family={}) — thu hồi toàn bộ phiên!",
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

        TaiKhoan tk = taiKhoanRepository.findByTenDangNhap(stored.getTenDangNhap())
                .orElseThrow(() -> new SecurityException("Tài khoản không tồn tại"));
        if (!"HOAT_DONG".equalsIgnoreCase(tk.getTrangThai())) {
            revokeAllSessions(tk.getTenDangNhap());
            throw new SecurityException("Tài khoản đã bị khóa");
        }

        stored.setRevoked(true);
        refreshTokenRepository.save(stored);
        return issueSession(tk, stored.getFamilyId());
    }

    @Transactional
    public void logout(String rawRefreshToken, String authUser) {
        if (!isBlank(rawRefreshToken)) {
            refreshTokenRepository.findByTokenHash(HmacSigner.sha256Hex(rawRefreshToken.trim())).ifPresent(rt -> {
                refreshTokenRepository.revokeAllByFamilyId(rt.getFamilyId());
                tokenBlacklistService.revokeUserTokens(rt.getTenDangNhap());
            });
        }
        if (!isBlank(authUser)) {
            revokeAllSessions(authUser.trim());
        }
    }

    @Transactional
    public void doiMatKhau(String authUser, DoiMatKhauRequest request) {
        if (isBlank(authUser)) {
            throw new SecurityException("Bạn cần đăng nhập để đổi mật khẩu");
        }
        if (request == null || isBlank(request.matKhauCu()) || isBlank(request.matKhauMoi())) {
            throw new IllegalArgumentException("Vui lòng nhập đầy đủ mật khẩu cũ và mật khẩu mới");
        }
        validatePasswordStrength(request.matKhauMoi());

        TaiKhoan tk = taiKhoanRepository.findByTenDangNhap(authUser.trim())
                .orElseThrow(() -> new IllegalArgumentException("Tài khoản không tồn tại"));
        if (!passwordEncoder.matches(request.matKhauCu(), tk.getMatKhau())) {
            throw new IllegalArgumentException("Mật khẩu cũ không chính xác");
        }
        if (request.matKhauCu().equals(request.matKhauMoi())) {
            throw new IllegalArgumentException("Mật khẩu mới phải khác mật khẩu hiện tại");
        }

        tk.setMatKhau(passwordEncoder.encode(request.matKhauMoi()));
        tk.setMustChangePassword(false);
        taiKhoanRepository.save(tk);
        revokeAllSessions(tk.getTenDangNhap());
    }

    @Transactional
    public QuenMatKhauResponse quenMatKhau(QuenMatKhauRequest request) {
        String raw = null;
        if (request != null) {
            raw = !isBlank(request.email()) ? request.email() : request.tenDangNhap();
        }
        if (isBlank(raw)) {
            throw new IllegalArgumentException("Vui lòng cung cấp địa chỉ email hoặc tên đăng nhập");
        }
        String identifier = raw.trim();

        String genericMsg = "Nếu tài khoản tồn tại và có email hợp lệ, mã OTP hiệu lực 5 phút đã được gửi tới email đăng ký.";
        Optional<TaiKhoan> tkOpt = taiKhoanRepository.findByEmail(identifier)
                .or(() -> taiKhoanRepository.findByTenDangNhap(identifier));
        if (tkOpt.isEmpty() || isBlank(tkOpt.get().getEmail())) {
            return new QuenMatKhauResponse(maskEmail(identifier), genericMsg);
        }

        TaiKhoan tk = tkOpt.get();
        String email = tk.getEmail().trim();
        String otp = String.format("%06d", secureRandom.nextInt(1_000_000));
        tk.setResetOtp(HmacSigner.sha256Hex(otp));
        tk.setResetOtpExpiry(LocalDateTime.now().plusMinutes(OTP_EXPIRY_MINUTES));
        tk.setResetOtpAttempts(0);
        taiKhoanRepository.save(tk);

        emailService.sendPasswordResetOtpEmail(email, tk.getHoTen(), otp);
        return new QuenMatKhauResponse(maskEmail(email), genericMsg);
    }

    @Transactional(noRollbackFor = {IllegalArgumentException.class, SecurityException.class})
    public void datLaiMatKhau(XacNhanDatLaiMatKhauRequest request) {
        if (request == null || isBlank(request.email()) || isBlank(request.otp()) || isBlank(request.matKhauMoi())) {
            throw new IllegalArgumentException("Vui lòng nhập đầy đủ email/tên đăng nhập, mã OTP và mật khẩu mới");
        }
        validatePasswordStrength(request.matKhauMoi());

        String identifier = request.email().trim();
        TaiKhoan tk = taiKhoanRepository.findByEmail(identifier)
                .or(() -> taiKhoanRepository.findByTenDangNhap(identifier))
                .orElseThrow(() -> new IllegalArgumentException("Mã OTP không hợp lệ hoặc đã hết hạn"));

        if (tk.getResetOtp() == null || tk.getResetOtpExpiry() == null || LocalDateTime.now().isAfter(tk.getResetOtpExpiry())) {
            throw new IllegalArgumentException("Mã OTP đã hết hạn hoặc chưa được yêu cầu");
        }
        if (!HmacSigner.constantTimeEquals(tk.getResetOtp(), HmacSigner.sha256Hex(request.otp().trim()))) {
            int attempts = tk.getResetOtpAttempts() + 1;
            tk.setResetOtpAttempts(attempts);
            if (attempts >= MAX_OTP_ATTEMPTS) {
                tk.setResetOtp(null);
                tk.setResetOtpExpiry(null);
            }
            taiKhoanRepository.save(tk);
            throw new IllegalArgumentException("Mã OTP không chính xác");
        }

        tk.setMatKhau(passwordEncoder.encode(request.matKhauMoi()));
        tk.setMustChangePassword(false);
        tk.setResetOtp(null);
        tk.setResetOtpExpiry(null);
        tk.setResetOtpAttempts(0);
        tk.setFailedLoginAttempts(0);
        tk.setLockedUntil(null);
        taiKhoanRepository.save(tk);
        revokeAllSessions(tk.getTenDangNhap());
    }

    public List<AccountDTO> getAllAccounts(String authRole) {
        requireAdmin(authRole);
        return taiKhoanRepository.findAll().stream().map(AccountDTO::from).toList();
    }

    @Transactional
    public ProvisionAccountResponse provisionAccount(ProvisionAccountRequest req, String authRole) {
        requireAdmin(authRole);
        if (req == null || isBlank(req.tenDangNhap()) || isBlank(req.hoTen()) || isBlank(req.vaiTro())) {
            throw new IllegalArgumentException("Vui lòng nhập đầy đủ tên đăng nhập, họ tên và vai trò");
        }
        String username = req.tenDangNhap().trim();
        String role = req.vaiTro().trim().toUpperCase(Locale.ROOT);
        if (!VALID_ROLES.contains(role)) {
            throw new IllegalArgumentException("Vai trò không hợp lệ. Chỉ chấp nhận: " + VALID_ROLES);
        }
        String email = isBlank(req.email()) ? null : req.email().trim().toLowerCase(Locale.ROOT);
        String maDinhDanh = isBlank(req.maDinhDanh()) ? null : req.maDinhDanh().trim().toUpperCase(Locale.ROOT);
        checkUniqueAccount(username, email, maDinhDanh, "Mã định danh đã được gắn với tài khoản khác");

        String tempPassword = generateTemporaryPassword();
        TaiKhoan tk = new TaiKhoan();
        tk.setTenDangNhap(username);
        tk.setMatKhau(passwordEncoder.encode(tempPassword));
        tk.setHoTen(req.hoTen().trim());
        tk.setEmail(email);
        tk.setVaiTro(role);
        tk.setMaDinhDanh(maDinhDanh);
        tk.setMaKhoa(isBlank(req.maKhoa()) ? null : req.maKhoa().trim().toUpperCase(Locale.ROOT));
        tk.setTrangThai("HOAT_DONG");
        tk.setMustChangePassword(true);
        TaiKhoan saved = taiKhoanRepository.save(tk);

        return new ProvisionAccountResponse(
                AccountDTO.from(saved),
                tempPassword,
                "Mật khẩu tạm ngẫu nhiên chỉ hiển thị 1 lần. Người dùng bắt buộc đổi mật khẩu ngay khi đăng nhập lần đầu.");
    }

    @Transactional
    public ProvisionAccountResponse resetTemporaryPassword(Long id, String authRole) {
        requireAdmin(authRole);
        TaiKhoan tk = taiKhoanRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản: " + id));
        String tempPassword = generateTemporaryPassword();
        tk.setMatKhau(passwordEncoder.encode(tempPassword));
        tk.setMustChangePassword(true);
        tk.setFailedLoginAttempts(0);
        tk.setLockedUntil(null);
        TaiKhoan saved = taiKhoanRepository.save(tk);
        revokeAllSessions(saved.getTenDangNhap());

        return new ProvisionAccountResponse(
                AccountDTO.from(saved),
                tempPassword,
                "Đã thu hồi mọi phiên cũ. Người dùng bắt buộc đổi mật khẩu ở lần đăng nhập kế tiếp.");
    }

    @Transactional
    public AccountDTO updateAccountStatus(Long id, String trangThai, String authRole, String authUser) {
        requireAdmin(authRole);
        String normalized = trangThai != null ? trangThai.trim().toUpperCase(Locale.ROOT) : "";
        if (!"HOAT_DONG".equals(normalized) && !"BI_KHOA".equals(normalized)) {
            throw new IllegalArgumentException("Trạng thái chỉ nhận HOAT_DONG hoặc BI_KHOA");
        }
        TaiKhoan tk = taiKhoanRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản: " + id));
        if ("BI_KHOA".equals(normalized) && tk.getTenDangNhap().equalsIgnoreCase(authUser)) {
            throw new IllegalStateException("Không thể tự khóa tài khoản Quản trị viên đang đăng nhập");
        }
        tk.setTrangThai(normalized);
        if ("HOAT_DONG".equals(normalized)) {
            tk.setFailedLoginAttempts(0);
            tk.setLockedUntil(null);
        } else {
            revokeAllSessions(tk.getTenDangNhap());
        }
        return AccountDTO.from(taiKhoanRepository.save(tk));
    }

    @Transactional
    public AccountDTO updateAccountRole(Long id, String vaiTro, String maKhoa, String authRole, String authUser) {
        requireAdmin(authRole);
        String normalizedRole = vaiTro != null ? vaiTro.trim().toUpperCase(Locale.ROOT) : "";
        if (!VALID_ROLES.contains(normalizedRole)) {
            throw new IllegalArgumentException("Vai trò không hợp lệ. Chỉ chấp nhận: " + VALID_ROLES);
        }
        TaiKhoan tk = taiKhoanRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản: " + id));
        if (!"ADMIN".equals(normalizedRole) && tk.getTenDangNhap().equalsIgnoreCase(authUser)) {
            throw new IllegalStateException("Không thể tự hạ quyền Quản trị viên đang đăng nhập");
        }
        tk.setVaiTro(normalizedRole);
        tk.setMaKhoa(isBlank(maKhoa) ? null : maKhoa.trim().toUpperCase(Locale.ROOT));
        revokeAllSessions(tk.getTenDangNhap());
        return AccountDTO.from(taiKhoanRepository.save(tk));
    }

    private AuthSession issueSession(TaiKhoan tk, String familyId) {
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

    private void revokeAllSessions(String username) {
        refreshTokenRepository.revokeAllByTenDangNhap(username);
        tokenBlacklistService.revokeUserTokens(username);
    }

    private TaiKhoan findUserOrThrow(String authUser) {
        if (isBlank(authUser)) {
            throw new SecurityException("Thiếu thông tin người dùng đăng nhập");
        }
        return taiKhoanRepository.findByTenDangNhap(authUser.trim())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản"));
    }

    private void checkUniqueAccount(String username, String email, String maDinhDanh, String dupIdMessage) {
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

    private void assertAccountActive(TaiKhoan tk) {
        if (!"HOAT_DONG".equalsIgnoreCase(tk.getTrangThai())) {
            throw new SecurityException("Tài khoản đã bị khóa hoặc tạm ngừng hoạt động. Vui lòng liên hệ quản trị viên.");
        }
        if (tk.getLockedUntil() != null && LocalDateTime.now().isBefore(tk.getLockedUntil())) {
            throw new SecurityException("Tài khoản tạm khóa do nhập sai mật khẩu quá 5 lần. Vui lòng thử lại sau 15 phút.");
        }
    }

    private void ensureStudentProfileSafe(String maSv, String hoTen, String email) {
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

    private void validatePasswordStrength(String password) {
        if (password == null || password.length() < 8 || !password.matches(".*[A-Za-z].*") || !password.matches(".*\\d.*")) {
            throw new IllegalArgumentException("Mật khẩu phải dài tối thiểu 8 ký tự, gồm cả chữ cái và chữ số");
        }
    }

    private void requireAdmin(String authRole) {
        if (!"ADMIN".equals(authRole)) {
            throw new SecurityException("Chỉ Quản trị viên hệ thống (ADMIN) mới có quyền quản lý tài khoản");
        }
    }

    private String generateTemporaryPassword() {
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

    private String randomUrlToken(int bytes) {
        byte[] rand = new byte[bytes];
        secureRandom.nextBytes(rand);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(rand);
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "***";
        int at = email.indexOf('@');
        return email.substring(0, at <= 2 ? 1 : 2) + "***" + email.substring(at);
    }

    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
