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
  bool _showChangePwdModal = false;

  final _oldPwdCtrl = TextEditingController();
  final _newPwdCtrl = TextEditingController();

  @override
  void dispose() {
    _oldPwdCtrl.dispose();
    _newPwdCtrl.dispose();
    super.dispose();
  }

  void _navigate(String tab, {String query = ''}) {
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

  String _resolveTab(AuthUser? user) {
    if (user == null && _protectedTabs.contains(_currentTab)) return 'LOGIN';
    if (user != null) {
      if (_currentTab == 'TAIKHOAN' && !user.isAdmin) return 'HOME';
      if (_currentTab == 'NHANSU' && !user.isAdminOrManager) return 'HOME';
    }
    return _currentTab;
  }

  List<(String id, String label)> _navItems(AuthUser? user) => [
    ('HOME', 'TRANG CHỦ'),
    ('DOT', 'ĐỢT NCKH'),
    ('DETAI', 'ĐỀ TÀI NCKH'),
    if (user != null && user.isAdmin) ('TAIKHOAN', 'TÀI KHOẢN'),
    if (user != null && user.isAdminOrManager) ('NHANSU', 'NHÀ KHOA HỌC & SV'),
    if (user != null) ('HOIDONG', 'HỘI ĐỒNG & ĐIỂM'),
    ('THONGKE', 'THỐNG KÊ'),
    ('TAILIEU', 'BIỂU MẪU & TÀI LIỆU'),
    if (user != null) ('CONGVIEC', 'TIẾN ĐỘ & CHAT'),
  ];

  @override
  Widget build(BuildContext context) {
    return ListenableBuilder(
      listenable: widget.authViewModel,
      builder: (context, _) {
        final user = widget.authViewModel.currentUser;
        final activeTab = _resolveTab(user);
        final items = _navItems(user);
        final isWide = MediaQuery.of(context).size.width >= 960;
        final mustChange = user != null && user.mustChangePassword;

        return Scaffold(
          backgroundColor: QnuColors.bg,
          drawer: isWide ? null : _buildDrawer(items, activeTab),
          body: Stack(
            children: [
              Column(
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
              if (mustChange || _showChangePwdModal)
                _buildPasswordModal(mustChange: mustChange),
            ],
          ),
        );
      },
    );
  }

  Widget _buildDrawer(List<(String, String)> items, String activeTab) {
    return Drawer(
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
  }

  Widget _buildTopBrand(bool isWide, AuthUser? user) {
    return Container(
      width: double.infinity,
      decoration: const BoxDecoration(
        color: Colors.white,
        border: Border(bottom: BorderSide(color: Color(0xFFE5E7EB))),
      ),
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 10),
      child: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 1200),
          child: Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              InkWell(
                onTap: () => _navigate('HOME'),
                child: Image.asset('assets/images/logo_qnu.png', height: 60),
              ),
              const SizedBox(width: 16),
              Expanded(
                child: Column(
                  crossAxisAlignment: isWide
                      ? CrossAxisAlignment.end
                      : CrossAxisAlignment.start,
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
                    const SizedBox(height: 2),
                    const Text(
                      'HỆ THỐNG QUẢN LÝ ĐỀ TÀI NGHIÊN CỨU KHOA HỌC — TRƯỜNG ĐẠI HỌC QUY NHƠN',
                      textAlign: TextAlign.right,
                      style: TextStyle(
                        color: QnuColors.textMuted,
                        fontSize: 11.5,
                        fontWeight: FontWeight.w600,
                      ),
                    ),
                    const SizedBox(height: 6),
                    _buildUserActions(isWide, user),
                  ],
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }

  Widget _buildUserActions(bool isWide, AuthUser? user) {
    return Wrap(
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
              padding: const EdgeInsets.symmetric(horizontal: 4, vertical: 2),
              child: Badge(
                isLabelVisible: widget.authViewModel.unreadCount > 0,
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
            padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 3),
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
          _topAuthBtn(
            user.totpEnabled ? '🛡️ 2FA: Bật' : '🛡️ 2FA',
            () => showTotpDialog(context, widget.authViewModel),
          ),
          _topAuthBtn(
            '🔑 Đổi MK',
            () => setState(() => _showChangePwdModal = true),
          ),
          _topAuthBtn('Đăng xuất', _logout, danger: true),
        ] else
          _topAuthBtn(
            '🔐 Đăng nhập hệ thống',
            () => _navigate('LOGIN'),
            primary: true,
          ),
      ],
    );
  }

  Widget _topAuthBtn(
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

  Widget _buildNavyBar(
    List<(String, String)> items,
    bool isWide,
    String activeTab,
  ) {
    return Container(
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
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 7),
      child: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 1200),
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
                Expanded(child: _buildNavLinks(items, activeTab))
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
      ),
    );
  }

  Widget _buildNavLinks(List<(String, String)> items, String activeTab) {
    return SingleChildScrollView(
      scrollDirection: Axis.horizontal,
      child: Row(
        children: [
          for (final (id, label) in items)
            Padding(
              padding: const EdgeInsets.only(right: 4),
              child: InkWell(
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
            ),
        ],
      ),
    );
  }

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
    final contactCol = _buildFooterContact();
    final linksCol = _buildFooterLinks();
    return Container(
      width: double.infinity,
      margin: const EdgeInsets.only(top: 40),
      color: const Color(0xFF333333),
      child: Column(
        children: [
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 36),
            child: Center(
              child: ConstrainedBox(
                constraints: const BoxConstraints(maxWidth: 1200),
                child: isWide
                    ? Row(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Expanded(flex: 14, child: contactCol),
                          const SizedBox(width: 32),
                          Expanded(flex: 10, child: linksCol),
                        ],
                      )
                    : Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          contactCol,
                          const SizedBox(height: 24),
                          linksCol,
                        ],
                      ),
              ),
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

  Widget _buildFooterContact() {
    return const Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(
          'THÔNG TIN LIÊN HỆ',
          style: TextStyle(
            color: Colors.white,
            fontSize: 16,
            fontWeight: FontWeight.w700,
            letterSpacing: 0.4,
          ),
        ),
        SizedBox(height: 14),
        Text(
          '📍 Địa chỉ: Phòng Khoa học công nghệ & Hợp tác quốc tế - Trường Đại học Quy Nhơn. Số 170 An Dương Vương, TP Quy Nhơn',
          style: TextStyle(color: Color(0xFFB0B7C3), fontSize: 13, height: 1.6),
        ),
        SizedBox(height: 6),
        Text(
          '📞 Số điện thoại: 0256 3846817',
          style: TextStyle(color: Color(0xFFB0B7C3), fontSize: 13),
        ),
        SizedBox(height: 6),
        Text(
          '✉️ Email: pkhcn@qnu.edu.vn',
          style: TextStyle(color: Color(0xFFB0B7C3), fontSize: 13),
        ),
      ],
    );
  }

  Widget _buildFooterLinks() {
    final quickLinks = [
      ('DETAI', 'Danh mục Đề tài - Dự án - Sáng kiến'),
      if (widget.authViewModel.currentUser?.isAdminOrManager ?? false)
        ('NHANSU', 'Đội ngũ Nhà khoa học - Giảng viên'),
      ('TAILIEU', 'Kho biểu mẫu & Tài liệu thuyết minh'),
      ('THONGKE', 'Báo cáo thống kê KHCN'),
    ];
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        const Text(
          'LIÊN KẾT NHANH',
          style: TextStyle(
            color: Colors.white,
            fontSize: 16,
            fontWeight: FontWeight.w700,
            letterSpacing: 0.4,
          ),
        ),
        const SizedBox(height: 14),
        for (final (tab, label) in quickLinks)
          Padding(
            padding: const EdgeInsets.only(bottom: 8),
            child: InkWell(
              onTap: () => _navigate(tab),
              child: Text(
                label,
                style: const TextStyle(color: Color(0xFFCBD5E1), fontSize: 13),
              ),
            ),
          ),
      ],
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

  Future<void> _submitPasswordChange() async {
    final ok = await widget.authViewModel.doiMatKhauLanDau(
      _oldPwdCtrl.text,
      _newPwdCtrl.text,
    );
    if (ok && mounted) {
      _oldPwdCtrl.clear();
      _newPwdCtrl.clear();
      setState(() => _showChangePwdModal = false);
      _navigate('LOGIN');
    }
  }

  void _closePasswordModal() {
    _oldPwdCtrl.clear();
    _newPwdCtrl.clear();
    widget.authViewModel.error = null;
    setState(() => _showChangePwdModal = false);
  }

  Widget _buildPasswordModal({required bool mustChange}) {
    final err = widget.authViewModel.error;
    return Container(
      color: const Color(0xB80F172A),
      alignment: Alignment.center,
      padding: const EdgeInsets.all(16),
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 440),
        child: Card(
          child: Padding(
            padding: const EdgeInsets.all(24),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                Text(
                  mustChange
                      ? '🔒 Bắt buộc đổi mật khẩu lần đầu'
                      : '🔑 Đổi mật khẩu tài khoản',
                  style: const TextStyle(
                    fontSize: 17,
                    fontWeight: FontWeight.bold,
                    color: QnuColors.navyDark,
                  ),
                ),
                const SizedBox(height: 8),
                Text(
                  mustChange
                      ? 'Tài khoản đang dùng mật khẩu tạm do Quản trị viên cấp. Vui lòng đổi sang mật khẩu cá nhân mới (≥ 8 ký tự gồm chữ và số).'
                      : 'Nhập mật khẩu hiện tại và mật khẩu mới (≥ 8 ký tự gồm chữ và số).',
                  style: const TextStyle(
                    fontSize: 13,
                    color: QnuColors.textMuted,
                  ),
                ),
                if (err != null && err.isNotEmpty) ...[
                  const SizedBox(height: 10),
                  Text(
                    err,
                    style: const TextStyle(
                      color: QnuColors.crimson,
                      fontSize: 13,
                      fontWeight: FontWeight.w600,
                    ),
                  ),
                ],
                const SizedBox(height: 12),
                TextField(
                  controller: _oldPwdCtrl,
                  obscureText: true,
                  decoration: const InputDecoration(
                    labelText: 'Mật khẩu hiện tại',
                    border: OutlineInputBorder(),
                  ),
                ),
                const SizedBox(height: 10),
                TextField(
                  controller: _newPwdCtrl,
                  obscureText: true,
                  decoration: const InputDecoration(
                    labelText: 'Mật khẩu mới (≥ 8 ký tự, chữ + số)',
                    border: OutlineInputBorder(),
                  ),
                ),
                const SizedBox(height: 14),
                Row(
                  mainAxisAlignment: MainAxisAlignment.end,
                  children: [
                    TextButton(
                      onPressed: mustChange ? _logout : _closePasswordModal,
                      child: Text(mustChange ? 'Đăng xuất' : 'Đóng'),
                    ),
                    const SizedBox(width: 8),
                    FilledButton(
                      style: FilledButton.styleFrom(
                        backgroundColor: QnuColors.navy,
                      ),
                      onPressed: widget.authViewModel.isLoading
                          ? null
                          : _submitPasswordChange,
                      child: const Text('Đổi mật khẩu & đăng nhập lại'),
                    ),
                  ],
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
