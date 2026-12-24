import 'package:flutter/material.dart';

import '../../models/auth_user.dart';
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
  @override
  void initState() {
    super.initState();
    widget.authViewModel.loadAccounts();
  }

  void _openProvisionDialog() {
    showDialog(
      context: context,
      builder: (_) => _CreateAccountDialog(authViewModel: widget.authViewModel),
    );
  }

  @override
  Widget build(BuildContext context) {
    final vm = widget.authViewModel;
    return ListenableBuilder(
      listenable: vm,
      builder: (context, _) => PageBox(
        maxWidth: 1120,
        title: 'QUẢN TRỊ TÀI KHOẢN (ADMIN)',
        trailing: FilledButton.icon(
          onPressed: _openProvisionDialog,
          icon: const Icon(Icons.person_add),
          label: const Text('Cấp tài khoản'),
          style: FilledButton.styleFrom(backgroundColor: QnuColors.crimson),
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
            _buildAccountList(vm),
          ],
        ),
      ),
    );
  }

  Widget _buildAccountList(AuthViewModel vm) =>
      switch ((vm.isLoading, vm.accounts.isEmpty)) {
        (true, _) => const Center(
          child: Padding(
            padding: EdgeInsets.all(40),
            child: CircularProgressIndicator(),
          ),
        ),
        (false, true) => const Text('Chưa có tài khoản nào.'),
        (false, false) => Column(
          children: [for (final acc in vm.accounts) _buildAccountCard(acc, vm)],
        ),
      };

  Widget _buildAccountCard(AccountItem acc, AuthViewModel vm) {
    final isActive = acc.trangThai == 'HOAT_DONG';
    return Card(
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
            FilledButton(
              style: FilledButton.styleFrom(
                backgroundColor: isActive ? QnuColors.crimson : QnuColors.navy,
              ),
              onPressed: () => vm.toggleAccountStatus(acc),
              child: Text(isActive ? 'Khóa' : 'Mở'),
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
    return AlertDialog(
      title: const Text('Cấp tài khoản mới (sinh MK tạm)'),
      content: SizedBox(
        width: 420,
        child: Form(
          key: _formKey,
          child: SingleChildScrollView(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                ..._buildFields(),
                if (widget.authViewModel.error != null) ...[
                  const SizedBox(height: 8),
                  Text(
                    widget.authViewModel.error!,
                    style: const TextStyle(
                      color: QnuColors.crimson,
                      fontSize: 12.5,
                    ),
                  ),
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
        FilledButton(
          style: FilledButton.styleFrom(backgroundColor: QnuColors.navy),
          onPressed: _submit,
          child: const Text('Cấp tài khoản'),
        ),
      ],
    );
  }

  List<Widget> _buildFields() => [
    TextFormField(
      controller: _userCtrl,
      decoration: const InputDecoration(
        labelText: 'Tên đăng nhập *',
        border: OutlineInputBorder(),
      ),
      validator: (v) => (v == null || v.trim().isEmpty) ? 'Bắt buộc' : null,
    ),
    const SizedBox(height: 8),
    TextFormField(
      controller: _nameCtrl,
      decoration: const InputDecoration(
        labelText: 'Họ và tên *',
        border: OutlineInputBorder(),
      ),
      validator: (v) => (v == null || v.trim().isEmpty) ? 'Bắt buộc' : null,
    ),
    const SizedBox(height: 8),
    TextFormField(
      controller: _emailCtrl,
      decoration: const InputDecoration(
        labelText: 'Email trường',
        border: OutlineInputBorder(),
      ),
    ),
    const SizedBox(height: 8),
    TextFormField(
      controller: _idCtrl,
      decoration: const InputDecoration(
        labelText: 'Mã định danh (GV/SV/QL)',
        border: OutlineInputBorder(),
      ),
    ),
    const SizedBox(height: 8),
    DropdownButtonFormField<String>(
      initialValue: _role,
      decoration: const InputDecoration(
        labelText: 'Vai trò',
        border: OutlineInputBorder(),
      ),
      items: const [
        DropdownMenuItem(value: 'GIANG_VIEN', child: Text('GIANG_VIEN')),
        DropdownMenuItem(
          value: 'QUAN_LY',
          child: Text('QUAN_LY (Toàn trường)'),
        ),
        DropdownMenuItem(value: 'SINH_VIEN', child: Text('SINH_VIEN')),
        DropdownMenuItem(value: 'ADMIN', child: Text('ADMIN (Quản trị IT)')),
      ],
      onChanged: (v) => setState(() {
        _role = v ?? 'GIANG_VIEN';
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
        decoration: const InputDecoration(
          labelText: 'Mã Khoa trực thuộc (VD: CNTT, TOAN, KTKT...)',
          border: OutlineInputBorder(),
        ),
        onChanged: (v) => _maKhoa = v.trim().toUpperCase(),
      ),
    ],
  ];
}
