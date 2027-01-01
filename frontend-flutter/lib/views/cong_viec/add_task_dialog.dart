import 'package:flutter/material.dart';

import '../../models/de_tai.dart';
import '../../viewmodels/nghiep_vu_view_model.dart';
import '../layout/qnu_theme.dart';

class AddTaskDialog extends StatefulWidget {
  final DeTai topic;
  final NghiepVuViewModel viewModel;

  const AddTaskDialog({
    super.key,
    required this.topic,
    required this.viewModel,
  });

  @override
  State<AddTaskDialog> createState() => _AddTaskDialogState();
}

class _AddTaskDialogState extends State<AddTaskDialog> {
  final _form = GlobalKey<FormState>();
  String _title = '';
  String _description = '';
  String? _error;
  bool _saving = false;

  Future<void> _submit() async {
    if (_saving || !_form.currentState!.validate()) return;
    _form.currentState!.save();
    setState(() {
      _saving = true;
      _error = null;
    });
    final ok = await widget.viewModel.taoCongViec(
      widget.topic.maDeTai,
      _title,
      _description,
    );
    if (!mounted) return;
    if (ok) {
      Navigator.pop(context);
      return;
    }
    setState(() {
      _saving = false;
      _error =
          widget.viewModel.error ??
          'Không thể thêm nhiệm vụ. Vui lòng thử lại.';
    });
  }

  @override
  Widget build(BuildContext context) => PopScope(
    canPop: !_saving,
    child: AlertDialog(
      title: const Text('Thêm nhiệm vụ'),
      scrollable: true,
      content: SizedBox(
        width: 460,
        child: Form(
          key: _form,
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            spacing: 16,
            children: [
              Text(
                '${widget.topic.maDeTai} — ${widget.topic.tenDeTai}',
                style: QnuText.h2,
              ),
              TextFormField(
                autofocus: true,
                enabled: !_saving,
                maxLength: 255,
                decoration: const InputDecoration(
                  labelText: 'Tên nhiệm vụ *',
                  hintText: 'Nhập tên nhiệm vụ',
                ),
                validator: (v) => (v ?? '').trim().isEmpty
                    ? 'Vui lòng nhập tên nhiệm vụ.'
                    : null,
                onSaved: (v) => _title = v!.trim(),
                onFieldSubmitted: (_) => _submit(),
              ),
              TextFormField(
                enabled: !_saving,
                minLines: 3,
                maxLines: 6,
                decoration: const InputDecoration(
                  labelText: 'Mô tả (không bắt buộc)',
                  alignLabelWithHint: true,
                ),
                onSaved: (v) => _description = (v ?? '').trim(),
              ),
              if (_error != null)
                Text(
                  _error!,
                  style: const TextStyle(color: QnuColors.academicRed),
                ),
            ],
          ),
        ),
      ),
      actions: [
        TextButton(
          onPressed: _saving ? null : () => Navigator.pop(context),
          child: const Text('Hủy'),
        ),
        FilledButton(
          onPressed: _saving ? null : _submit,
          child: Text(_saving ? 'Đang lưu…' : 'Lưu nhiệm vụ'),
        ),
      ],
    ),
  );
}
