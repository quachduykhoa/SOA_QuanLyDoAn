package com.soa.auth.service;

import com.soa.auth.client.UserClient;
import com.soa.auth.client.UserClient.SinhVienSyncDTO;
import com.soa.auth.dto.ApiResponse;
import com.soa.auth.dto.AuthDTOs.*;
import com.soa.auth.entity.RefreshToken;
import com.soa.auth.entity.TaiKhoan;
import com.soa.auth.repository.RefreshTokenRepository;
import com.soa.auth.repository.TaiKhoanRepository;
import com.soa.auth.security.JwtService;
import com.soa.auth.security.TotpService;
import com.soa.auth.service.interfaces.IAuthService;
import com.soa.common.security.HmacSigner;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AuthService implements IAuthService {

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
    private final Map<String, String> localMfaTokens = new ConcurrentHashMap<>();

    public AuthService(TaiKhoanRepository taiKhoanRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       EmailService emailService,
                       UserClient userClient) {
        this(taiKhoanRepository, refreshTokenRepository, passwordEncoder, jwtService, emailService, userClient, null, new TotpService());
    }

    @org.springframework.beans.factory.annotation.Autowired
    public AuthService(TaiKhoanRepository taiKhoanRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       EmailService emailService,
                       UserClient userClient,
                       @org.springframework.beans.factory.annotation.Autowired(required = false) TokenBlacklistService tokenBlacklistService,
                       @org.springframework.beans.factory.annotation.Autowired(required = false) TotpService totpService) {
        this.taiKhoanRepository = taiKhoanRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.emailService = emailService;
        this.userClient = userClient;
        this.tokenBlacklistService = tokenBlacklistService;
        this.totpService = totpService != null ? totpService : new TotpService();
    }

    private void revokeAccessTokens(String username) {
        if (tokenBlacklistService != null) {
            tokenBlacklistService.revokeUserTokens(username);
        }
    }

    @Override
    @Transactional(noRollbackFor = {IllegalArgumentException.class, SecurityException.class})
    public AuthSession login(LoginRequest request) {
        if (request == null || isBlank(request.getTenDangNhap()) || isBlank(request.getMatKhau())) {
            throw new IllegalArgumentException("Vui lòng nhập tên đăng nhập và mật khẩu");
        }
        TaiKhoan tk = taiKhoanRepository.findByTenDangNhap(request.getTenDangNhap().trim())
                .orElseThrow(() -> new IllegalArgumentException("Tên đăng nhập hoặc mật khẩu không chính xác"));

        if (!"HOAT_DONG".equalsIgnoreCase(tk.getTrangThai())) {
            throw new SecurityException("Tài khoản đã bị khóa hoặc tạm ngừng hoạt động. Vui lòng liên hệ quản trị viên.");
        }
        if (tk.getLockedUntil() != null && LocalDateTime.now().isBefore(tk.getLockedUntil())) {
            throw new SecurityException("Tài khoản tạm khóa do nhập sai mật khẩu quá 5 lần. Vui lòng thử lại sau 15 phút.");
        }

        if (!passwordEncoder.matches(request.getMatKhau(), tk.getMatKhau())) {
            recordFailedLogin(tk);
            throw new IllegalArgumentException("Tên đăng nhập hoặc mật khẩu không chính xác");
        }

        if (tk.getFailedLoginAttempts() > 0 || tk.getLockedUntil() != null) {
            tk.setFailedLoginAttempts(0);
            tk.setLockedUntil(null);
            taiKhoanRepository.save(tk);
        }

        if (tk.isTotpEnabled()) {
            String mfaToken = createMfaChallenge(tk.getTenDangNhap());
            return new AuthSession(AuthResponse.require2fa(mfaToken, tk.getTenDangNhap()), null);
        }

        refreshTokenRepository.revokeAllByTenDangNhap(tk.getTenDangNhap());
        return issueSession(tk, UUID.randomUUID().toString());
    }

    @Override
    @Transactional
    public AuthSession verify2faLogin(Verify2faRequest request) {
        if (request == null || isBlank(request.getMfaToken()) || isBlank(request.getCode())) {
            throw new IllegalArgumentException("Vui lòng nhập mã 6 số từ ứng dụng Authenticator");
        }
        String username = getMfaUsername(request.getMfaToken().trim());
        if (username == null) {
            throw new IllegalArgumentException("Phiên xác thực 2FA đã hết hạn, vui lòng đăng nhập lại");
        }
        TaiKhoan tk = taiKhoanRepository.findByTenDangNhap(username)
                .orElseThrow(() -> new IllegalArgumentException("Tài khoản không tồn tại"));
        if (!tk.isTotpEnabled() || !totpService.verifyCode(tk.getTotpSecret(), request.getCode())) {
            throw new IllegalArgumentException("Mã xác thực 6 số không đúng hoặc đã hết hạn");
        }
        deleteMfaChallenge(request.getMfaToken().trim());
        refreshTokenRepository.revokeAllByTenDangNhap(tk.getTenDangNhap());
        return issueSession(tk, UUID.randomUUID().toString());
    }

    @Override
    @Transactional
    public TotpSetupResponse setup2fa(String authUser) {
        TaiKhoan tk = findUserOrThrow(authUser);
        String secret = totpService.generateSecret();
        tk.setTotpSecret(secret);
        tk.setTotpEnabled(false);
        taiKhoanRepository.save(tk);
        String qrBase64 = totpService.buildQrBase64(tk.getTenDangNhap(), secret);
        String otpAuthUri = totpService.buildQrData(tk.getTenDangNhap(), secret).getUri();
        return new TotpSetupResponse(secret, qrBase64, otpAuthUri);
    }

    @Override
    @Transactional
    public void enable2fa(String authUser, TotpCodeRequest request) {
        TaiKhoan tk = findUserOrThrow(authUser);
        if (isBlank(tk.getTotpSecret())) {
            throw new IllegalStateException("Vui lòng tạo mã QR trước khi bật bảo mật 2 lớp");
        }
        if (request == null || !totpService.verifyCode(tk.getTotpSecret(), request.getCode())) {
            throw new IllegalArgumentException("Mã 6 số không đúng. Vui lòng kiểm tra lại ứng dụng Authenticator");
        }
        tk.setTotpEnabled(true);
        taiKhoanRepository.save(tk);
    }

    @Override
    @Transactional
    public void disable2fa(String authUser, Disable2faRequest request) {
        TaiKhoan tk = findUserOrThrow(authUser);
        if (request == null || !passwordEncoder.matches(request.getMatKhau(), tk.getMatKhau())) {
            throw new IllegalArgumentException("Mật khẩu hiện tại không đúng");
        }
        if (!tk.isTotpEnabled() || !totpService.verifyCode(tk.getTotpSecret(), request.getCode())) {
            throw new IllegalArgumentException("Mã 6 số không đúng");
        }
        tk.setTotpEnabled(false);
        tk.setTotpSecret(null);
        taiKhoanRepository.save(tk);
    }

    private TaiKhoan findUserOrThrow(String authUser) {
        if (isBlank(authUser)) {
            throw new SecurityException("Thiếu thông tin người dùng đăng nhập");
        }
        return taiKhoanRepository.findByTenDangNhap(authUser.trim())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản"));
    }

    private String createMfaChallenge(String username) {
        byte[] rand = new byte[24];
        secureRandom.nextBytes(rand);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(rand);
        if (tokenBlacklistService != null) {
            tokenBlacklistService.saveMfaChallenge(token, username);
        } else {
            localMfaTokens.put(token, username);
        }
        return token;
    }

    private String getMfaUsername(String token) {
        return tokenBlacklistService != null
                ? tokenBlacklistService.getMfaUsername(token)
                : localMfaTokens.get(token);
    }

    private void deleteMfaChallenge(String token) {
        if (tokenBlacklistService != null) {
            tokenBlacklistService.deleteMfaChallenge(token);
        } else {
            localMfaTokens.remove(token);
        }
    }

    private void recordFailedLogin(TaiKhoan tk) {
        int fails = tk.getFailedLoginAttempts() + 1;
        tk.setFailedLoginAttempts(fails);
        if (fails >= MAX_FAILED_LOGINS) {
            tk.setLockedUntil(LocalDateTime.now().plusMinutes(LOCKOUT_MINUTES));
            tk.setFailedLoginAttempts(0);
        }
        taiKhoanRepository.save(tk);
    }

    @Override
    @Transactional
    public AuthSession register(RegisterRequest request) {
        validateRegisterRequest(request);
        validatePasswordStrength(request.getMatKhau());

        String username = request.getTenDangNhap().trim();
        String maSv = request.getMaSinhVien().trim().toUpperCase(Locale.ROOT);
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        String hoTen = request.getHoTen().trim();

        checkUniqueAccount(username, email, maSv, "Mã sinh viên này đã có tài khoản trong hệ thống");

        ensureStudentProfileSafe(maSv, hoTen, email);

        TaiKhoan tk = new TaiKhoan();
        tk.setTenDangNhap(username);
        tk.setMatKhau(passwordEncoder.encode(request.getMatKhau()));
        tk.setHoTen(hoTen);
        tk.setEmail(email);
        tk.setVaiTro("SINH_VIEN");
        tk.setMaDinhDanh(maSv);
        tk.setMaKhoa(isBlank(request.getMaKhoa()) ? null : request.getMaKhoa().trim().toUpperCase(Locale.ROOT));
        tk.setTrangThai("HOAT_DONG");
        taiKhoanRepository.save(tk);

        refreshTokenRepository.revokeAllByTenDangNhap(tk.getTenDangNhap());
        return issueSession(tk, UUID.randomUUID().toString());
    }

    @Override
    @Transactional(noRollbackFor = SecurityException.class)
    public AuthSession refresh(String rawRefreshToken) {
        if (isBlank(rawRefreshToken)) {
            throw new SecurityException("Phiên đăng nhập không hợp lệ hoặc đã hết hạn");
        }
        String hash = HmacSigner.sha256Hex(rawRefreshToken.trim());
        RefreshToken stored = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new SecurityException("Phiên đăng nhập không hợp lệ"));

        if (stored.isRevoked()) {
            log.warn("Phát hiện Refresh Token reuse cho tài khoản '{}' (family={}) — thu hồi toàn bộ phiên!",
                    stored.getTenDangNhap(), stored.getFamilyId());
            refreshTokenRepository.revokeAllByFamilyId(stored.getFamilyId());
            refreshTokenRepository.revokeAllByTenDangNhap(stored.getTenDangNhap());
            revokeAccessTokens(stored.getTenDangNhap());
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
            refreshTokenRepository.revokeAllByTenDangNhap(tk.getTenDangNhap());
            throw new SecurityException("Tài khoản đã bị khóa");
        }

        stored.setRevoked(true);
        refreshTokenRepository.save(stored);
        return issueSession(tk, stored.getFamilyId());
    }

    @Override
    @Transactional
    public void logout(String rawRefreshToken, String authUser) {
        if (!isBlank(rawRefreshToken)) {
            String hash = HmacSigner.sha256Hex(rawRefreshToken.trim());
            refreshTokenRepository.findByTokenHash(hash).ifPresent(rt -> {
                refreshTokenRepository.revokeAllByFamilyId(rt.getFamilyId());
                revokeAccessTokens(rt.getTenDangNhap());
            });
        }
        if (!isBlank(authUser)) {
            refreshTokenRepository.revokeAllByTenDangNhap(authUser.trim());
            revokeAccessTokens(authUser.trim());
        }
    }

    @Override
    @Transactional
    public void doiMatKhau(String authUser, DoiMatKhauRequest request) {
        if (isBlank(authUser)) {
            throw new SecurityException("Bạn cần đăng nhập để đổi mật khẩu");
        }
        if (request == null || isBlank(request.getMatKhauCu()) || isBlank(request.getMatKhauMoi())) {
            throw new IllegalArgumentException("Vui lòng nhập đầy đủ mật khẩu cũ và mật khẩu mới");
        }
        validatePasswordStrength(request.getMatKhauMoi());

        TaiKhoan tk = taiKhoanRepository.findByTenDangNhap(authUser.trim())
                .orElseThrow(() -> new IllegalArgumentException("Tài khoản không tồn tại"));
        if (!passwordEncoder.matches(request.getMatKhauCu(), tk.getMatKhau())) {
            throw new IllegalArgumentException("Mật khẩu cũ không chính xác");
        }
        if (request.getMatKhauCu().equals(request.getMatKhauMoi())) {
            throw new IllegalArgumentException("Mật khẩu mới phải khác mật khẩu hiện tại");
        }

        tk.setMatKhau(passwordEncoder.encode(request.getMatKhauMoi()));
        tk.setMustChangePassword(false);
        taiKhoanRepository.save(tk);
        refreshTokenRepository.revokeAllByTenDangNhap(tk.getTenDangNhap());
        revokeAccessTokens(tk.getTenDangNhap());
    }

    @Override
    @Transactional
    public QuenMatKhauResponse quenMatKhau(QuenMatKhauRequest request) {
        String identifier = request != null && !isBlank(request.getEmail())
                ? request.getEmail().trim()
                : (request != null && !isBlank(request.getTenDangNhap()) ? request.getTenDangNhap().trim() : null);
        if (identifier == null) {
            throw new IllegalArgumentException("Vui lòng cung cấp địa chỉ email hoặc tên đăng nhập");
        }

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

    @Override
    @Transactional(noRollbackFor = {IllegalArgumentException.class, SecurityException.class})
    public void datLaiMatKhau(XacNhanDatLaiMatKhauRequest request) {
        if (request == null || isBlank(request.getEmail()) || isBlank(request.getOtp()) || isBlank(request.getMatKhauMoi())) {
            throw new IllegalArgumentException("Vui lòng nhập đầy đủ email/tên đăng nhập, mã OTP và mật khẩu mới");
        }
        validatePasswordStrength(request.getMatKhauMoi());

        String identifier = request.getEmail().trim();
        TaiKhoan tk = taiKhoanRepository.findByEmail(identifier)
                .or(() -> taiKhoanRepository.findByTenDangNhap(identifier))
                .orElseThrow(() -> new IllegalArgumentException("Mã OTP không hợp lệ hoặc đã hết hạn"));

        checkResetOtp(tk, request.getOtp().trim());
        saveNewPasswordAndRevoke(tk, request.getMatKhauMoi());
    }

    private void checkResetOtp(TaiKhoan tk, String rawOtp) {
        if (tk.getResetOtp() == null || tk.getResetOtpExpiry() == null
                || LocalDateTime.now().isAfter(tk.getResetOtpExpiry())) {
            throw new IllegalArgumentException("Mã OTP đã hết hạn hoặc chưa được yêu cầu");
        }
        String submittedHash = HmacSigner.sha256Hex(rawOtp);
        if (!HmacSigner.constantTimeEquals(tk.getResetOtp(), submittedHash)) {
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

    private void saveNewPasswordAndRevoke(TaiKhoan tk, String newPassword) {
        tk.setMatKhau(passwordEncoder.encode(newPassword));
        tk.setMustChangePassword(false);
        tk.setResetOtp(null);
        tk.setResetOtpExpiry(null);
        tk.setResetOtpAttempts(0);
        tk.setFailedLoginAttempts(0);
        tk.setLockedUntil(null);
        taiKhoanRepository.save(tk);
        refreshTokenRepository.revokeAllByTenDangNhap(tk.getTenDangNhap());
        revokeAccessTokens(tk.getTenDangNhap());
    }

    @Override
    public List<AccountDTO> getAllAccounts(String authRole) {
        requireAdmin(authRole);
        return taiKhoanRepository.findAll().stream().map(this::toAccountDto).toList();
    }

    @Override
    @Transactional
    public ProvisionAccountResponse provisionAccount(ProvisionAccountRequest req, String authRole) {
        requireAdmin(authRole);
        if (req == null || isBlank(req.getTenDangNhap()) || isBlank(req.getHoTen()) || isBlank(req.getVaiTro())) {
            throw new IllegalArgumentException("Vui lòng nhập đầy đủ tên đăng nhập, họ tên và vai trò");
        }
        String username = req.getTenDangNhap().trim();
        String role = req.getVaiTro().trim().toUpperCase(Locale.ROOT);
        if (!VALID_ROLES.contains(role)) {
            throw new IllegalArgumentException("Vai trò không hợp lệ. Chỉ chấp nhận: " + VALID_ROLES);
        }
        String email = isBlank(req.getEmail()) ? null : req.getEmail().trim().toLowerCase(Locale.ROOT);
        String maDinhDanh = isBlank(req.getMaDinhDanh()) ? null : req.getMaDinhDanh().trim().toUpperCase(Locale.ROOT);
        checkUniqueAccount(username, email, maDinhDanh, "Mã định danh đã được gắn với tài khoản khác");

        String tempPassword = generateTemporaryPassword();
        TaiKhoan tk = new TaiKhoan();
        tk.setTenDangNhap(username);
        tk.setMatKhau(passwordEncoder.encode(tempPassword));
        tk.setHoTen(req.getHoTen().trim());
        tk.setEmail(email);
        tk.setVaiTro(role);
        tk.setMaDinhDanh(maDinhDanh);
        tk.setMaKhoa(isBlank(req.getMaKhoa()) ? null : req.getMaKhoa().trim().toUpperCase(Locale.ROOT));
        tk.setTrangThai("HOAT_DONG");
        tk.setMustChangePassword(true);
        TaiKhoan saved = taiKhoanRepository.save(tk);

        return new ProvisionAccountResponse(
                toAccountDto(saved),
                tempPassword,
                "Mật khẩu tạm ngẫu nhiên chỉ hiển thị 1 lần. Người dùng bắt buộc đổi mật khẩu ngay khi đăng nhập lần đầu.");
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

    @Override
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
        refreshTokenRepository.revokeAllByTenDangNhap(saved.getTenDangNhap());
        revokeAccessTokens(saved.getTenDangNhap());

        return new ProvisionAccountResponse(
                toAccountDto(saved),
                tempPassword,
                "Đã thu hồi mọi phiên cũ. Người dùng bắt buộc đổi mật khẩu ở lần đăng nhập kế tiếp.");
    }

    @Override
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
            refreshTokenRepository.revokeAllByTenDangNhap(tk.getTenDangNhap());
            revokeAccessTokens(tk.getTenDangNhap());
        }
        return toAccountDto(taiKhoanRepository.save(tk));
    }

    @Override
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
        refreshTokenRepository.revokeAllByTenDangNhap(tk.getTenDangNhap());
        revokeAccessTokens(tk.getTenDangNhap());
        return toAccountDto(taiKhoanRepository.save(tk));
    }

    private AuthSession issueSession(TaiKhoan tk, String familyId) {
        String accessToken = tokenBlacklistService != null
                ? jwtService.generateToken(tk.getTenDangNhap(), tk.getVaiTro(), tk.getHoTen(),
                        tk.getMaDinhDanh(), tk.getMaKhoa(), tk.isMustChangePassword(), familyId)
                : jwtService.generateToken(tk.getTenDangNhap(), tk.getVaiTro(), tk.getHoTen(),
                        tk.getMaDinhDanh(), tk.getMaKhoa(), tk.isMustChangePassword());
        if (tokenBlacklistService != null) {
            tokenBlacklistService.setActiveSession(tk.getTenDangNhap(), familyId);
        }

        byte[] rand = new byte[32];
        secureRandom.nextBytes(rand);
        String rawRefresh = Base64.getUrlEncoder().withoutPadding().encodeToString(rand);

        RefreshToken rt = new RefreshToken();
        rt.setTokenHash(HmacSigner.sha256Hex(rawRefresh));
        rt.setFamilyId(familyId);
        rt.setTenDangNhap(tk.getTenDangNhap());
        rt.setExpiresAt(LocalDateTime.now().plusDays(REFRESH_TOKEN_DAYS));
        rt.setRevoked(false);
        refreshTokenRepository.save(rt);

        AuthResponse resp = new AuthResponse(
                accessToken, "Bearer", tk.getTenDangNhap(), tk.getHoTen(),
                tk.getVaiTro(), tk.getMaDinhDanh(), tk.getMaKhoa(),
                jwtService.getExpirationSeconds(), tk.isMustChangePassword());
        resp.setTotpEnabled(tk.isTotpEnabled());
        return new AuthSession(resp, rawRefresh);
    }

    private void ensureStudentProfileSafe(String maSv, String hoTen, String email) {
        try {
            ApiResponse<SinhVienSyncDTO> existingRes = userClient.getSinhVienByMa(maSv);
            SinhVienSyncDTO existing = existingRes != null ? existingRes.getData() : null;

            if (existing != null && !isBlank(existing.getEmail())
                    && !existing.getEmail().trim().equalsIgnoreCase(email)) {
                throw new SecurityException("Mã sinh viên " + maSv + " đã có hồ sơ trong trường với email khác. Không thể chiếm quyền đăng ký.");
            }
        } catch (FeignException.NotFound e) {
            userClient.createSinhVien(new SinhVienSyncDTO(maSv, hoTen, email, "DANG_HOC"));
        } catch (SecurityException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Không thể đồng bộ hồ sơ sinh viên với user-service: " + e.getMessage());
        }
    }

    private void validateRegisterRequest(RegisterRequest req) {
        if (req == null || isBlank(req.getTenDangNhap()) || isBlank(req.getMatKhau())
                || isBlank(req.getHoTen()) || isBlank(req.getEmail()) || isBlank(req.getMaSinhVien())) {
            throw new IllegalArgumentException("Vui lòng nhập đầy đủ tên đăng nhập, mật khẩu, họ tên, email và mã sinh viên");
        }
        if (!req.getEmail().contains("@")) {
            throw new IllegalArgumentException("Địa chỉ email không hợp lệ");
        }
    }

    private void validatePasswordStrength(String password) {
        if (password == null || password.length() < 8
                || !password.matches(".*[A-Za-z].*")
                || !password.matches(".*\\d.*")) {
            throw new IllegalArgumentException("Mật khẩu phải dài tối thiểu 8 ký tự, gồm cả chữ cái và chữ số");
        }
    }

    private void requireAdmin(String authRole) {
        if (!"ADMIN".equals(authRole)) {
            throw new SecurityException("Chỉ Quản trị viên hệ thống (ADMIN) mới có quyền quản lý tài khoản");
        }
    }

    private String generateTemporaryPassword() {
        String upper = "ABCDEFGHJKLMNPQRSTUVWXYZ";
        String lower = "abcdefghijkmnpqrstuvwxyz";
        String digits = "23456789";
        String all = upper + lower + digits;
        List<Character> chars = new ArrayList<>();
        chars.add(upper.charAt(secureRandom.nextInt(upper.length())));
        chars.add(lower.charAt(secureRandom.nextInt(lower.length())));
        chars.add(digits.charAt(secureRandom.nextInt(digits.length())));
        for (int i = 0; i < 9; i++) {
            chars.add(all.charAt(secureRandom.nextInt(all.length())));
        }
        Collections.shuffle(chars, secureRandom);
        StringBuilder sb = new StringBuilder(chars.size());
        for (char c : chars) sb.append(c);
        return sb.toString();
    }

    private AccountDTO toAccountDto(TaiKhoan tk) {
        return new AccountDTO(tk.getId(), tk.getTenDangNhap(), tk.getHoTen(), tk.getEmail(),
                tk.getVaiTro(), tk.getMaDinhDanh(), tk.getMaKhoa(), tk.getTrangThai(),
                tk.isMustChangePassword(), tk.getLockedUntil(), tk.getCreatedAt());
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "***";
        int at = email.indexOf('@');
        String prefix = at <= 2 ? email.substring(0, 1) : email.substring(0, 2);
        return prefix + "***" + email.substring(at);
    }

    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
