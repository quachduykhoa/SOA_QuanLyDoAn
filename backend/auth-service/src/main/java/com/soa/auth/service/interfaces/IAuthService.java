package com.soa.auth.service.interfaces;

import com.soa.auth.dto.AuthDTOs.*;
import java.util.List;

public interface IAuthService {
    AuthSession login(LoginRequest request);
    AuthSession verify2faLogin(Verify2faRequest request);
    TotpSetupResponse setup2fa(String authUser);
    void enable2fa(String authUser, TotpCodeRequest request);
    void disable2fa(String authUser, Disable2faRequest request);
    AuthSession register(RegisterRequest request);
    AuthSession refresh(String rawRefreshToken);
    void logout(String rawRefreshToken, String authUser);
    void doiMatKhau(String authUser, DoiMatKhauRequest request);
    QuenMatKhauResponse quenMatKhau(QuenMatKhauRequest request);
    void datLaiMatKhau(XacNhanDatLaiMatKhauRequest request);
    List<AccountDTO> getAllAccounts(String authRole);
    ProvisionAccountResponse provisionAccount(ProvisionAccountRequest request, String authRole);
    ProvisionAccountResponse resetTemporaryPassword(Long id, String authRole);
    AccountDTO updateAccountStatus(Long id, String trangThai, String authRole, String authUser);
    AccountDTO updateAccountRole(Long id, String vaiTro, String maKhoa, String authRole, String authUser);
}
