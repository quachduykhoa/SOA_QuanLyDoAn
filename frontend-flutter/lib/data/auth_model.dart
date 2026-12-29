import '../models/auth_user.dart';
import 'api_client.dart';

class AuthModel {
  final ApiClient client;

  AuthModel(this.client);

  Future<AuthUser> login(String tenDangNhap, String matKhau) async {
    final data = await client.post('/auth/login', {
      'tenDangNhap': tenDangNhap,
      'matKhau': matKhau,
    });
    final user = AuthUser.fromJson(data as Map<String, dynamic>);
    if (!user.requires2fa && user.token.isNotEmpty) {
      client.accessToken = user.token;
    }
    return user;
  }

  Future<AuthUser> verify2fa(String mfaToken, String code) async {
    final data = await client.post('/auth/verify-2fa', {
      'mfaToken': mfaToken,
      'code': code,
    });
    final user = AuthUser.fromJson(data as Map<String, dynamic>);
    client.accessToken = user.token;
    return user;
  }

  Future<TotpSetupData> setup2fa() async => TotpSetupData.fromJson(
    await client.post('/auth/2fa/setup') as Map<String, dynamic>,
  );

  Future<void> enable2fa(String code) async =>
      client.post('/auth/2fa/enable', {'code': code});

  Future<void> disable2fa(String matKhau, String code) async =>
      client.post('/auth/2fa/disable', {'matKhau': matKhau, 'code': code});

  Future<AuthUser> register({
    required String tenDangNhap,
    required String matKhau,
    required String hoTen,
    required String email,
    required String maSinhVien,
  }) async {
    final data = await client.post('/auth/register', {
      'tenDangNhap': tenDangNhap,
      'matKhau': matKhau,
      'hoTen': hoTen,
      'email': email,
      'maSinhVien': maSinhVien,
    });
    final user = AuthUser.fromJson(data as Map<String, dynamic>);
    client.accessToken = user.token;
    return user;
  }

  Future<void> doiMatKhau(String matKhauCu, String matKhauMoi) async =>
      client.post('/auth/doi-mat-khau', {
        'matKhauCu': matKhauCu,
        'matKhauMoi': matKhauMoi,
      });

  Future<String> quenMatKhau(String identifier) async {
    final data =
        await client.post('/auth/quen-mat-khau', {
              'email': identifier,
              'tenDangNhap': identifier,
            })
            as Map<String, dynamic>;
    return (data['thongBao'] ?? 'Đã gửi mã OTP tới email đăng ký.').toString();
  }

  Future<void> datLaiMatKhau(
    String identifier,
    String otp,
    String matKhauMoi,
  ) async => client.post('/auth/dat-lai-mat-khau', {
    'email': identifier,
    'otp': otp,
    'matKhauMoi': matKhauMoi,
  });

  Future<void> logout() async {
    try {
      await client.post('/auth/logout');
    } catch (_) {
    } finally {
      client.accessToken = null;
    }
  }

  void clearLocalToken() {
    client.accessToken = null;
  }

  Future<List<ThongBao>> getThongBao(String maNguoiNhan) =>
      client.getList('/thong-bao/$maNguoiNhan', ThongBao.fromJson);

  Future<void> danhDauDaDoc(int id) async =>
      client.put('/thong-bao/$id/da-doc');

  Future<List<AccountItem>> getAccounts() =>
      client.getList('/auth/accounts', AccountItem.fromJson);

  Future<({AccountItem account, String tempPassword})> provisionAccount(
    Map<String, dynamic> payload,
  ) async {
    final data =
        await client.post('/auth/accounts', payload) as Map<String, dynamic>;
    return (
      account: AccountItem.fromJson(data['account'] as Map<String, dynamic>),
      tempPassword: (data['temporaryPassword'] ?? '').toString(),
    );
  }

  Future<String> resetTempPassword(int id) async {
    final data = await client.post(
      '/auth/accounts/$id/reset-password',
    ) as Map<String, dynamic>;
    return (data['temporaryPassword'] ?? '').toString();
  }

  Future<void> updateAccountStatus(int id, String trangThai) async =>
      client.put('/auth/accounts/$id/status', {'trangThai': trangThai});
}
