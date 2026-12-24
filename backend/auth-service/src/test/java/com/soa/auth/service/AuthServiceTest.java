package com.soa.auth.service;

import com.soa.auth.client.UserClient;
import com.soa.auth.client.UserClient.SinhVienSyncDTO;
import com.soa.auth.dto.AuthDTOs.*;
import com.soa.auth.entity.RefreshToken;
import com.soa.auth.entity.TaiKhoan;
import com.soa.auth.repository.RefreshTokenRepository;
import com.soa.auth.repository.TaiKhoanRepository;
import com.soa.auth.security.JwtService;
import com.soa.common.dto.ApiResponse;
import com.soa.common.security.HmacSigner;
import dev.samstevens.totp.code.DefaultCodeGenerator;
import dev.samstevens.totp.time.SystemTimeProvider;
import feign.FeignException;
import feign.Request;
import feign.RequestTemplate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private TaiKhoanRepository taiKhoanRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtService jwtService;
    @Mock private EmailService emailService;
    @Mock private UserClient userClient;

    @InjectMocks
    private AuthService authService;

    @Test
    void loginSuccessReturnsShortLivedTokenWithMaKhoaAndRefreshToken() {
        TaiKhoan tk = new TaiKhoan();
        tk.setTenDangNhap("ql_cntt");
        tk.setMatKhau("encoded");
        tk.setHoTen("Quan Ly Khoa CNTT");
        tk.setVaiTro("QUAN_LY");
        tk.setMaDinhDanh("QL_CNTT");
        tk.setMaKhoa("CNTT");
        tk.setTrangThai("HOAT_DONG");

        when(taiKhoanRepository.findByTenDangNhap("ql_cntt")).thenReturn(Optional.of(tk));
        when(passwordEncoder.matches("QnuPass123", "encoded")).thenReturn(true);
        when(jwtService.generateToken(eq("ql_cntt"), eq("QUAN_LY"), eq("Quan Ly Khoa CNTT"), eq("QL_CNTT"), eq("CNTT"), eq(false), anyString())).thenReturn("rs256-jwt");
        when(jwtService.getExpirationSeconds()).thenReturn(900L);

        AuthSession session = authService.login(new LoginRequest("ql_cntt", "QnuPass123"));
        assertEquals("rs256-jwt", session.response().token());
        assertEquals("rs256-jwt", session.response().getAccessToken());
        assertEquals("CNTT", session.response().maKhoa());
        assertEquals(900L, session.response().expiresIn());
        assertNotNull(session.refreshToken());
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    void loginRejectsLockedAccountAndLocksAfter5Failures() {
        TaiKhoan tk = new TaiKhoan();
        tk.setTenDangNhap("sv001");
        tk.setMatKhau("encoded");
        tk.setTrangThai("HOAT_DONG");
        tk.setFailedLoginAttempts(4);

        when(taiKhoanRepository.findByTenDangNhap("sv001")).thenReturn(Optional.of(tk));
        when(passwordEncoder.matches("wrong", "encoded")).thenReturn(false);

        assertThrows(IllegalArgumentException.class, () -> authService.login(new LoginRequest("sv001", "wrong")));
        assertNotNull(tk.getLockedUntil());
        assertThrows(SecurityException.class, () -> authService.login(new LoginRequest("sv001", "wrong")));
    }

    @Test
    void refreshDetectsTokenReuseAndRevokesEntireFamily() {
        RefreshToken reused = new RefreshToken();
        reused.setTokenHash(HmacSigner.sha256Hex("stolen-token"));
        reused.setFamilyId("fam-1");
        reused.setTenDangNhap("sv001");
        reused.setRevoked(true);
        reused.setExpiresAt(LocalDateTime.now().plusDays(1));

        when(refreshTokenRepository.findByTokenHash(HmacSigner.sha256Hex("stolen-token"))).thenReturn(Optional.of(reused));

        assertThrows(SecurityException.class, () -> authService.refresh("stolen-token"));
        verify(refreshTokenRepository).revokeAllByFamilyId("fam-1");
        verify(refreshTokenRepository).revokeAllByTenDangNhap("sv001");
    }

    @Test
    void registerBlocksHijackingExistingStudentWithDifferentEmail() {
        RegisterRequest req = new RegisterRequest("hacker", "StrongPass1", "Fake Name", "fake@gmail.com", "SV003", null);
        SinhVienSyncDTO official = new SinhVienSyncDTO("SV003", "Real Student", "real@st.qnu.edu.vn", "DANG_HOC");
        when(userClient.getSinhVienByMa("SV003")).thenReturn(ApiResponse.ok(official));

        assertThrows(SecurityException.class, () -> authService.register(req));
        verify(taiKhoanRepository, never()).save(any());
    }

    @Test
    void registerAutoCreatesStudentProfileWhenMissing() {
        RegisterRequest req = new RegisterRequest("sv_moi", "StrongPass1", "Sinh Vien Moi", "sv_moi@st.qnu.edu.vn", "SV999", null);

        Request dummyReq = Request.create(Request.HttpMethod.GET, "/api/v1/sinhvien/SV999",
                Collections.emptyMap(), null, StandardCharsets.UTF_8, new RequestTemplate());
        when(userClient.getSinhVienByMa("SV999")).thenThrow(new FeignException.NotFound("Not found", dummyReq, null, null));
        when(userClient.createSinhVien(any(SinhVienSyncDTO.class))).thenReturn(ApiResponse.ok(new SinhVienSyncDTO("SV999", "Sinh Vien Moi", "sv_moi@st.qnu.edu.vn", "DANG_HOC")));
        when(passwordEncoder.encode("StrongPass1")).thenReturn("encoded");
        when(jwtService.generateToken(eq("sv_moi"), eq("SINH_VIEN"), eq("Sinh Vien Moi"), eq("SV999"), isNull(), eq(false), anyString())).thenReturn("jwt-new");

        AuthSession session = authService.register(req);

        assertEquals("jwt-new", session.response().token());
        verify(userClient).createSinhVien(argThat(dto -> "SV999".equals(dto.maSv())));
    }

    @Test
    void quenMatKhauHashesOtpAndNeverLeaksOtpInResponse() {
        TaiKhoan tk = new TaiKhoan();
        tk.setTenDangNhap("sv001");
        tk.setMatKhau("original-hash");
        tk.setHoTen("Nguyen Van A");
        tk.setEmail("sv001@st.qnu.edu.vn");

        when(taiKhoanRepository.findByEmail("sv001@st.qnu.edu.vn")).thenReturn(Optional.of(tk));

        QuenMatKhauResponse res = authService.quenMatKhau(new QuenMatKhauRequest("sv001@st.qnu.edu.vn", null));

        ArgumentCaptor<String> otpCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendPasswordResetOtpEmail(eq("sv001@st.qnu.edu.vn"), eq("Nguyen Van A"), otpCaptor.capture());
        String rawOtp = otpCaptor.getValue();
        assertEquals(6, rawOtp.length());
        assertEquals(HmacSigner.sha256Hex(rawOtp), tk.getResetOtp());
        assertFalse(res.thongBao().contains(rawOtp));
        assertTrue(res.email().contains("***"));
    }

    @Test
    void datLaiMatKhauVerifiesHashedOtpAndRevokesSessions() {
        TaiKhoan tk = new TaiKhoan();
        tk.setTenDangNhap("sv001");
        tk.setEmail("sv001@st.qnu.edu.vn");
        tk.setResetOtp(HmacSigner.sha256Hex("654321"));
        tk.setResetOtpExpiry(LocalDateTime.now().plusMinutes(5));

        when(taiKhoanRepository.findByEmail("sv001@st.qnu.edu.vn")).thenReturn(Optional.of(tk));
        when(passwordEncoder.encode("NewPass123")).thenReturn("new-hash");

        authService.datLaiMatKhau(new XacNhanDatLaiMatKhauRequest("sv001@st.qnu.edu.vn", "654321", "NewPass123"));

        assertEquals("new-hash", tk.getMatKhau());
        assertNull(tk.getResetOtp());
        verify(refreshTokenRepository).revokeAllByTenDangNhap("sv001");
    }

    @Test
    void provisionAccountGeneratesStrongRandomTempPasswordAndForcesFirstLoginChange() {
        ProvisionAccountRequest req = new ProvisionAccountRequest(
                "gv_moi", "TS. Nguyễn Văn Mới", "gv_moi@qnu.edu.vn", "GIANG_VIEN", "GV099", "CNTT");

        assertThrows(SecurityException.class, () -> authService.provisionAccount(req, "QUAN_LY"));

        when(passwordEncoder.encode(anyString())).thenReturn("bcrypt-hash");
        when(taiKhoanRepository.save(any(TaiKhoan.class))).thenAnswer(inv -> inv.getArgument(0));

        ProvisionAccountResponse provisioned = authService.provisionAccount(req, "ADMIN");
        assertTrue(provisioned.account().mustChangePassword());
        assertEquals(12, provisioned.temporaryPassword().length());
        assertNotEquals("123456", provisioned.temporaryPassword());
        assertTrue(provisioned.temporaryPassword().matches(".*[A-Z].*"));
        assertTrue(provisioned.temporaryPassword().matches(".*[a-z].*"));
        assertTrue(provisioned.temporaryPassword().matches(".*\\d.*"));

        TaiKhoan tk = new TaiKhoan();
        tk.setTenDangNhap("gv_moi");
        tk.setMatKhau("bcrypt-hash");
        tk.setMustChangePassword(true);
        when(taiKhoanRepository.findByTenDangNhap("gv_moi")).thenReturn(Optional.of(tk));
        when(passwordEncoder.matches(provisioned.temporaryPassword(), "bcrypt-hash")).thenReturn(true);

        authService.doiMatKhau("gv_moi", new DoiMatKhauRequest(provisioned.temporaryPassword(), "MyNewStrong99"));

        assertFalse(tk.isMustChangePassword());
        verify(refreshTokenRepository).revokeAllByTenDangNhap("gv_moi");

        TaiKhoan selfAdmin = new TaiKhoan();
        selfAdmin.setId(1L);
        selfAdmin.setTenDangNhap("admin");
        selfAdmin.setVaiTro("ADMIN");
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(selfAdmin));
        assertThrows(IllegalStateException.class, () -> authService.updateAccountStatus(1L, "BI_KHOA", "ADMIN", "admin"));
        assertThrows(IllegalStateException.class, () -> authService.updateAccountRole(1L, "QUAN_LY", "CNTT", "ADMIN", "admin"));
    }

    @Test
    void jwtServiceSignsRs256AndExposesStandardJwks() {
        JwtService realJwt = new JwtService();
        realJwt.initKeys();
        String token = realJwt.generateToken("admin", "ADMIN", "Admin QNU", "ADMIN01", null);
        Jwt jwt = realJwt.decodeToken(token);

        assertEquals("admin", jwt.getSubject());
        assertEquals("ADMIN", jwt.getClaimAsString("role"));
        Map<String, Object> jwks = realJwt.getJwks();
        List<?> keys = (List<?>) jwks.get("keys");
        assertEquals(1, keys.size());
    }

    @Test
    void totp2faSetupEnableBlocksPasswordOnlyLoginAndAcceptsRealCode() throws Exception {
        TaiKhoan admin = new TaiKhoan();
        admin.setTenDangNhap("admin");
        admin.setMatKhau("hash");
        admin.setHoTen("Admin QNU");
        admin.setVaiTro("ADMIN");
        admin.setMaDinhDanh("ADMIN01");
        admin.setTrangThai("HOAT_DONG");

        when(taiKhoanRepository.findByTenDangNhap("admin")).thenReturn(Optional.of(admin));
        when(taiKhoanRepository.save(any(TaiKhoan.class))).thenAnswer(inv -> inv.getArgument(0));
        when(passwordEncoder.matches("AdminPass99", "hash")).thenReturn(true);
        when(jwtService.generateToken(any(), any(), any(), any(), any(), anyBoolean(), anyString())).thenReturn("jwt-2fa");
        when(jwtService.getExpirationSeconds()).thenReturn(900L);

        TotpSetupResponse setup = authService.setup2fa("admin");
        assertNotNull(setup.secret());
        assertNotNull(setup.qrImageBase64());
        assertFalse(admin.isTotpEnabled());

        long bucket = Math.floorDiv(new SystemTimeProvider().getTime(), 30L);
        String validCode = new DefaultCodeGenerator().generate(setup.secret(), bucket);

        assertThrows(IllegalArgumentException.class, () -> authService.enable2fa("admin", new TotpCodeRequest("000000")));
        authService.enable2fa("admin", new TotpCodeRequest(validCode));
        assertTrue(admin.isTotpEnabled());

        AuthSession step1 = authService.login(new LoginRequest("admin", "AdminPass99"));
        assertTrue(step1.response().requires2fa());
        assertNull(step1.response().token());
        assertNull(step1.refreshToken());
        assertNotNull(step1.response().mfaToken());

        assertThrows(IllegalArgumentException.class, () -> authService.verify2faLogin(new Verify2faRequest(step1.response().mfaToken(), "111111")));

        AuthSession step2 = authService.verify2faLogin(new Verify2faRequest(step1.response().mfaToken(), validCode));
        assertFalse(step2.response().requires2fa());
        assertEquals("jwt-2fa", step2.response().token());
        assertTrue(step2.response().totpEnabled());

        authService.disable2fa("admin", new Disable2faRequest("AdminPass99", validCode));
        assertFalse(admin.isTotpEnabled());
        assertNull(admin.getTotpSecret());
    }
}
