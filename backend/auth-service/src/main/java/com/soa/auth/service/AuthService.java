package com.soa.auth.service;

import com.soa.auth.client.UserClient;
import com.soa.auth.dto.AuthDTOs.*;
import com.soa.auth.entity.RefreshToken;
import com.soa.auth.entity.TaiKhoan;
import com.soa.auth.helper.AuthHelper;
import com.soa.auth.repository.RefreshTokenRepository;
import com.soa.auth.repository.TaiKhoanRepository;
import com.soa.auth.security.JwtService;
import com.soa.auth.security.TotpService;
import com.soa.common.security.HmacSigner;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class AuthService {

    private static final String FORGOT_MSG =
            "Nếu tài khoản tồn tại và có email hợp lệ, mã OTP hiệu lực 5 phút đã được gửi tới email đăng ký.";
    private static final String TEMP_PWD_MSG =
            "Mật khẩu tạm ngẫu nhiên chỉ hiển thị 1 lần. Người dùng bắt buộc đổi mật khẩu ngay khi đăng nhập lần đầu.";
    private static final String RESET_PWD_MSG =
            "Đã thu hồi mọi phiên cũ. Người dùng bắt buộc đổi mật khẩu ở lần đăng nhập kế tiếp.";

    private final TaiKhoanRepository taiKhoanRepo;
    private final RefreshTokenRepository refreshTokenRepo;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final TokenBlacklistService tokenBlacklistService;
    private final TotpService totpService;
    private final AuthHelper authHelper;

    @Autowired
    public AuthService(TaiKhoanRepository taiKhoanRepo,
                       RefreshTokenRepository refreshTokenRepo,
                       PasswordEncoder passwordEncoder,
                       EmailService emailService,
                       AuthHelper authHelper,
                       @Autowired(required = false) TokenBlacklistService tokenBlacklistService,
                       @Autowired(required = false) TotpService totpService) {
        this.taiKhoanRepo = taiKhoanRepo;
        this.refreshTokenRepo = refreshTokenRepo;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.authHelper = authHelper;
        this.tokenBlacklistService = tokenBlacklistService != null
                ? tokenBlacklistService : new TokenBlacklistService(null);
        this.totpService = totpService != null ? totpService : new TotpService();
    }

    public AuthService(TaiKhoanRepository taiKhoanRepo,
                       RefreshTokenRepository refreshTokenRepo,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       EmailService emailService,
                       UserClient userClient,
                       TokenBlacklistService tokenBlacklistService,
                       TotpService totpService) {
        this(taiKhoanRepo, refreshTokenRepo, passwordEncoder, emailService,
                new AuthHelper(taiKhoanRepo, refreshTokenRepo, jwtService, userClient, tokenBlacklistService),
                tokenBlacklistService, totpService);
    }

    @Transactional(noRollbackFor = {IllegalArgumentException.class, SecurityException.class})
    public AuthSession login(LoginRequest req) {
        authHelper.validateLoginRequest(req);
        TaiKhoan tk = taiKhoanRepo.findByTenDangNhap(req.tenDangNhap().trim())
                .orElseThrow(() -> new IllegalArgumentException("Tên đăng nhập hoặc mật khẩu không chính xác"));
        authHelper.checkAccountActive(tk);
        authHelper.checkPasswordMatches(passwordEncoder.matches(req.matKhau(), tk.getMatKhau()), tk);
        authHelper.moKhoaDangNhap(tk);
        if (tk.isTotpEnabled()) {
            String mfaToken = authHelper.randomUrlToken(24);
            tokenBlacklistService.saveMfaChallenge(mfaToken, tk.getTenDangNhap());
            return new AuthSession(AuthResponse.require2fa(mfaToken, tk.getTenDangNhap()), null);
        }
        refreshTokenRepo.revokeAllByTenDangNhap(tk.getTenDangNhap());
        return authHelper.issueSession(tk, UUID.randomUUID().toString());
    }

    @Transactional
    public AuthSession verify2faLogin(Verify2faRequest req) {
        authHelper.validateVerify2faRequest(req);
        String mfaToken = req.mfaToken().trim();
        String username = tokenBlacklistService.getMfaUsername(mfaToken);
        authHelper.checkValidTotp(username != null, "Phiên xác thực 2FA đã hết hạn, vui lòng đăng nhập lại");
        TaiKhoan tk = authHelper.findUserOrThrow(username);
        authHelper.checkAccountActive(tk);
        authHelper.checkValidTotp(tk.isTotpEnabled() && totpService.verifyCode(tk.getTotpSecret(), req.code()),
                "Mã xác thực 6 số không đúng hoặc đã hết hạn");
        tokenBlacklistService.deleteMfaChallenge(mfaToken);
        refreshTokenRepo.revokeAllByTenDangNhap(tk.getTenDangNhap());
        return authHelper.issueSession(tk, UUID.randomUUID().toString());
    }

    @Transactional
    public TotpSetupResponse setup2fa(String authUser) {
        TaiKhoan tk = authHelper.findUserOrThrow(authUser);
        if (tk.isTotpEnabled()) {
            throw new IllegalStateException("Bảo mật 2 lớp đang bật. Vui lòng tắt 2FA trước khi tạo mã QR mới");
        }
        TotpSetupResponse setup = totpService.createSetup(tk.getTenDangNhap());
        tk.setTotpSecret(setup.secret());
        tk.setTotpEnabled(false);
        taiKhoanRepo.save(tk);
        return setup;
    }

    @Transactional
    public void enable2fa(String authUser, TotpCodeRequest req) {
        TaiKhoan tk = authHelper.findUserOrThrow(authUser);
        authHelper.checkTotpSecretReady(tk);
        authHelper.checkValidTotp(req != null && totpService.verifyCode(tk.getTotpSecret(), req.code()),
                "Mã 6 số không đúng. Vui lòng kiểm tra lại ứng dụng Authenticator");
        tk.setTotpEnabled(true);
        taiKhoanRepo.save(tk);
    }

    @Transactional
    public void disable2fa(String authUser, Disable2faRequest req) {
        TaiKhoan tk = authHelper.findUserOrThrow(authUser);
        authHelper.checkValidTotp(req != null && passwordEncoder.matches(req.matKhau(), tk.getMatKhau()),
                "Mật khẩu hiện tại không đúng");
        authHelper.checkValidTotp(tk.isTotpEnabled() && totpService.verifyCode(tk.getTotpSecret(), req.code()),
                "Mã 6 số không đúng");
        tk.setTotpEnabled(false);
        tk.setTotpSecret(null);
        taiKhoanRepo.save(tk);
    }

    @Transactional
    public AuthSession register(RegisterRequest req) {
        authHelper.validateRegisterRequest(req);
        TaiKhoan tk = authHelper.buildStudentAccount(req, passwordEncoder.encode(req.matKhau()));
        authHelper.checkUniqueAccount(tk.getTenDangNhap(), tk.getEmail(), tk.getMaDinhDanh(),
                "Mã sinh viên này đã có tài khoản trong hệ thống");
        authHelper.dongBoHoSoSv(tk.getMaDinhDanh(), tk.getHoTen(), tk.getEmail());
        taiKhoanRepo.save(tk);
        refreshTokenRepo.revokeAllByTenDangNhap(tk.getTenDangNhap());
        return authHelper.issueSession(tk, UUID.randomUUID().toString());
    }

    @Transactional(noRollbackFor = SecurityException.class)
    public AuthSession refresh(String rawRefreshToken) {
        if (authHelper.isBlank(rawRefreshToken)) {
            throw new SecurityException("Phiên đăng nhập không hợp lệ hoặc đã hết hạn");
        }
        String hash = HmacSigner.sha256Hex(rawRefreshToken.trim());
        RefreshToken stored = refreshTokenRepo.findByTokenHash(hash)
                .orElseThrow(() -> new SecurityException("Phiên đăng nhập không hợp lệ"));
        authHelper.validateStoredRefreshToken(stored);
        TaiKhoan tk = taiKhoanRepo.findByTenDangNhap(stored.getTenDangNhap())
                .orElseThrow(() -> new SecurityException("Tài khoản không tồn tại"));
        authHelper.checkActiveForRefresh(tk);
        stored.setRevoked(true);
        refreshTokenRepo.save(stored);
        return authHelper.issueSession(tk, stored.getFamilyId());
    }

    @Transactional
    public void logout(String rawRefreshToken, String authUser) {
        if (!authHelper.isBlank(rawRefreshToken)) {
            String hash = HmacSigner.sha256Hex(rawRefreshToken.trim());
            refreshTokenRepo.findByTokenHash(hash).ifPresent(rt -> {
                refreshTokenRepo.revokeAllByFamilyId(rt.getFamilyId());
                tokenBlacklistService.revokeUserTokens(rt.getTenDangNhap());
            });
        }
        if (!authHelper.isBlank(authUser)) authHelper.revokeAllSessions(authUser.trim());
    }

    @Transactional
    public void doiMatKhau(String authUser, DoiMatKhauRequest req) {
        authHelper.kiemTraDoiMatKhau(authUser, req);
        TaiKhoan tk = authHelper.findUserOrThrow(authUser);
        authHelper.kiemTraMatKhauMoi(
                passwordEncoder.matches(req.matKhauCu(), tk.getMatKhau()),
                req.matKhauCu(), req.matKhauMoi());
        tk.setMatKhau(passwordEncoder.encode(req.matKhauMoi()));
        tk.setMustChangePassword(false);
        taiKhoanRepo.save(tk);
        authHelper.revokeAllSessions(tk.getTenDangNhap());
    }

    @Transactional
    public QuenMatKhauResponse quenMatKhau(QuenMatKhauRequest req) {
        String id = authHelper.layDinhDanhQuenMk(req);
        Optional<TaiKhoan> tkOpt = taiKhoanRepo.findByEmail(id)
                .or(() -> taiKhoanRepo.findByTenDangNhap(id));
        if (tkOpt.isEmpty() || authHelper.isBlank(tkOpt.get().getEmail())) {
            return new QuenMatKhauResponse(authHelper.maskEmail(id), FORGOT_MSG);
        }
        TaiKhoan tk = tkOpt.get();
        String otp = authHelper.generateOtp6Digits();
        authHelper.applyResetOtp(tk, otp);
        taiKhoanRepo.save(tk);
        emailService.sendPasswordResetOtpEmail(tk.getEmail().trim(), tk.getHoTen(), otp);
        return new QuenMatKhauResponse(authHelper.maskEmail(tk.getEmail().trim()), FORGOT_MSG);
    }

    @Transactional(noRollbackFor = {IllegalArgumentException.class, SecurityException.class})
    public void datLaiMatKhau(XacNhanDatLaiMatKhauRequest req) {
        authHelper.kiemTraDatLaiMatKhau(req);
        String id = req.email().trim();
        TaiKhoan tk = taiKhoanRepo.findByEmail(id)
                .or(() -> taiKhoanRepo.findByTenDangNhap(id))
                .orElseThrow(() -> new IllegalArgumentException("Mã OTP không hợp lệ hoặc đã hết hạn"));
        authHelper.checkAccountActive(tk);
        authHelper.kiemTraMaOtp(tk, req.otp());
        authHelper.applyPasswordReset(tk, passwordEncoder.encode(req.matKhauMoi()));
        taiKhoanRepo.save(tk);
        authHelper.revokeAllSessions(tk.getTenDangNhap());
    }

    public List<AccountDTO> getAllAccounts(String authRole) {
        return taiKhoanRepo.findAll().stream().map(AccountDTO::from).toList();
    }

    @Transactional
    public ProvisionAccountResponse provisionAccount(ProvisionAccountRequest req, String authRole) {
        authHelper.requireAdmin(authRole);
        String role = authHelper.validateProvisionRole(req);
        String tempPwd = authHelper.generateTemporaryPassword();
        TaiKhoan tk = authHelper.taoTaiKhoanDuocCap(req, role, passwordEncoder.encode(tempPwd));
        authHelper.checkUniqueAccount(tk.getTenDangNhap(), tk.getEmail(), tk.getMaDinhDanh(),
                "Mã định danh đã được gắn với tài khoản khác");
        return new ProvisionAccountResponse(AccountDTO.from(taiKhoanRepo.save(tk)), tempPwd, TEMP_PWD_MSG);
    }

    @Transactional
    public ProvisionAccountResponse resetTemporaryPassword(Long id, String authRole) {
        TaiKhoan tk = findByIdOrThrow(id);
        String tempPwd = authHelper.generateTemporaryPassword();
        authHelper.applyTemporaryPassword(tk, passwordEncoder.encode(tempPwd));
        TaiKhoan saved = taiKhoanRepo.save(tk);
        authHelper.revokeAllSessions(saved.getTenDangNhap());
        return new ProvisionAccountResponse(AccountDTO.from(saved), tempPwd, RESET_PWD_MSG);
    }

    @Transactional
    public AccountDTO updateAccountStatus(Long id, String trangThai, String authRole, String authUser) {
        String status = authHelper.normalizeAccountStatus(trangThai);
        TaiKhoan tk = findByIdOrThrow(id);
        authHelper.checkNotSelfLock(tk, status, authUser);
        tk.setTrangThai(status);
        if ("HOAT_DONG".equals(status)) authHelper.moKhoaDangNhap(tk);
        else authHelper.revokeAllSessions(tk.getTenDangNhap());
        return AccountDTO.from(taiKhoanRepo.save(tk));
    }

    @Transactional
    public AccountDTO updateAccountRole(Long id, String vaiTro, String maKhoa,
                                        String authRole, String authUser) {
        String role = authHelper.normalizeValidRole(vaiTro);
        TaiKhoan tk = findByIdOrThrow(id);
        authHelper.camTuHaQuyenAdmin(tk, role, authUser);
        tk.setVaiTro(role);
        tk.setMaKhoa(authHelper.isBlank(maKhoa) ? null : maKhoa.trim().toUpperCase(Locale.ROOT));
        authHelper.revokeAllSessions(tk.getTenDangNhap());
        return AccountDTO.from(taiKhoanRepo.save(tk));
    }

    private TaiKhoan findByIdOrThrow(Long id) {
        return taiKhoanRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản: " + id));
    }
}
