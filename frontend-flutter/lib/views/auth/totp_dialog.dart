import 'dart:convert';
import 'dart:typed_data';

import 'package:flutter/material.dart';

import '../../models/auth_user.dart';
import '../../viewmodels/auth_view_model.dart';
import '../layout/qnu_theme.dart';
import '../widgets/common_widgets.dart';

Future<void> showTotpDialog(BuildContext context, AuthViewModel vm) =>
    showDialog<void>(
      context: context,
      builder: (_) => _TotpDialog(vm: vm),
    );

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
  Uint8List? _qrBytes;
  bool _loading = false;
  String? _error;
  String? _success;

  @override
  void dispose() {
    _codeCtrl.dispose();
    _pwdCtrl.dispose();
    super.dispose();
  }

  Future<void> _runBusy(Future<void> Function() task) async {
    setState(() {
      _loading = true;
      _error = null;
      _success = null;
    });
    try {
      await task();
    } catch (e) {
      if (mounted) setState(() => _error = e.toString());
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _generateQr() => _runBusy(() async {
    final data = await widget.vm.setup2fa();
    Uint8List? bytes;
    try {
      final raw = data.qrImageBase64.contains(',')
          ? data.qrImageBase64.split(',').last
          : data.qrImageBase64;
      bytes = base64Decode(raw);
    } catch (_) {
      bytes = null;
    }
    if (mounted) {
      setState(() {
        _setup = data;
        _qrBytes = bytes;
      });
    }
  });

  Future<void> _enable() => _runBusy(() async {
    await widget.vm.enable2fa(_codeCtrl.text);
    if (!mounted) return;
    _codeCtrl.clear();
    setState(() {
      _setup = null;
      _qrBytes = null;
      _success = 'Đã bật bảo mật 2 lớp.';
    });
  });

  Future<void> _disable() => _runBusy(() async {
    await widget.vm.disable2fa(_pwdCtrl.text, _codeCtrl.text);
    if (!mounted) return;
    _codeCtrl.clear();
    _pwdCtrl.clear();
    setState(() => _success = 'Đã tắt bảo mật 2 lớp.');
  });

  @override
  Widget build(BuildContext context) {
    final enabled = widget.vm.currentUser?.totpEnabled == true;
    return AlertDialog(
      title: const Text('Bảo mật 2 lớp'),
      content: SizedBox(
        width: 420,
        child: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              MessageBanner(error: _error, success: _success),
              if (enabled) ...[
                if (_success == null)
                  const MessageBanner(success: 'Đang bật 2FA.'),
                const SizedBox(height: 6),
                const Text('Xác nhận để tắt:', style: QnuText.bold),
                const SizedBox(height: 8),
                TextField(
                  controller: _pwdCtrl,
                  obscureText: true,
                  decoration: const InputDecoration(
                    labelText: 'Mật khẩu hiện tại',
                  ),
                ),
                const SizedBox(height: 10),
                TextField(
                  controller: _codeCtrl,
                  keyboardType: TextInputType.number,
                  maxLength: 6,
                  decoration: const InputDecoration(
                    labelText: 'Mã 6 số',
                    counterText: '',
                  ),
                ),
                const SizedBox(height: 10),
                OutlinedButton(
                  onPressed: _loading ? null : _disable,
                  style: OutlinedButton.styleFrom(
                    foregroundColor: QnuColors.crimson,
                  ),
                  child: const Text('Tắt 2FA'),
                ),
              ] else if (_setup == null) ...[
                const Text(
                  'Quét mã QR bằng ứng dụng Authenticator để thêm lớp bảo vệ khi đăng nhập.',
                  style: TextStyle(fontSize: 13),
                ),
                const SizedBox(height: 14),
                FilledButton.icon(
                  onPressed: _loading ? null : _generateQr,
                  icon: const Icon(Icons.qr_code_2),
                  label: const Text('Tạo mã QR'),
                ),
              ] else ...[
                const Text('1. Quét mã QR:', style: QnuText.bold),
                const SizedBox(height: 10),
                if (_qrBytes != null)
                  Center(
                    child: Image.memory(_qrBytes!, width: 190, height: 190),
                  )
                else
                  const Text(
                    'Không thể hiển thị mã QR. Vui lòng nhập khóa thủ công bên dưới.',
                    textAlign: TextAlign.center,
                    style: QnuText.muted,
                  ),
                const SizedBox(height: 8),
                SelectableText(
                  'Khóa thủ công: ${_setup!.secret}',
                  textAlign: TextAlign.center,
                  style: QnuText.muted,
                ),
                const SizedBox(height: 12),
                TextField(
                  controller: _codeCtrl,
                  keyboardType: TextInputType.number,
                  maxLength: 6,
                  decoration: const InputDecoration(
                    labelText: '2. Mã 6 số xác nhận',
                    counterText: '',
                  ),
                ),
                const SizedBox(height: 10),
                FilledButton(
                  onPressed: _loading ? null : _enable,
                  child: const Text('Bật 2FA'),
                ),
              ],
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
}
