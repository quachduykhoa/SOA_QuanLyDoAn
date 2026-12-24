import 'dart:convert';

import 'package:flutter/material.dart';

import '../../models/auth_user.dart';
import '../../viewmodels/auth_view_model.dart';
import '../layout/qnu_theme.dart';
import '../widgets/common_widgets.dart';

Future<void> showTotpDialog(BuildContext context, AuthViewModel vm) {
  return showDialog<void>(
    context: context,
    builder: (_) => _TotpDialog(vm: vm),
  );
}

class _TotpDialog extends StatefulWidget {
  final AuthViewModel vm;

  const _TotpDialog({required this.vm});

  @override
  State<_TotpDialog> createState() => _TotpDialogState();
}

class _TotpDialogState extends State<_TotpDialog> {
  final _codeCtrl = TextEditingController();
  final _pwdCtrl = TextEditingController();
  TotpSetupData? _setup;
  bool _loading = false;
  String? _error;
  String? _success;

  @override
  void dispose() {
    _codeCtrl.dispose();
    _pwdCtrl.dispose();
    super.dispose();
  }

  Future<void> _generateQr() async {
    setState(() {
      _loading = true;
      _error = null;
      _success = null;
    });
    try {
      final data = await widget.vm.setup2fa();
      if (mounted) setState(() => _setup = data);
    } catch (e) {
      if (mounted) setState(() => _error = e.toString());
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _enable() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      await widget.vm.enable2fa(_codeCtrl.text);
      if (mounted) {
        _codeCtrl.clear();
        setState(() {
          _setup = null;
          _success = 'Đã bật bảo mật 2 lớp (Authenticator) thành công.';
        });
      }
    } catch (e) {
      if (mounted) setState(() => _error = e.toString());
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _disable() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      await widget.vm.disable2fa(_pwdCtrl.text, _codeCtrl.text);
      if (mounted) {
        _codeCtrl.clear();
        _pwdCtrl.clear();
        setState(() => _success = 'Đã tắt bảo mật 2 lớp.');
      }
    } catch (e) {
      if (mounted) setState(() => _error = e.toString());
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final enabled = widget.vm.currentUser?.totpEnabled == true;
    return AlertDialog(
      title: const Text('Bảo mật 2 lớp (Google / Microsoft Authenticator)'),
      content: SizedBox(
        width: 420,
        child: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              MessageBanner(error: _error, success: _success),
              if (enabled) _buildDisableSection() else _buildEnableSection(),
            ],
          ),
        ),
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.pop(context),
          child: const Text('Đóng'),
        ),
      ],
    );
  }

  Widget _buildEnableSection() {
    if (_setup == null) {
      return Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          const Text(
            'Khi bật 2FA, mỗi lần đăng nhập bạn cần nhập thêm mã 6 số đổi mỗi 30 giây từ app Google / Microsoft Authenticator trên điện thoại.',
            style: TextStyle(fontSize: 13),
          ),
          const SizedBox(height: 14),
          FilledButton.icon(
            onPressed: _loading ? null : _generateQr,
            style: FilledButton.styleFrom(backgroundColor: QnuColors.navy),
            icon: const Icon(Icons.qr_code_2),
            label: const Text('Tạo mã QR liên kết Authenticator'),
          ),
        ],
      );
    }
    final qrBytes = base64Decode(_setup!.qrImageBase64);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        const Text(
          '1. Mở app Google / Microsoft Authenticator và quét mã QR:',
          style: TextStyle(fontSize: 12.5, fontWeight: FontWeight.w600),
        ),
        const SizedBox(height: 10),
        Center(child: Image.memory(qrBytes, width: 190, height: 190)),
        const SizedBox(height: 8),
        SelectableText(
          'Khóa thủ công: ${_setup!.secret}',
          textAlign: TextAlign.center,
          style: const TextStyle(fontSize: 11.5, color: QnuColors.textMuted),
        ),
        const SizedBox(height: 12),
        TextField(
          controller: _codeCtrl,
          keyboardType: TextInputType.number,
          maxLength: 6,
          decoration: const InputDecoration(
            labelText: '2. Nhập mã 6 số hiển thị trên điện thoại',
            border: OutlineInputBorder(),
            isDense: true,
            counterText: '',
          ),
        ),
        const SizedBox(height: 10),
        FilledButton(
          onPressed: _loading ? null : _enable,
          style: FilledButton.styleFrom(backgroundColor: QnuColors.navy),
          child: const Text('Xác nhận bật 2FA'),
        ),
      ],
    );
  }

  Widget _buildDisableSection() {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Container(
          padding: const EdgeInsets.all(10),
          decoration: BoxDecoration(
            color: const Color(0xFFDCFCE7),
            borderRadius: BorderRadius.circular(8),
          ),
          child: const Text(
            'Tài khoản đang được bảo vệ bằng 2FA (Authenticator).',
            style: TextStyle(
              color: Color(0xFF166534),
              fontWeight: FontWeight.w600,
              fontSize: 13,
            ),
          ),
        ),
        const SizedBox(height: 12),
        TextField(
          controller: _pwdCtrl,
          obscureText: true,
          decoration: const InputDecoration(
            labelText: 'Mật khẩu hiện tại',
            border: OutlineInputBorder(),
            isDense: true,
          ),
        ),
        const SizedBox(height: 10),
        TextField(
          controller: _codeCtrl,
          keyboardType: TextInputType.number,
          maxLength: 6,
          decoration: const InputDecoration(
            labelText: 'Mã 6 số từ ứng dụng Authenticator',
            border: OutlineInputBorder(),
            isDense: true,
            counterText: '',
          ),
        ),
        const SizedBox(height: 10),
        OutlinedButton(
          onPressed: _loading ? null : _disable,
          style: OutlinedButton.styleFrom(foregroundColor: QnuColors.crimson),
          child: const Text('Tắt bảo mật 2 lớp'),
        ),
      ],
    );
  }
}
