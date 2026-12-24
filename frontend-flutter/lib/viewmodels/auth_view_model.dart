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

  Future<bool> login(String username, String password) async {
    isLoading = true;
    error = null;
    pendingMfaToken = null;
    pendingMfaUsername = null;
    notifyListeners();

    try {
      final res = await model.login(username.trim(), password);
      if (res.requires2fa && res.mfaToken != null) {
        pendingMfaToken = res.mfaToken;
        pendingMfaUsername = res.tenDangNhap;
        return false;
      }
      currentUser = res;
      if (currentUser!.maDinhDanh.isNotEmpty) {
        await loadNotifications();
      }
      return true;
    } catch (e) {
      error = e.toString();
      return false;
    } finally {
      isLoading = false;
      notifyListeners();
    }
  }

  Future<bool> verify2fa(String code) async {
    final token = pendingMfaToken;
    if (token == null) return false;
    isLoading = true;
    error = null;
    notifyListeners();

    try {
      currentUser = await model.verify2fa(token, code.trim());
      pendingMfaToken = null;
      pendingMfaUsername = null;
      if (currentUser!.maDinhDanh.isNotEmpty) {
        await loadNotifications();
      }
      return true;
    } catch (e) {
      error = e.toString();
      return false;
    } finally {
      isLoading = false;
      notifyListeners();
    }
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
  }) async {
    isLoading = true;
    error = null;
    notifyListeners();

    try {
      currentUser = await model.register(
        tenDangNhap: username.trim(),
        matKhau: password,
        hoTen: hoTen.trim(),
        email: email.trim(),
        maSinhVien: maSv.trim(),
      );
      return true;
    } catch (e) {
      error = e.toString();
      return false;
    } finally {
      isLoading = false;
      notifyListeners();
    }
  }

  Future<bool> doiMatKhauLanDau(String matKhauCu, String matKhauMoi) async {
    isLoading = true;
    error = null;
    notifyListeners();

    try {
      await model.doiMatKhau(matKhauCu, matKhauMoi);
      await logout();
      return true;
    } catch (e) {
      error = e.toString();
      isLoading = false;
      notifyListeners();
      return false;
    }
  }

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

  Future<void> loadAccounts() async {
    isLoading = true;
    error = null;
    notifyListeners();
    try {
      accounts = await model.getAccounts();
    } catch (e) {
      error = e.toString();
    } finally {
      isLoading = false;
      notifyListeners();
    }
  }

  Future<bool> provisionAccount(Map<String, dynamic> payload) async {
    error = null;
    tempPasswordBanner = null;
    notifyListeners();
    try {
      final res = await model.provisionAccount(payload);
      tempPasswordBanner =
          'Đã cấp "${res.account.tenDangNhap}" — Mật khẩu tạm (1 lần): ${res.tempPassword}';
      await loadAccounts();
      return true;
    } catch (e) {
      error = e.toString();
      notifyListeners();
      return false;
    }
  }

  Future<void> resetTempPassword(AccountItem acc) async {
    error = null;
    tempPasswordBanner = null;
    notifyListeners();
    try {
      final pwd = await model.resetTempPassword(acc.id);
      tempPasswordBanner = 'Mật khẩu tạm mới cho "${acc.tenDangNhap}": $pwd';
      await loadAccounts();
    } catch (e) {
      error = e.toString();
      notifyListeners();
    }
  }

  Future<void> toggleAccountStatus(AccountItem acc) async {
    error = null;
    notifyListeners();
    try {
      await model.updateAccountStatus(
        acc.id,
        acc.trangThai == 'HOAT_DONG' ? 'BI_KHOA' : 'HOAT_DONG',
      );
      await loadAccounts();
    } catch (e) {
      error = e.toString();
      notifyListeners();
    }
  }

  Future<void> logout() async {
    await model.logout();
    currentUser = null;
    notifications = [];
    accounts = [];
    error = null;
    tempPasswordBanner = null;
    isLoading = false;
    notifyListeners();
  }

  void forceLogout(String reason) {
    model.client.accessToken = null;
    currentUser = null;
    notifications = [];
    accounts = [];
    error = reason;
    tempPasswordBanner = null;
    isLoading = false;
    notifyListeners();
  }
}
