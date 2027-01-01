import 'package:flutter/material.dart';

import '../../models/auth_user.dart';
import '../../viewmodels/auth_view_model.dart';
import '../../viewmodels/de_tai_view_model.dart';
import '../../viewmodels/lecturer_evaluation_view_model.dart';
import '../../viewmodels/nghiep_vu_view_model.dart';
import '../auth/login_view.dart';
import '../auth/tai_khoan_view.dart';
import '../auth/totp_dialog.dart';
import '../cong_viec/cong_viec_view.dart';
import '../de_tai/de_tai_view.dart';
import '../dot_nckh/dot_nckh_view.dart';
import '../hoi_dong/diem_view.dart';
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
  static const _protectedTabs = {
    'TAIKHOAN',
    'NHANSU',
    'HOIDONG',
    'DIEM',
    'CONGVIEC',
  };

  late final _evaluation = LecturerEvaluationViewModel(
    widget.nghiepVuViewModel.model,
    widget.deTaiViewModel.model,
  );

  @override
  void initState() {
    super.initState();
    widget.authViewModel.addListener(_syncLecturer);
    _syncLecturer();
  }

  void _syncLecturer() {
    final user = widget.authViewModel.currentUser;
    _evaluation.setLecturer(
      user != null && user.isLecturer ? user.maDinhDanh : '',
    );
  }

  @override
  void dispose() {
    widget.authViewModel.removeListener(_syncLecturer);
    _evaluation.dispose();
    super.dispose();
  }

  String _currentTab = 'HOME';
  String _pendingQuery = '';
  bool _pwdDialogOpen = false;

  void _navigate(String tab, {String query = ''}) {
    if (tab == 'HOIDONG' || tab == 'DIEM') {
      _evaluation.refresh(includeScores: tab == 'DIEM');
    }
    setState(() {
      _currentTab = tab;
      _pendingQuery = query;
    });
  }

  Future<void> _logout() async {
    await widget.authViewModel.logout();
    widget.deTaiViewModel.resetSession();
    widget.nghiepVuViewModel.resetSession();
    if (mounted) _navigate('LOGIN');
  }

  bool _canOpenTasks(AuthUser user, bool desktop) =>
      !desktop || user.isStudent || user.isLecturer;

  String _resolveTab(AuthUser? user, bool desktop) {
    if (user == null && _protectedTabs.contains(_currentTab)) return 'LOGIN';
    if (user != null) {
      if (_currentTab == 'TAIKHOAN' && !user.isAdmin) return 'HOME';
      if (_currentTab == 'NHANSU' && !user.isAdminOrManager) return 'HOME';
      if (_currentTab == 'DIEM' && !user.isLecturer) return 'HOME';
      if (_currentTab == 'CONGVIEC' && !_canOpenTasks(user, desktop)) {
        return 'HOME';
      }
      if (user.isLecturer &&
          (_currentTab == 'THONGKE' ||
              (_currentTab == 'HOIDONG' && _evaluation.councils.isEmpty))) {
        return 'HOME';
      }
    }
    return _currentTab;
  }

  List<(String, String)> _navItems(AuthUser? user, bool desktop) => [
    ('HOME', 'TRANG CHỦ'),
    ('DOT', 'ĐỢT NCKH'),
    ('DETAI', 'ĐỀ TÀI NCKH'),
    if (user?.isAdmin == true) ('TAIKHOAN', 'TÀI KHOẢN'),
    if (user?.isAdminOrManager == true) ('NHANSU', 'NHÀ KHOA HỌC & SV'),
    if (user?.isLecturer == true) ...[
      if (_evaluation.councils.isNotEmpty) ('HOIDONG', 'HỘI ĐỒNG'),
      ('DIEM', 'ĐIỂM'),
    ] else ...[
      if (user != null) ('HOIDONG', 'HỘI ĐỒNG & ĐIỂM'),
      ('THONGKE', 'THỐNG KÊ'),
    ],
    ('TAILIEU', 'BIỂU MẪU & TÀI LIỆU'),
    if (user != null && _canOpenTasks(user, desktop))
      ('CONGVIEC', 'TIẾN ĐỘ & CHAT'),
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
      listenable: Listenable.merge([widget.authViewModel, _evaluation]),
      builder: (context, _) {
        final user = widget.authViewModel.currentUser;
        final isWide = isDesktopLayout(context);
        final activeTab = _resolveTab(user, isWide);
        final items = _navItems(user, isWide);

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
              if (!isWide && user != null && user.isLecturer)
                _compactLecturerHeader(user)
              else
                _buildTopBrand(isWide, user),
              _buildNavyBar(items, isWide, activeTab),
              Expanded(
                child: SingleChildScrollView(
                  child: Column(
                    children: [
                      _buildBody(activeTab, user),
                      _buildFooter(isWide),
                    ],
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

  Widget _compactLecturerHeader(AuthUser user) => ColoredBox(
    color: Colors.white,
    child: Padding(
      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 8),
      child: Row(
        children: [
          Expanded(
            child: Align(
              alignment: Alignment.centerLeft,
              child: InkWell(
                onTap: () => _navigate('HOME'),
                child: Image.asset(
                  'assets/images/logo_qnu.png',
                  height: 46,
                  fit: BoxFit.contain,
                ),
              ),
            ),
          ),
          IconButton(
            tooltip: 'Thông báo',
            onPressed: _showNotificationsDialog,
            icon: Badge.count(
              count: widget.authViewModel.unreadCount,
              isLabelVisible: widget.authViewModel.unreadCount > 0,
              child: const Icon(Icons.notifications_none),
            ),
          ),
          PopupMenuButton<VoidCallback>(
            tooltip: 'Tài khoản',
            icon: const Icon(Icons.account_circle_outlined),
            onSelected: (action) => action(),
            itemBuilder: (_) => [
              PopupMenuItem(
                enabled: false,
                child: Text(user.hoTen, style: QnuText.bold),
              ),
              PopupMenuItem(
                value: () => showTotpDialog(context, widget.authViewModel),
                child: Text(user.totpEnabled ? '2FA đã bật' : 'Thiết lập 2FA'),
              ),
              PopupMenuItem(
                value: () => _openPasswordDialog(mustChange: false),
                child: const Text('Đổi mật khẩu'),
              ),
              PopupMenuItem(value: _logout, child: const Text('Đăng xuất')),
            ],
          ),
        ],
      ),
    ),
  );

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
                          user.hoTen,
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
            const Flexible(
              child: Text(
                'CỔNG NGHIÊN CỨU KHOA HỌC QNU',
                style: TextStyle(
                  color: Colors.white,
                  fontSize: 12.5,
                  fontWeight: FontWeight.w700,
                ),
              ),
            ),
        ],
      ),
    ),
  );

  Widget _buildBody(String activeTab, AuthUser? user) => switch (activeTab) {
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
      evaluation: user?.isLecturer == true ? _evaluation : null,
    ),
    'DIEM' => DiemView(viewModel: _evaluation),
    'TAILIEU' => TaiLieuView(
      viewModel: widget.nghiepVuViewModel,
      authViewModel: widget.authViewModel,
      deTaiViewModel: widget.deTaiViewModel,
    ),
    'CONGVIEC' => CongViecChatView(
      viewModel: widget.nghiepVuViewModel,
      deTaiViewModel: widget.deTaiViewModel,
      user: user!,
    ),
    'THONGKE' => ThongKeView(
      viewModel: widget.nghiepVuViewModel,
      authViewModel: widget.authViewModel,
      deTaiViewModel: widget.deTaiViewModel,
    ),
    'NHANSU' => NhanSuView(viewModel: widget.nghiepVuViewModel),
    'TAIKHOAN' => TaiKhoanView(authViewModel: widget.authViewModel),
    _ => HomeView(
      showStatistics: user?.isLecturer != true,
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
      if (widget.authViewModel.currentUser?.isLecturer != true)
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
              'Bản quyền thuộc Trường Đại học Quy Nhơn © 2026 — Hệ thống Quản lý Nghiên cứu Khoa học.',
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
          widget.mustChange ? 'Đổi mật khẩu lần đầu' : 'Đổi mật khẩu',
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
                    ? 'Tài khoản đang dùng mật khẩu tạm. Vui lòng đặt mật khẩu mới (tối thiểu 8 ký tự gồm chữ và số).'
                    : 'Nhập mật khẩu hiện tại và mật khẩu mới.',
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
                decoration: const InputDecoration(labelText: 'Mật khẩu mới'),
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
