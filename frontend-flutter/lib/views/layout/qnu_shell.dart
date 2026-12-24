import 'package:flutter/material.dart';

import '../../models/auth_user.dart';
import '../../viewmodels/auth_view_model.dart';
import '../../viewmodels/de_tai_view_model.dart';
import '../../viewmodels/nghiep_vu_view_model.dart';
import '../auth/login_view.dart';
import '../auth/tai_khoan_view.dart';
import '../auth/totp_dialog.dart';
import '../cong_viec/cong_viec_view.dart';
import '../de_tai/de_tai_view.dart';
import '../dot_nckh/dot_nckh_view.dart';
import '../hoi_dong/hoi_dong_view.dart';
import '../home/home_view.dart';
import '../nhan_su/nhan_su_view.dart';
import '../tai_lieu/tai_lieu_view.dart';
import '../thong_ke/thong_ke_view.dart';
import '../widgets/common_widgets.dart';
import 'qnu_theme.dart';

class QnuShell extends StatefulWidget {
  final AuthViewModel authViewModel;
  final DeTaiViewModel deTaiViewModel;
  final NghiepVuViewModel nghiepVuViewModel;

  const QnuShell({
    super.key,
    required this.authViewModel,
    required this.deTaiViewModel,
    required this.nghiepVuViewModel,
  });

  @override
  State<QnuShell> createState() => _QnuShellState();
}

class _QnuShellState extends State<QnuShell> {
  static const _protectedTabs = {'TAIKHOAN', 'NHANSU', 'HOIDONG', 'CONGVIEC'};

  String _currentTab = 'HOME';
  String _pendingQuery = '';
  bool _pwdDialogOpen = false;

  void _navigate(String tab, {String query = ''}) => setState(() {
    _currentTab = tab;
    _pendingQuery = query;
  });

  Future<void> _logout() async {
    await widget.authViewModel.logout();
    widget.deTaiViewModel.resetSession();
    widget.nghiepVuViewModel.resetSession();
    if (mounted) _navigate('LOGIN');
  }

  String _resolveTab(AuthUser? user) {
    if (user == null && _protectedTabs.contains(_currentTab)) return 'LOGIN';
    if (user != null) {
      if (_currentTab == 'TAIKHOAN' && !user.isAdmin) return 'HOME';
      if (_currentTab == 'NHANSU' && !user.isAdminOrManager) return 'HOME';
    }
    return _currentTab;
  }

  List<(String, String)> _navItems(AuthUser? user) => [
    ('HOME', 'TRANG CHỦ'),
    ('DOT', 'ĐỢT NCKH'),
    ('DETAI', 'ĐỀ TÀI NCKH'),
    if (user?.isAdmin == true) ('TAIKHOAN', 'TÀI KHOẢN'),
    if (user?.isAdminOrManager == true) ('NHANSU', 'NHÀ KHOA HỌC & SV'),
    if (user != null) ('HOIDONG', 'HỘI ĐỒNG & ĐIỂM'),
    ('THONGKE', 'THỐNG KÊ'),
    ('TAILIEU', 'BIỂU MẪU & TÀI LIỆU'),
    if (user != null) ('CONGVIEC', 'TIẾN ĐỘ & CHAT'),
  ];

  Future<void> _openPasswordDialog({required bool mustChange}) async {
    if (_pwdDialogOpen) return;
    _pwdDialogOpen = true;
    final res = await showDialog<String>(
      context: context,
      barrierDismissible: !mustChange,
      builder: (_) => _ChangePasswordDialog(
        authViewModel: widget.authViewModel,
        mustChange: mustChange,
      ),
    );
    _pwdDialogOpen = false;
    if (!mounted) return;
    if (res == 'logout') {
      await _logout();
    } else if (res == 'changed') {
      _navigate('LOGIN');
    }
  }

  @override
  Widget build(BuildContext context) {
    return ListenableBuilder(
      listenable: widget.authViewModel,
      builder: (context, _) {
        final user = widget.authViewModel.currentUser;
        final activeTab = _resolveTab(user);
        final items = _navItems(user);
        final isWide = MediaQuery.of(context).size.width >= 960;

        if (user != null && user.mustChangePassword && !_pwdDialogOpen) {
          WidgetsBinding.instance.addPostFrameCallback((_) {
            if (mounted) _openPasswordDialog(mustChange: true);
          });
        }

        return Scaffold(
          backgroundColor: QnuColors.bg,
          drawer: isWide ? null : _buildDrawer(items, activeTab),
          body: Column(
            children: [
              _buildTopBrand(isWide, user),
              _buildNavyBar(items, isWide, activeTab),
              Expanded(
                child: SingleChildScrollView(
                  child: Column(
                    children: [_buildBody(activeTab), _buildFooter(isWide)],
                  ),
                ),
              ),
            ],
          ),
        );
      },
    );
  }

  Widget _buildDrawer(List<(String, String)> items, String activeTab) => Drawer(
    child: ListView(
      children: [
        const DrawerHeader(
          decoration: BoxDecoration(color: QnuColors.navy),
          child: Text(
            'CƠ SỞ DỮ LIỆU KHCN\nĐẠI HỌC QUY NHƠN',
            style: TextStyle(
              color: Colors.white,
              fontWeight: FontWeight.bold,
              fontSize: 16,
            ),
          ),
        ),
        for (final (id, label) in items)
          ListTile(
            selected: activeTab == id,
            title: Text(label),
            onTap: () {
              Navigator.pop(context);
              _navigate(id);
            },
          ),
      ],
    ),
  );

  Widget _pillBtn(
    String text,
    VoidCallback onTap, {
    bool primary = false,
    bool danger = false,
  }) {
    final bg = primary
        ? QnuColors.navy
        : danger
        ? const Color(0xFFFEF2F2)
        : Colors.white;
    final fg = primary
        ? Colors.white
        : danger
        ? QnuColors.crimson
        : QnuColors.navyDark;
    final border = primary
        ? QnuColors.navy
        : danger
        ? const Color(0xFFFECACA)
        : QnuColors.border;
    return InkWell(
      borderRadius: BorderRadius.circular(20),
      onTap: onTap,
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 4),
        decoration: BoxDecoration(
          color: bg,
          borderRadius: BorderRadius.circular(20),
          border: Border.all(color: border),
        ),
        child: Text(
          text,
          style: TextStyle(
            color: fg,
            fontSize: 11.5,
            fontWeight: FontWeight.w700,
          ),
        ),
      ),
    );
  }

  Widget _buildTopBrand(bool isWide, AuthUser? user) => Container(
    width: double.infinity,
    decoration: const BoxDecoration(
      color: Colors.white,
      border: Border(bottom: BorderSide(color: Color(0xFFE5E7EB))),
    ),
    child: SectionBox(
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 10),
      child: Row(
        spacing: 16,
        children: [
          InkWell(
            onTap: () => _navigate('HOME'),
            child: Image.asset('assets/images/logo_qnu.png', height: 60),
          ),
          Expanded(
            child: Column(
              crossAxisAlignment: isWide
                  ? CrossAxisAlignment.end
                  : CrossAxisAlignment.start,
              spacing: 4,
              children: [
                const Text(
                  'CƠ SỞ DỮ LIỆU KHOA HỌC VÀ CÔNG NGHỆ',
                  textAlign: TextAlign.right,
                  style: TextStyle(
                    color: QnuColors.navyDark,
                    fontWeight: FontWeight.w800,
                    fontSize: 19,
                    letterSpacing: 0.7,
                  ),
                ),
                const Text(
                  'HỆ THỐNG QUẢN LÝ ĐỀ TÀI NGHIÊN CỨU KHOA HỌC — TRƯỜNG ĐẠI HỌC QUY NHƠN',
                  textAlign: TextAlign.right,
                  style: QnuText.muted,
                ),
                Wrap(
                  spacing: 8,
                  runSpacing: 4,
                  crossAxisAlignment: WrapCrossAlignment.center,
                  alignment: isWide ? WrapAlignment.end : WrapAlignment.start,
                  children: [
                    if (user != null) ...[
                      InkWell(
                        onTap: _showNotificationsDialog,
                        borderRadius: BorderRadius.circular(20),
                        child: Padding(
                          padding: const EdgeInsets.symmetric(
                            horizontal: 4,
                            vertical: 2,
                          ),
                          child: Badge(
                            isLabelVisible:
                                widget.authViewModel.unreadCount > 0,
                            backgroundColor: QnuColors.crimson,
                            label: Text('${widget.authViewModel.unreadCount}'),
                            child: const Icon(
                              Icons.notifications_none,
                              color: QnuColors.navyDark,
                              size: 19,
                            ),
                          ),
                        ),
                      ),
                      Container(
                        padding: const EdgeInsets.symmetric(
                          horizontal: 10,
                          vertical: 3,
                        ),
                        decoration: BoxDecoration(
                          color: const Color(0xFFF1F5F9),
                          borderRadius: BorderRadius.circular(20),
                          border: Border.all(color: QnuColors.border),
                        ),
                        child: Text(
                          '${user.hoTen} (${user.vaiTro})',
                          style: const TextStyle(
                            color: QnuColors.navyDark,
                            fontSize: 11.5,
                            fontWeight: FontWeight.w700,
                          ),
                        ),
                      ),
                      _pillBtn(
                        user.totpEnabled ? '🛡️ 2FA: Bật' : '🛡️ 2FA',
                        () => showTotpDialog(context, widget.authViewModel),
                      ),
                      _pillBtn(
                        '🔑 Đổi MK',
                        () => _openPasswordDialog(mustChange: false),
                      ),
                      _pillBtn('Đăng xuất', _logout, danger: true),
                    ] else
                      _pillBtn(
                        '🔐 Đăng nhập hệ thống',
                        () => _navigate('LOGIN'),
                        primary: true,
                      ),
                  ],
                ),
              ],
            ),
          ),
        ],
      ),
    ),
  );

  Widget _buildNavyBar(
    List<(String, String)> items,
    bool isWide,
    String activeTab,
  ) => Container(
    width: double.infinity,
    decoration: const BoxDecoration(
      color: QnuColors.navy,
      boxShadow: [
        BoxShadow(
          color: Color(0x26000000),
          blurRadius: 6,
          offset: Offset(0, 2),
        ),
      ],
    ),
    child: SectionBox(
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 7),
      child: Row(
        children: [
          if (!isWide)
            Builder(
              builder: (ctx) => IconButton(
                icon: const Icon(Icons.menu, color: Colors.white),
                onPressed: () => Scaffold.of(ctx).openDrawer(),
              ),
            ),
          if (isWide)
            Expanded(
              child: SingleChildScrollView(
                scrollDirection: Axis.horizontal,
                child: Row(
                  spacing: 4,
                  children: [
                    for (final (id, label) in items)
                      InkWell(
                        borderRadius: BorderRadius.circular(30),
                        onTap: () => _navigate(id),
                        child: Container(
                          padding: const EdgeInsets.symmetric(
                            horizontal: 12,
                            vertical: 7,
                          ),
                          decoration: BoxDecoration(
                            color: activeTab == id
                                ? QnuColors.crimson
                                : Colors.transparent,
                            borderRadius: BorderRadius.circular(30),
                          ),
                          child: Text(
                            label,
                            maxLines: 1,
                            softWrap: false,
                            style: const TextStyle(
                              color: Colors.white,
                              fontSize: 12,
                              fontWeight: FontWeight.w700,
                            ),
                          ),
                        ),
                      ),
                  ],
                ),
              ),
            )
          else
            const Text(
              'CỔNG NGHIÊN CỨU KHOA HỌC QNU',
              style: TextStyle(
                color: Colors.white,
                fontSize: 12.5,
                fontWeight: FontWeight.w700,
              ),
            ),
        ],
      ),
    ),
  );

  Widget _buildBody(String activeTab) => switch (activeTab) {
    'LOGIN' => LoginView(
      authViewModel: widget.authViewModel,
      onSuccess: () => _navigate('DETAI'),
    ),
    'DOT' => DotNckhView(
      viewModel: widget.deTaiViewModel,
      authViewModel: widget.authViewModel,
    ),
    'DETAI' => DeTaiView(
      viewModel: widget.deTaiViewModel,
      authViewModel: widget.authViewModel,
      nghiepVuViewModel: widget.nghiepVuViewModel,
      initialQuery: _pendingQuery,
      onNavigateTab: (tab) => _navigate(tab),
    ),
    'HOIDONG' => HoiDongView(
      viewModel: widget.nghiepVuViewModel,
      authViewModel: widget.authViewModel,
      deTaiViewModel: widget.deTaiViewModel,
    ),
    'TAILIEU' => TaiLieuView(
      viewModel: widget.nghiepVuViewModel,
      authViewModel: widget.authViewModel,
    ),
    'CONGVIEC' => CongViecChatView(
      viewModel: widget.nghiepVuViewModel,
      deTaiViewModel: widget.deTaiViewModel,
    ),
    'THONGKE' => ThongKeView(
      viewModel: widget.nghiepVuViewModel,
      authViewModel: widget.authViewModel,
      deTaiViewModel: widget.deTaiViewModel,
    ),
    'NHANSU' => NhanSuView(viewModel: widget.nghiepVuViewModel),
    'TAIKHOAN' => TaiKhoanView(authViewModel: widget.authViewModel),
    _ => HomeView(
      viewModel: widget.nghiepVuViewModel,
      deTaiViewModel: widget.deTaiViewModel,
      onSearchTopics: (q) => _navigate('DETAI', query: q),
      onNavigateTab: (tab) => _navigate(tab),
    ),
  };

  Widget _buildFooter(bool isWide) {
    final quickLinks = [
      ('DETAI', 'Danh mục Đề tài - Dự án - Sáng kiến'),
      if (widget.authViewModel.currentUser?.isAdminOrManager ?? false)
        ('NHANSU', 'Đội ngũ Nhà khoa học - Giảng viên'),
      ('TAILIEU', 'Kho biểu mẫu & Tài liệu thuyết minh'),
      ('THONGKE', 'Báo cáo thống kê KHCN'),
    ];
    const heading = TextStyle(
      color: Colors.white,
      fontSize: 16,
      fontWeight: FontWeight.w700,
      letterSpacing: 0.4,
    );
    const contactStyle = TextStyle(
      color: Color(0xFFB0B7C3),
      fontSize: 13,
      height: 1.6,
    );

    return Container(
      width: double.infinity,
      margin: const EdgeInsets.only(top: 40),
      color: const Color(0xFF333333),
      child: Column(
        children: [
          SectionBox(
            padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 32),
            child: ResponsiveRow(
              isWide: isWide,
              gap: isWide ? 32 : 24,
              flex: const [14, 10],
              children: [
                const Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  spacing: 6,
                  children: [
                    Text('THÔNG TIN LIÊN HỆ', style: heading),
                    SizedBox(height: 6),
                    Text(
                      '📍 Địa chỉ: Phòng Khoa học công nghệ & Hợp tác quốc tế - Trường Đại học Quy Nhơn. Số 170 An Dương Vương, TP Quy Nhơn',
                      style: contactStyle,
                    ),
                    Text('📞 Số điện thoại: 0256 3846817', style: contactStyle),
                    Text('✉️ Email: pkhcn@qnu.edu.vn', style: contactStyle),
                  ],
                ),
                Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  spacing: 8,
                  children: [
                    const Text('LIÊN KẾT NHANH', style: heading),
                    const SizedBox(height: 4),
                    for (final (tab, label) in quickLinks)
                      InkWell(
                        onTap: () => _navigate(tab),
                        child: Text(
                          label,
                          style: const TextStyle(
                            color: Color(0xFFCBD5E1),
                            fontSize: 13,
                          ),
                        ),
                      ),
                  ],
                ),
              ],
            ),
          ),
          Container(
            width: double.infinity,
            color: Colors.black,
            padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 12),
            child: const Text(
              'Bản quyền thuộc Trường Đại học Quy Nhơn © 2026 — Hệ thống Quản lý Nghiên cứu Khoa học (SOA Microservices).',
              textAlign: TextAlign.center,
              style: TextStyle(color: Color(0xFF94A3B8), fontSize: 12),
            ),
          ),
        ],
      ),
    );
  }

  void _showNotificationsDialog() {
    widget.authViewModel.loadNotifications();
    showDialog(
      context: context,
      builder: (_) => AlertDialog(
        title: const Text('Thông báo hệ thống'),
        content: SizedBox(
          width: 400,
          height: 280,
          child: ListenableBuilder(
            listenable: widget.authViewModel,
            builder: (context, _) {
              final list = widget.authViewModel.notifications;
              if (list.isEmpty) {
                return const Center(child: Text('Không có thông báo mới.'));
              }
              return ListView.builder(
                itemCount: list.length,
                itemBuilder: (_, i) {
                  final tb = list[i];
                  return ListTile(
                    title: Text(
                      tb.tieuDe,
                      style: TextStyle(
                        fontWeight: tb.daDoc
                            ? FontWeight.normal
                            : FontWeight.bold,
                      ),
                    ),
                    subtitle: Text(tb.noiDung),
                    onTap: () => widget.authViewModel.markAsRead(tb),
                  );
                },
              );
            },
          ),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context),
            child: const Text('Đóng'),
          ),
        ],
      ),
    );
  }
}

class _ChangePasswordDialog extends StatefulWidget {
  final AuthViewModel authViewModel;
  final bool mustChange;

  const _ChangePasswordDialog({
    required this.authViewModel,
    required this.mustChange,
  });

  @override
  State<_ChangePasswordDialog> createState() => _ChangePasswordDialogState();
}

class _ChangePasswordDialogState extends State<_ChangePasswordDialog> {
  final _oldCtrl = TextEditingController();
  final _newCtrl = TextEditingController();

  @override
  void dispose() {
    _oldCtrl.dispose();
    _newCtrl.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    if (await widget.authViewModel.doiMatKhauLanDau(
          _oldCtrl.text,
          _newCtrl.text,
        ) &&
        mounted) {
      Navigator.pop(context, 'changed');
    }
  }

  @override
  Widget build(BuildContext context) => PopScope(
    canPop: !widget.mustChange,
    child: ListenableBuilder(
      listenable: widget.authViewModel,
      builder: (context, _) => AlertDialog(
        title: Text(
          widget.mustChange
              ? '🔒 Bắt buộc đổi mật khẩu lần đầu'
              : '🔑 Đổi mật khẩu tài khoản',
        ),
        content: SizedBox(
          width: 400,
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            spacing: 10,
            children: [
              Text(
                widget.mustChange
                    ? 'Tài khoản đang dùng mật khẩu tạm do Quản trị viên cấp. Vui lòng đổi sang mật khẩu cá nhân mới (≥ 8 ký tự gồm chữ và số).'
                    : 'Nhập mật khẩu hiện tại và mật khẩu mới (≥ 8 ký tự gồm chữ và số).',
                style: QnuText.muted,
              ),
              MessageBanner(error: widget.authViewModel.error),
              TextField(
                controller: _oldCtrl,
                obscureText: true,
                decoration: const InputDecoration(
                  labelText: 'Mật khẩu hiện tại',
                ),
              ),
              TextField(
                controller: _newCtrl,
                obscureText: true,
                decoration: const InputDecoration(
                  labelText: 'Mật khẩu mới (≥ 8 ký tự, chữ + số)',
                ),
              ),
            ],
          ),
        ),
        actions: [
          TextButton(
            onPressed: () {
              widget.authViewModel.error = null;
              Navigator.pop(context, widget.mustChange ? 'logout' : null);
            },
            child: Text(widget.mustChange ? 'Đăng xuất' : 'Đóng'),
          ),
          FilledButton(
            onPressed: widget.authViewModel.isLoading ? null : _submit,
            child: const Text('Đổi mật khẩu & đăng nhập lại'),
          ),
        ],
      ),
    ),
  );
}
