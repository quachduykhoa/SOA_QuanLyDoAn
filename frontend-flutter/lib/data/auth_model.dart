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

  Future<TotpSetupData> setup2fa() async {
    final data = await client.post('/auth/2fa/setup');
    return TotpSetupData.fromJson(data as Map<String, dynamic>);
  }

  Future<void> enable2fa(String code) async {
    await client.post('/auth/2fa/enable', {'code': code});
  }

  Future<void> disable2fa(String matKhau, String code) async {
    await client.post('/auth/2fa/disable', {'matKhau': matKhau, 'code': code});
  }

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

  Future<void> doiMatKhau(String matKhauCu, String matKhauMoi) async {
    await client.post('/auth/doi-mat-khau', {
      'matKhauCu': matKhauCu,
      'matKhauMoi': matKhauMoi,
    });
  }

  Future<void> logout() async {
    try {
      await client.post('/auth/logout');
    } catch (_) {
    } finally {
      client.accessToken = null;
    }
  }

  Future<List<ThongBao>> getThongBao(String maNguoiNhan) async {
    final data = await client.get('/thong-bao/$maNguoiNhan');
    if (data is! List) return [];
    return data
        .whereType<Map<String, dynamic>>()
        .map(ThongBao.fromJson)
        .toList();
  }

  Future<void> danhDauDaDoc(int id) async {
    await client.put('/thong-bao/$id/da-doc');
  }

  Future<List<AccountItem>> getAccounts() async {
    final data = await client.get('/auth/accounts');
    if (data is! List) return [];
    return data
        .whereType<Map<String, dynamic>>()
        .map(AccountItem.fromJson)
        .toList();
  }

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

  Future<void> updateAccountStatus(int id, String trangThai) async {
    await client.put('/auth/accounts/$id/status', {'trangThai': trangThai});
  }
}
