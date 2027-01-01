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

  @override
  Widget build(BuildContext context) {
    final vm = widget.authViewModel;
    return Center(
      child: SingleChildScrollView(
        padding: const EdgeInsets.all(20),
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 460),
          child: Card(
            elevation: 3,
            child: Padding(
              padding: const EdgeInsets.all(24),
              child: ListenableBuilder(
                listenable: vm,
                builder: (context, _) => Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    Image.asset('assets/images/logo_qnu.png', height: 56),
                    const SizedBox(height: 10),
                    const Text(
                      'CỔNG ĐĂNG NHẬP NCKH — ĐH QUY NHƠN',
                      style: QnuText.h2,
                    ),
                    const SizedBox(height: 12),
                    if (vm.isWaiting2fa)
                      _build2faStep(vm)
                    else if (isDesktopLayout(context)) ...[
                      const SizedBox(height: 12),
                      MessageBanner(error: vm.error),
                      _buildLoginForm(vm),
                    ] else ...[
                      TabBar(
                        controller: _tabController,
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
                          children: [
                            _buildLoginForm(vm),
                            _buildRegisterForm(vm),
                          ],
                        ),
                      ),
                    ],
                  ],
                ),
              ),
            ),
          ),
        ),
      ),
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
          style: QnuText.bold,
        ),
        const SizedBox(height: 6),
        const Text(
          'Nhập mã 6 số từ ứng dụng Authenticator.',
          textAlign: TextAlign.center,
          style: QnuText.muted,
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
            labelText: 'Mã 6 số',
            counterText: '',
          ),
          onSubmitted: (_) => _submit2fa(),
        ),
        const SizedBox(height: 14),
        FilledButton(
          onPressed: vm.isLoading ? null : _submit2fa,
          style: FilledButton.styleFrom(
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
            Align(
              alignment: Alignment.centerRight,
              child: TextButton(
                onPressed: () => showDialog(
                  context: context,
                  builder: (_) => _ForgotPasswordDialog(
                    authViewModel: widget.authViewModel,
                  ),
                ),
                child: const Text('Quên mật khẩu?'),
              ),
            ),
            const SizedBox(height: 8),
            const Text(
              'Tài khoản demo chấm bài (mật khẩu: 123456):',
              style: QnuText.muted,
            ),
            const SizedBox(height: 6),
            Wrap(
              spacing: 6,
              runSpacing: 6,
              children: [
                for (final acc in const ['admin', 'quanly', 'gv_hung', 'sv001'])
                  ActionChip(
                    label: Text(acc, style: const TextStyle(fontSize: 12)),
                    onPressed: () {
                      _userCtrl.text = acc;
                      _passCtrl.text = '123456';
                    },
                  ),
              ],
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildRegisterForm(AuthViewModel vm) {
    String? requiredField(String? v) =>
        (v == null || v.trim().isEmpty) ? 'Bắt buộc' : null;
    return Form(
      key: _regFormKey,
      child: SingleChildScrollView(
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          spacing: 8,
          children: [
            TextFormField(
              controller: _regUserCtrl,
              decoration: const InputDecoration(labelText: 'Tên đăng nhập *'),
              validator: requiredField,
            ),
            TextFormField(
              controller: _regPassCtrl,
              obscureText: true,
              decoration: const InputDecoration(labelText: 'Mật khẩu *'),
              validator: (v) => (v == null || v.length < 8)
                  ? 'Tối thiểu 8 ký tự gồm chữ và số'
                  : null,
            ),
            TextFormField(
              controller: _regNameCtrl,
              decoration: const InputDecoration(labelText: 'Họ và tên *'),
              validator: requiredField,
            ),
            TextFormField(
              controller: _regEmailCtrl,
              decoration: const InputDecoration(labelText: 'Email sinh viên *'),
              validator: (v) =>
                  (v == null || !v.contains('@')) ? 'Email không hợp lệ' : null,
            ),
            TextFormField(
              controller: _regMaSvCtrl,
              decoration: const InputDecoration(labelText: 'Mã sinh viên *'),
              validator: requiredField,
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
}

class _ForgotPasswordDialog extends StatefulWidget {
  final AuthViewModel authViewModel;

  const _ForgotPasswordDialog({required this.authViewModel});

  @override
  State<_ForgotPasswordDialog> createState() => _ForgotPasswordDialogState();
}

class _ForgotPasswordDialogState extends State<_ForgotPasswordDialog> {
  final _idCtrl = TextEditingController();
  final _otpCtrl = TextEditingController();
  final _newPassCtrl = TextEditingController();
  bool _otpSent = false;
  bool _busy = false;
  String? _err;
  String? _info;

  @override
  void dispose() {
    _idCtrl.dispose();
    _otpCtrl.dispose();
    _newPassCtrl.dispose();
    super.dispose();
  }

  Future<void> _sendOtp() async {
    if (_idCtrl.text.trim().isEmpty) {
      setState(() => _err = 'Vui lòng nhập email hoặc tên đăng nhập.');
      return;
    }
    setState(() {
      _busy = true;
      _err = null;
      _info = null;
    });
    try {
      final msg = await widget.authViewModel.quenMatKhau(_idCtrl.text);
      if (mounted) {
        setState(() {
          _otpSent = true;
          _info = msg;
        });
      }
    } catch (e) {
      if (mounted) setState(() => _err = e.toString());
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _resetPassword() async {
    if (_otpCtrl.text.trim().isEmpty || _newPassCtrl.text.isEmpty) {
      setState(() => _err = 'Vui lòng nhập đủ mã OTP và mật khẩu mới.');
      return;
    }
    setState(() {
      _busy = true;
      _err = null;
    });
    try {
      await widget.authViewModel.datLaiMatKhau(
        _idCtrl.text,
        _otpCtrl.text,
        _newPassCtrl.text,
      );
      if (!mounted) return;
      Navigator.pop(context);
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
          content: Text('Đặt lại mật khẩu thành công! Bạn có thể đăng nhập.'),
        ),
      );
    } catch (e) {
      if (mounted) setState(() => _err = e.toString());
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    return AlertDialog(
      title: const Text('Quên mật khẩu (OTP qua Email)'),
      content: SizedBox(
        width: 420,
        child: Column(
          mainAxisSize: MainAxisSize.min,
          spacing: 10,
          children: [
            MessageBanner(error: _err, success: _info),
            TextField(
              controller: _idCtrl,
              enabled: !_otpSent && !_busy,
              decoration: const InputDecoration(
                labelText: 'Email hoặc Tên đăng nhập *',
              ),
            ),
            if (_otpSent) ...[
              TextField(
                controller: _otpCtrl,
                keyboardType: TextInputType.number,
                maxLength: 6,
                decoration: const InputDecoration(
                  labelText: 'Mã OTP 6 số *',
                  counterText: '',
                ),
              ),
              TextField(
                controller: _newPassCtrl,
                obscureText: true,
                decoration: const InputDecoration(
                  labelText: 'Mật khẩu mới (>= 8 ký tự, gồm chữ & số) *',
                ),
              ),
            ],
          ],
        ),
      ),
      actions: [
        TextButton(
          onPressed: _busy ? null : () => Navigator.pop(context),
          child: const Text('Đóng'),
        ),
        FilledButton(
          onPressed: _busy ? null : (_otpSent ? _resetPassword : _sendOtp),
          child: Text(_otpSent ? 'Đặt lại mật khẩu' : 'Gửi mã OTP'),
        ),
      ],
    );
  }
}
