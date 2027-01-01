import 'package:flutter/material.dart';

import '../../viewmodels/lecturer_evaluation_view_model.dart';
import '../layout/qnu_theme.dart';
import '../widgets/common_widgets.dart';

String _gradeLabel(String type) =>
    type == 'DE_CUONG' ? 'Đề cương' : 'Nghiệm thu';

class DiemView extends StatefulWidget {
  final LecturerEvaluationViewModel viewModel;

  const DiemView({super.key, required this.viewModel});

  @override
  State<DiemView> createState() => _DiemViewState();
}

class _DiemViewState extends State<DiemView> {
  String _filter = '';

  Future<void> _grade(GradingAssignment item) async {
    final saved = await showDialog<bool>(
      context: context,
      barrierDismissible: false,
      builder: (_) => _GradeDialog(item: item, viewModel: widget.viewModel),
    );
    if (!mounted || saved != true) return;
    setState(() => _filter = '');
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(
        content: Text(
          'Đã lưu điểm ${item.topic.maDeTai}. Xem lại trong Tra cứu.',
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final vm = widget.viewModel;
    return DefaultTabController(
      length: 2,
      child: PageBox(
        maxWidth: 1120,
        title: 'ĐIỂM ĐỀ TÀI',
        trailing: IconButton(
          tooltip: 'Tải lại điểm',
          onPressed: vm.loading ? null : () => vm.refresh(includeScores: true),
          icon: const Icon(Icons.refresh),
        ),
        child: Column(
          spacing: 16,
          children: [
            const TabBar(
              tabs: [
                Tab(text: 'Chấm điểm'),
                Tab(text: 'Tra cứu'),
              ],
            ),
            if (vm.loading)
              const LinearProgressIndicator()
            else if (vm.error != null)
              MessageBanner(error: vm.error)
            else
              SizedBox(
                height: (MediaQuery.sizeOf(context).height - 340).clamp(
                  380.0,
                  680.0,
                ),
                child: TabBarView(children: [_pending(vm), _history(vm)]),
              ),
          ],
        ),
      ),
    );
  }

  Widget _pending(LecturerEvaluationViewModel vm) {
    final items = vm.pending;
    if (items.isEmpty) {
      return const Center(child: Text('Không có đề tài cần chấm điểm.'));
    }
    return ListView.separated(
      itemCount: items.length,
      separatorBuilder: (_, _) => const Divider(height: 1),
      itemBuilder: (context, index) {
        final item = items[index];
        return _gradeRow(
          title: '${item.topic.maDeTai} — ${item.topic.tenDeTai}',
          detail: '${_gradeLabel(item.gradeType)}  •  ${item.council}',
          status: item.topic.trangThai,
          action: FilledButton.icon(
            onPressed: () => _grade(item),
            icon: const Icon(Icons.edit_outlined, size: 17),
            label: const Text('Nhập điểm'),
          ),
        );
      },
    );
  }

  Widget _history(LecturerEvaluationViewModel vm) {
    if (vm.scores.isEmpty) {
      return const Center(child: Text('Bạn chưa chấm điểm đề tài nào.'));
    }
    String title(String code) {
      final name = vm.topics[code]?.tenDeTai ?? '';
      return name.isEmpty ? code : '$code — $name';
    }

    final options = {
      '': 'Tất cả đề tài đã chấm',
      for (final score in vm.scores) score.maDeTai: title(score.maDeTai),
    };
    final selected = options.containsKey(_filter) ? _filter : '';
    final scores = vm.scores
        .where((s) => selected.isEmpty || s.maDeTai == selected)
        .toList();
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      spacing: 12,
      children: [
        Padding(
          padding: const EdgeInsets.only(top: 8),
          child: SizedBox(
            width: 520,
            child: QnuDropdown<String>(
              labelText: 'Tra cứu theo đề tài',
              value: selected,
              items: options,
              onChanged: (v) => setState(() => _filter = v),
            ),
          ),
        ),
        Expanded(
          child: ListView.separated(
            key: ValueKey(selected),
            itemCount: scores.length,
            separatorBuilder: (_, _) => const Divider(height: 1),
            itemBuilder: (context, index) {
              final score = scores[index];
              return _gradeRow(
                title: title(score.maDeTai),
                detail: _gradeLabel(score.loaiDiem),
                comment: score.nhanXet,
                action: Text(
                  '${score.diemSo} / 10',
                  style: QnuText.h2.copyWith(fontSize: 18),
                ),
              );
            },
          ),
        ),
      ],
    );
  }

  Widget _gradeRow({
    required String title,
    required String detail,
    required Widget action,
    String? status,
    String comment = '',
  }) => ColoredBox(
    color: Colors.white,
    child: Padding(
      padding: const EdgeInsets.all(16),
      child: LayoutBuilder(
        builder: (context, constraints) {
          final info = Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            spacing: 5,
            children: [
              Text(title, style: QnuText.h2),
              Wrap(
                spacing: 10,
                runSpacing: 4,
                crossAxisAlignment: WrapCrossAlignment.center,
                children: [
                  Text(detail, style: QnuText.muted),
                  if (status != null) statusBadge(status),
                ],
              ),
              if (comment.isNotEmpty) Text(comment),
            ],
          );
          if (constraints.maxWidth < 480) {
            return Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              spacing: 10,
              children: [info, action],
            );
          }
          return Row(
            spacing: 16,
            children: [
              Expanded(child: info),
              action,
            ],
          );
        },
      ),
    ),
  );
}

class _GradeDialog extends StatefulWidget {
  final GradingAssignment item;
  final LecturerEvaluationViewModel viewModel;

  const _GradeDialog({required this.item, required this.viewModel});

  @override
  State<_GradeDialog> createState() => _GradeDialogState();
}

class _GradeDialogState extends State<_GradeDialog> {
  String _score = '';
  String _comment = '';
  String? _error;
  bool _saving = false;

  Future<void> _save() async {
    if (_saving) return;
    final value = double.tryParse(_score.trim().replaceAll(',', '.'));
    if (value == null || !value.isFinite || value < 0 || value > 10) {
      setState(() => _error = 'Nhập điểm từ 0 đến 10.');
      return;
    }
    setState(() {
      _saving = true;
      _error = null;
    });
    try {
      await widget.viewModel.submit(widget.item, value, _comment.trim());
      if (mounted) Navigator.pop(context, true);
    } catch (e) {
      if (!mounted) return;
      setState(() {
        _saving = false;
        _error = e.toString();
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    final item = widget.item;
    return PopScope(
      canPop: !_saving,
      child: AlertDialog(
        scrollable: true,
        title: Text('Chấm điểm · ${_gradeLabel(item.gradeType)}'),
        content: SizedBox(
          width: 480,
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            spacing: 16,
            children: [
              Text(
                '${item.topic.maDeTai} — ${item.topic.tenDeTai}',
                style: QnuText.h2,
              ),
              TextField(
                autofocus: true,
                enabled: !_saving,
                keyboardType: const TextInputType.numberWithOptions(
                  decimal: true,
                ),
                decoration: const InputDecoration(
                  labelText: 'Điểm',
                  suffixText: '/ 10',
                ),
                onChanged: (value) => _score = value,
              ),
              TextField(
                enabled: !_saving,
                maxLines: 3,
                decoration: const InputDecoration(
                  labelText: 'Nhận xét',
                  alignLabelWithHint: true,
                ),
                onChanged: (value) => _comment = value,
              ),
              MessageBanner(error: _error),
            ],
          ),
        ),
        actions: [
          TextButton(
            onPressed: _saving ? null : () => Navigator.pop(context),
            child: const Text('Hủy'),
          ),
          FilledButton(
            onPressed: _saving ? null : _save,
            child: const Text('Lưu điểm'),
          ),
        ],
      ),
    );
  }
}
