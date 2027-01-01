import 'package:flutter/material.dart';

import '../../data/web_file_helper.dart';
import '../../viewmodels/auth_view_model.dart';
import '../layout/qnu_theme.dart';
import '../widgets/common_widgets.dart';

class TaiKhoanView extends StatefulWidget {
  final AuthViewModel authViewModel;

  const TaiKhoanView({super.key, required this.authViewModel});

  @override
  State<TaiKhoanView> createState() => _TaiKhoanViewState();
}

class _TaiKhoanViewState extends State<TaiKhoanView> {
  static const _grafanaUrl = String.fromEnvironment(
    'GRAFANA_URL',
    defaultValue:
        'https://grafana-nckh.socialdemo.dev/d/qnu-nckh-soa-overview/qnu-nckh-12-soa-microservices-overview',
  );

  @override
  void initState() {
    super.initState();
    widget.authViewModel.loadAccounts();
  }

  @override
  Widget build(BuildContext context) {
    final vm = widget.authViewModel;
    return ListenableBuilder(
      listenable: vm,
      builder: (context, _) => PageBox(
        maxWidth: 1120,
        title: 'QUẢN TRỊ TÀI KHOẢN',
        trailing: Wrap(
          spacing: 8,
          runSpacing: 8,
          children: [
            OutlinedButton.icon(
              onPressed: () => openExternalUrl(_grafanaUrl),
              icon: const Icon(Icons.monitor_heart_outlined, size: 18),
              label: const Text('Giám sát hệ thống'),
            ),
            FilledButton.icon(
              onPressed: () => showDialog(
                context: context,
                builder: (_) => _CreateAccountDialog(authViewModel: vm),
              ),
              icon: const Icon(Icons.person_add),
              label: const Text('Cấp tài khoản'),
              style: FilledButton.styleFrom(backgroundColor: QnuColors.crimson),
            ),
          ],
        ),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            MessageBanner(
              error: vm.error,
              success: vm.tempPasswordBanner != null
                  ? '🔑 ${vm.tempPasswordBanner!}'
                  : null,
              selectableSuccess: true,
            ),
            if (vm.isLoading)
              const Center(
                child: Padding(
                  padding: EdgeInsets.all(40),
                  child: CircularProgressIndicator(),
                ),
              )
            else if (vm.accounts.isEmpty)
              const Text('Chưa có tài khoản nào.')
            else
              for (final acc in vm.accounts)
                Card(
                  margin: const EdgeInsets.only(bottom: 8),
                  child: ListTile(
                    title: Text(
                      '${acc.tenDangNhap} — ${acc.hoTen} (${acc.vaiTro})',
                      style: const TextStyle(fontWeight: FontWeight.w700),
                    ),
                    subtitle: Text(
                      '${acc.email} • Khoa: ${acc.maKhoa ?? "Toàn trường"}'
                      '${acc.mustChangePassword ? " • 🔒 Chờ đổi MK lần đầu" : ""}',
                    ),
                    trailing: Wrap(
                      spacing: 6,
                      children: [
                        OutlinedButton(
                          onPressed: () => vm.resetTempPassword(acc),
                          child: const Text('Reset MK'),
                        ),
                        if (acc.tenDangNhap.toLowerCase() !=
                            vm.currentUser?.tenDangNhap.toLowerCase())
                          FilledButton(
                            style: FilledButton.styleFrom(
                              backgroundColor: acc.trangThai == 'HOAT_DONG'
                                  ? QnuColors.crimson
                                  : QnuColors.navy,
                            ),
                            onPressed: () => vm.toggleAccountStatus(acc),
                            child: Text(
                              acc.trangThai == 'HOAT_DONG' ? 'Khóa' : 'Mở',
                            ),
                          ),
                      ],
                    ),
                  ),
                ),
          ],
        ),
      ),
    );
  }
}

class _CreateAccountDialog extends StatefulWidget {
  final AuthViewModel authViewModel;

  const _CreateAccountDialog({required this.authViewModel});

  @override
  State<_CreateAccountDialog> createState() => _CreateAccountDialogState();
}

class _CreateAccountDialogState extends State<_CreateAccountDialog> {
  final _formKey = GlobalKey<FormState>();
  final _userCtrl = TextEditingController();
  final _nameCtrl = TextEditingController();
  final _emailCtrl = TextEditingController();
  final _idCtrl = TextEditingController();
  String _role = 'GIANG_VIEN';
  String _maKhoa = 'CNTT';

  @override
  void dispose() {
    _userCtrl.dispose();
    _nameCtrl.dispose();
    _emailCtrl.dispose();
    _idCtrl.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    if (!(_formKey.currentState?.validate() ?? false)) return;
    final ok = await widget.authViewModel.provisionAccount({
      'tenDangNhap': _userCtrl.text.trim(),
      'hoTen': _nameCtrl.text.trim(),
      'email': _emailCtrl.text.trim(),
      'maDinhDanh': _idCtrl.text.trim(),
      'vaiTro': _role,
      'maKhoa': _maKhoa,
    });
    if (!mounted) return;
    if (ok) {
      Navigator.pop(context);
    } else {
      setState(() {});
    }
  }

  @override
  Widget build(BuildContext context) {
    String? req(String? v) =>
        (v == null || v.trim().isEmpty) ? 'Bắt buộc' : null;
    return AlertDialog(
      title: const Text('Cấp tài khoản mới'),
      content: SizedBox(
        width: 420,
        child: Form(
          key: _formKey,
          child: SingleChildScrollView(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                TextFormField(
                  controller: _userCtrl,
                  decoration: const InputDecoration(
                    labelText: 'Tên đăng nhập *',
                  ),
                  validator: req,
                ),
                const SizedBox(height: 8),
                TextFormField(
                  controller: _nameCtrl,
                  decoration: const InputDecoration(labelText: 'Họ và tên *'),
                  validator: req,
                ),
                const SizedBox(height: 8),
                TextFormField(
                  controller: _emailCtrl,
                  decoration: const InputDecoration(labelText: 'Email trường'),
                ),
                const SizedBox(height: 8),
                TextFormField(
                  controller: _idCtrl,
                  decoration: const InputDecoration(labelText: 'Mã định danh'),
                ),
                const SizedBox(height: 8),
                QnuDropdown<String>(
                  value: _role,
                  labelText: 'Vai trò',
                  items: const {
                    'GIANG_VIEN': 'Giảng viên',
                    'QUAN_LY': 'Quản lý',
                    'SINH_VIEN': 'Sinh viên',
                    'ADMIN': 'Quản trị viên',
                  },
                  onChanged: (v) => setState(() {
                    _role = v;
                    if (_role == 'ADMIN' || _role == 'QUAN_LY') {
                      _maKhoa = '';
                    } else if (_maKhoa.isEmpty) {
                      _maKhoa = 'CNTT';
                    }
                  }),
                ),
                if (_role == 'GIANG_VIEN' || _role == 'SINH_VIEN') ...[
                  const SizedBox(height: 8),
                  TextFormField(
                    initialValue: _maKhoa,
                    decoration: const InputDecoration(labelText: 'Mã Khoa'),
                    onChanged: (v) => _maKhoa = v.trim().toUpperCase(),
                  ),
                ],
                if (widget.authViewModel.error != null) ...[
                  const SizedBox(height: 8),
                  MessageBanner(error: widget.authViewModel.error),
                ],
              ],
            ),
          ),
        ),
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.pop(context),
          child: const Text('Hủy'),
        ),
        FilledButton(onPressed: _submit, child: const Text('Cấp tài khoản')),
      ],
    );
  }
}
