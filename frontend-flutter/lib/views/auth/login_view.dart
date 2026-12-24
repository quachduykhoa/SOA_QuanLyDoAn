import 'package:flutter/material.dart';

import '../../viewmodels/auth_view_model.dart';
import '../layout/qnu_theme.dart';
import '../widgets/common_widgets.dart';

class LoginView extends StatefulWidget {
  final AuthViewModel authViewModel;
  final VoidCallback onSuccess;

  const LoginView({
    super.key,
    required this.authViewModel,
    required this.onSuccess,
  });

  @override
  State<LoginView> createState() => _LoginViewState();
}

class _LoginViewState extends State<LoginView>
    with SingleTickerProviderStateMixin {
  late final TabController _tabController;
  final _loginFormKey = GlobalKey<FormState>();
  final _regFormKey = GlobalKey<FormState>();

  final _userCtrl = TextEditingController();
  final _passCtrl = TextEditingController();
  final _totpCtrl = TextEditingController();
  final _regUserCtrl = TextEditingController();
  final _regPassCtrl = TextEditingController();
  final _regNameCtrl = TextEditingController();
  final _regEmailCtrl = TextEditingController();
  final _regMaSvCtrl = TextEditingController();

  @override
  void initState() {
    super.initState();
    _tabController = TabController(length: 2, vsync: this);
  }

  @override
  void dispose() {
    _tabController.dispose();
    _userCtrl.dispose();
    _passCtrl.dispose();
    _totpCtrl.dispose();
    _regUserCtrl.dispose();
    _regPassCtrl.dispose();
    _regNameCtrl.dispose();
    _regEmailCtrl.dispose();
    _regMaSvCtrl.dispose();
    super.dispose();
  }

  Future<void> _submitLogin() async {
    if (!(_loginFormKey.currentState?.validate() ?? false)) return;
    final ok = await widget.authViewModel.login(_userCtrl.text, _passCtrl.text);
    if (ok && mounted) widget.onSuccess();
  }

  Future<void> _submit2fa() async {
    final code = _totpCtrl.text.trim();
    if (code.length != 6) return;
    final ok = await widget.authViewModel.verify2fa(code);
    if (ok && mounted) {
      _totpCtrl.clear();
      widget.onSuccess();
    }
  }

  Future<void> _submitRegister() async {
    if (!(_regFormKey.currentState?.validate() ?? false)) return;
    final ok = await widget.authViewModel.register(
      username: _regUserCtrl.text,
      password: _regPassCtrl.text,
      hoTen: _regNameCtrl.text,
      email: _regEmailCtrl.text,
      maSv: _regMaSvCtrl.text,
    );
    if (ok && mounted) widget.onSuccess();
  }

  void _fillDemo(String user) {
    _userCtrl.text = user;
    _passCtrl.text = '123456';
  }

  @override
  Widget build(BuildContext context) {
    return Center(
      child: SingleChildScrollView(
        padding: const EdgeInsets.all(20),
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 460),
          child: Card(
            elevation: 3,
            shape: RoundedRectangleBorder(
              borderRadius: BorderRadius.circular(12),
            ),
            child: Padding(
              padding: const EdgeInsets.all(24),
              child: ListenableBuilder(
                listenable: widget.authViewModel,
                builder: (context, _) => _buildCardBody(widget.authViewModel),
              ),
            ),
          ),
        ),
      ),
    );
  }

  Widget _buildCardBody(AuthViewModel vm) {
    return Column(
      mainAxisSize: MainAxisSize.min,
      children: [
        Image.asset('assets/images/logo_qnu.png', height: 56),
        const SizedBox(height: 10),
        const Text(
          'CỔNG ĐĂNG NHẬP NCKH — ĐH QUY NHƠN',
          style: TextStyle(
            fontWeight: FontWeight.bold,
            color: QnuColors.navyDark,
            fontSize: 15,
          ),
        ),
        const SizedBox(height: 12),
        if (vm.isWaiting2fa)
          _build2faStep(vm)
        else ...[
          TabBar(
            controller: _tabController,
            labelColor: QnuColors.navy,
            indicatorColor: QnuColors.navy,
            tabs: const [
              Tab(text: 'Đăng nhập'),
              Tab(text: 'Đăng ký SV'),
            ],
          ),
          const SizedBox(height: 12),
          MessageBanner(error: vm.error),
          SizedBox(
            height: 360,
            child: TabBarView(
              controller: _tabController,
              children: [_buildLoginForm(vm), _buildRegisterForm(vm)],
            ),
          ),
        ],
      ],
    );
  }

  Widget _build2faStep(AuthViewModel vm) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        MessageBanner(error: vm.error),
        Text(
          'Xác thực 2 lớp cho tài khoản "${vm.pendingMfaUsername ?? ''}"',
          textAlign: TextAlign.center,
          style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 13.5),
        ),
        const SizedBox(height: 6),
        const Text(
          'Mở ứng dụng Google / Microsoft Authenticator trên điện thoại và nhập mã 6 số.',
          textAlign: TextAlign.center,
          style: TextStyle(fontSize: 12, color: QnuColors.textMuted),
        ),
        const SizedBox(height: 14),
        TextField(
          controller: _totpCtrl,
          keyboardType: TextInputType.number,
          maxLength: 6,
          textAlign: TextAlign.center,
          style: const TextStyle(
            fontSize: 22,
            letterSpacing: 6,
            fontWeight: FontWeight.bold,
          ),
          decoration: const InputDecoration(
            labelText: 'Mã 6 số (2FA)',
            border: OutlineInputBorder(),
            counterText: '',
          ),
          onSubmitted: (_) => _submit2fa(),
        ),
        const SizedBox(height: 14),
        FilledButton(
          onPressed: vm.isLoading ? null : _submit2fa,
          style: FilledButton.styleFrom(
            backgroundColor: QnuColors.navy,
            padding: const EdgeInsets.symmetric(vertical: 14),
          ),
          child: const Text('XÁC NHẬN MÃ 2FA'),
        ),
        const SizedBox(height: 8),
        TextButton(
          onPressed: () {
            _totpCtrl.clear();
            vm.cancel2fa();
          },
          child: const Text('← Quay lại đăng nhập'),
        ),
      ],
    );
  }

  Widget _buildLoginForm(AuthViewModel vm) {
    return Form(
      key: _loginFormKey,
      child: SingleChildScrollView(
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            TextFormField(
              controller: _userCtrl,
              decoration: const InputDecoration(
                labelText: 'Tên đăng nhập',
                border: OutlineInputBorder(),
                prefixIcon: Icon(Icons.person_outline),
              ),
              validator: (v) => (v == null || v.trim().isEmpty)
                  ? 'Vui lòng nhập tên đăng nhập'
                  : null,
            ),
            const SizedBox(height: 12),
            TextFormField(
              controller: _passCtrl,
              obscureText: true,
              decoration: const InputDecoration(
                labelText: 'Mật khẩu',
                border: OutlineInputBorder(),
                prefixIcon: Icon(Icons.lock_outline),
              ),
              validator: (v) =>
                  (v == null || v.isEmpty) ? 'Vui lòng nhập mật khẩu' : null,
              onFieldSubmitted: (_) => _submitLogin(),
            ),
            const SizedBox(height: 16),
            FilledButton(
              onPressed: vm.isLoading ? null : _submitLogin,
              style: FilledButton.styleFrom(
                backgroundColor: QnuColors.navy,
                padding: const EdgeInsets.symmetric(vertical: 14),
              ),
              child: vm.isLoading
                  ? const SizedBox(
                      height: 18,
                      width: 18,
                      child: CircularProgressIndicator(
                        strokeWidth: 2,
                        color: Colors.white,
                      ),
                    )
                  : const Text('ĐĂNG NHẬP'),
            ),
            const SizedBox(height: 16),
            _buildDemoChips(),
          ],
        ),
      ),
    );
  }

  Widget _buildDemoChips() {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        const Text(
          'Tài khoản demo chấm bài (mật khẩu: 123456):',
          style: TextStyle(fontSize: 12, color: QnuColors.textMuted),
        ),
        const SizedBox(height: 6),
        Wrap(
          spacing: 6,
          runSpacing: 6,
          children: [
            for (final acc in const ['admin', 'quanly', 'gv_hung', 'sv_loc'])
              ActionChip(
                label: Text(acc, style: const TextStyle(fontSize: 12)),
                onPressed: () => _fillDemo(acc),
              ),
          ],
        ),
      ],
    );
  }

  Widget _buildRegisterForm(AuthViewModel vm) {
    return Form(
      key: _regFormKey,
      child: SingleChildScrollView(
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            _regField(
              _regUserCtrl,
              'Tên đăng nhập *',
              (v) => (v == null || v.trim().isEmpty) ? 'Bắt buộc' : null,
            ),
            _regField(
              _regPassCtrl,
              'Mật khẩu (≥ 8 ký tự, chữ + số) *',
              (v) => (v == null || v.length < 8)
                  ? 'Tối thiểu 8 ký tự gồm chữ và số'
                  : null,
              obscure: true,
            ),
            _regField(
              _regNameCtrl,
              'Họ và tên *',
              (v) => (v == null || v.trim().isEmpty) ? 'Bắt buộc' : null,
            ),
            _regField(
              _regEmailCtrl,
              'Email (@st.qnu.edu.vn) *',
              (v) =>
                  (v == null || !v.contains('@')) ? 'Email không hợp lệ' : null,
            ),
            _regField(
              _regMaSvCtrl,
              'Mã sinh viên *',
              (v) => (v == null || v.trim().isEmpty) ? 'Bắt buộc' : null,
            ),
            const SizedBox(height: 4),
            FilledButton(
              onPressed: vm.isLoading ? null : _submitRegister,
              style: FilledButton.styleFrom(backgroundColor: QnuColors.crimson),
              child: const Text('ĐĂNG KÝ TÀI KHOẢN SINH VIÊN'),
            ),
          ],
        ),
      ),
    );
  }

  Widget _regField(
    TextEditingController ctrl,
    String label,
    String? Function(String?) validator, {
    bool obscure = false,
  }) {
    return Padding(
      padding: const EdgeInsets.only(bottom: 8),
      child: TextFormField(
        controller: ctrl,
        obscureText: obscure,
        decoration: InputDecoration(
          labelText: label,
          border: const OutlineInputBorder(),
          isDense: true,
        ),
        validator: validator,
      ),
    );
  }
}
