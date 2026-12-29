import 'package:flutter/foundation.dart';

import '../data/auth_model.dart';
import '../models/auth_user.dart';

class AuthViewModel extends ChangeNotifier {
  final AuthModel model;

  AuthUser? currentUser;
  List<ThongBao> notifications = [];
  List<AccountItem> accounts = [];
  bool isLoading = false;
  String? error;
  String? tempPasswordBanner;
  String? pendingMfaToken;
  String? pendingMfaUsername;

  AuthViewModel(this.model);

  bool get isLoggedIn => currentUser != null;
  bool get isWaiting2fa => pendingMfaToken != null;
  int get unreadCount => notifications.where((n) => !n.daDoc).length;

  Future<T> _run<T>(
    Future<T> Function() task,
    T fallback, {
    bool showLoading = true,
    bool clearBanner = false,
  }) async {
    if (showLoading) isLoading = true;
    error = null;
    if (clearBanner) tempPasswordBanner = null;
    notifyListeners();
    try {
      return await task();
    } catch (e) {
      error = e.toString();
      return fallback;
    } finally {
      if (showLoading) isLoading = false;
      notifyListeners();
    }
  }

  Future<bool> login(String username, String password) {
    pendingMfaToken = null;
    pendingMfaUsername = null;
    return _run(() async {
      final res = await model.login(username.trim(), password);
      if (res.requires2fa && res.mfaToken != null) {
        pendingMfaToken = res.mfaToken;
        pendingMfaUsername = res.tenDangNhap;
        return false;
      }
      currentUser = res;
      if (currentUser!.maDinhDanh.isNotEmpty) await loadNotifications();
      return true;
    }, false);
  }

  Future<bool> verify2fa(String code) async {
    final token = pendingMfaToken;
    if (token == null) return false;
    return _run(() async {
      currentUser = await model.verify2fa(token, code.trim());
      pendingMfaToken = null;
      pendingMfaUsername = null;
      if (currentUser!.maDinhDanh.isNotEmpty) await loadNotifications();
      return true;
    }, false);
  }

  void cancel2fa() {
    pendingMfaToken = null;
    pendingMfaUsername = null;
    error = null;
    notifyListeners();
  }

  Future<TotpSetupData> setup2fa() => model.setup2fa();

  Future<void> enable2fa(String code) async {
    await model.enable2fa(code.trim());
    if (currentUser != null) {
      currentUser = currentUser!.copyWith(totpEnabled: true);
      notifyListeners();
    }
  }

  Future<void> disable2fa(String matKhau, String code) async {
    await model.disable2fa(matKhau, code.trim());
    if (currentUser != null) {
      currentUser = currentUser!.copyWith(totpEnabled: false);
      notifyListeners();
    }
  }

  Future<bool> register({
    required String username,
    required String password,
    required String hoTen,
    required String email,
    required String maSv,
  }) => _run(() async {
    currentUser = await model.register(
      tenDangNhap: username.trim(),
      matKhau: password,
      hoTen: hoTen.trim(),
      email: email.trim(),
      maSinhVien: maSv.trim(),
    );
    return true;
  }, false);

  Future<bool> doiMatKhauLanDau(String matKhauCu, String matKhauMoi) =>
      _run(() async {
        await model.doiMatKhau(matKhauCu, matKhauMoi);
        model.clearLocalToken();
        _clearState();
        return true;
      }, false);

  Future<String> quenMatKhau(String identifier) =>
      model.quenMatKhau(identifier.trim());

  Future<void> datLaiMatKhau(
    String identifier,
    String otp,
    String matKhauMoi,
  ) => model.datLaiMatKhau(identifier.trim(), otp.trim(), matKhauMoi);

  Future<void> loadNotifications() async {
    final ma = currentUser?.maDinhDanh;
    if (ma == null || ma.isEmpty) return;
    try {
      notifications = await model.getThongBao(ma);
      notifyListeners();
    } catch (_) {}
  }

  Future<void> markAsRead(ThongBao tb) async {
    if (tb.daDoc) return;
    try {
      await model.danhDauDaDoc(tb.id);
      tb.daDoc = true;
      notifyListeners();
    } catch (_) {}
  }

  Future<void> loadAccounts() => _run(() async {
    accounts = await model.getAccounts();
  }, null);

  Future<bool> provisionAccount(Map<String, dynamic> payload) => _run(
    () async {
      final res = await model.provisionAccount(payload);
      tempPasswordBanner =
          'Đã cấp "${res.account.tenDangNhap}" — Mật khẩu tạm (1 lần): ${res.tempPassword}';
      await loadAccounts();
      return true;
    },
    false,
    showLoading: false,
    clearBanner: true,
  );

  Future<void> resetTempPassword(AccountItem acc) => _run(
    () async {
      final pwd = await model.resetTempPassword(acc.id);
      tempPasswordBanner = 'Mật khẩu tạm mới cho "${acc.tenDangNhap}": $pwd';
      await loadAccounts();
    },
    null,
    showLoading: false,
    clearBanner: true,
  );

  Future<void> toggleAccountStatus(AccountItem acc) => _run(
    () async {
      await model.updateAccountStatus(
        acc.id,
        acc.trangThai == 'HOAT_DONG' ? 'BI_KHOA' : 'HOAT_DONG',
      );
      await loadAccounts();
    },
    null,
    showLoading: false,
  );

  void _clearState([String? reason]) {
    currentUser = null;
    notifications = [];
    accounts = [];
    pendingMfaToken = null;
    pendingMfaUsername = null;
    error = reason;
    tempPasswordBanner = null;
    isLoading = false;
    notifyListeners();
  }

  Future<void> logout() async {
    await model.logout();
    _clearState();
  }

  void forceLogout(String reason) {
    model.client.accessToken = null;
    _clearState(reason);
  }
}
