import 'package:flutter/material.dart';

import '../../models/hoat_dong.dart';
import '../layout/qnu_theme.dart';

String taskDate(String value) {
  final date = DateTime.tryParse(value);
  if (date == null) return '';
  return '${date.day.toString().padLeft(2, '0')}/${date.month.toString().padLeft(2, '0')}/${date.year}';
}

class TaskProgressCard extends StatefulWidget {
  final CongViec task;
  final bool saving;
  final VoidCallback? onClaim;
  final Future<void> Function(int)? onSave;

  const TaskProgressCard({
    super.key,
    required this.task,
    required this.saving,
    this.onClaim,
    this.onSave,
  });

  @override
  State<TaskProgressCard> createState() => _TaskProgressCardState();
}

class _TaskProgressCardState extends State<TaskProgressCard> {
  final _focus = FocusNode();
  int? _preview;

  @override
  void dispose() {
    _focus.dispose();
    super.dispose();
  }

  Future<void> _commit(double value) async {
    if (widget.saving) return;
    final save = widget.onSave;
    if (save != null && !widget.task.completed) {
      await save(value.round());
    }
    if (mounted) setState(() => _preview = null);
  }

  @override
  Widget build(BuildContext context) {
    final task = widget.task;
    final done = task.completed;
    final editable = widget.onSave != null && !done;
    final percent = done ? 100 : _preview ?? task.tienDoPhanTram.clamp(0, 100);
    final status = done
        ? 'HOAN_THANH'
        : _preview == null
        ? task.cotTrangThai
        : CongViec.statusForProgress(percent);
    final (label, color) = switch (status) {
      'HOAN_THANH' => ('Hoàn thành', const Color(0xFF0D6141)),
      'CHO_DUYET' => ('Chờ duyệt', const Color(0xFF895000)),
      'DANG_LAM' => ('Đang làm', QnuColors.navy),
      _ => ('Cần làm', QnuColors.slate),
    };
    final due = taskDate(task.hanHoanThanh);
    final assignee = task.tenSvPhuTrach.isEmpty
        ? task.maSvPhuTrach
        : task.tenSvPhuTrach;
    return AnimatedOpacity(
      duration: const Duration(milliseconds: 180),
      opacity: done ? .68 : 1,
      child: Card(
        elevation: 0,
        margin: EdgeInsets.zero,
        child: Padding(
          padding: const EdgeInsets.fromLTRB(18, 14, 18, 8),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            spacing: 6,
            children: [
              Row(
                spacing: 16,
                children: [
                  Expanded(child: Text(task.tieuDe, style: QnuText.h2)),
                  DecoratedBox(
                    decoration: BoxDecoration(
                      color: color.withValues(alpha: .09),
                      borderRadius: BorderRadius.circular(6),
                    ),
                    child: Padding(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 10,
                        vertical: 5,
                      ),
                      child: Row(
                        spacing: 5,
                        children: [
                          if (done)
                            Icon(
                              Icons.lock_outline,
                              size: 15,
                              color: color,
                              semanticLabel: 'Đã khóa',
                            ),
                          Text(
                            label,
                            style: QnuText.bold.copyWith(
                              fontSize: 12,
                              color: color,
                            ),
                          ),
                        ],
                      ),
                    ),
                  ),
                ],
              ),
              if (task.moTa.isNotEmpty) Text(task.moTa, style: QnuText.small),
              Wrap(
                spacing: 20,
                runSpacing: 6,
                crossAxisAlignment: WrapCrossAlignment.center,
                children: [
                  _detail(
                    editable ? Icons.person : Icons.person_outline,
                    task.unassigned
                        ? 'Chưa phân công'
                        : editable
                        ? '$assignee (Bạn)'
                        : assignee,
                  ),
                  if (due.isNotEmpty)
                    _detail(Icons.event_outlined, 'Hạn nhiệm vụ $due'),
                  if (widget.onClaim != null && !done)
                    OutlinedButton.icon(
                      icon: const Icon(
                        Icons.person_add_alt_1_outlined,
                        size: 18,
                      ),
                      label: Text(
                        widget.saving ? 'Đang nhận…' : 'Nhận nhiệm vụ',
                      ),
                      onPressed: widget.saving ? null : widget.onClaim,
                    ),
                ],
              ),
              Row(
                spacing: 12,
                children: [
                  Expanded(
                    child: Semantics(
                      label: 'Tiến độ ${task.tieuDe}',
                      child: SliderTheme(
                        data: SliderTheme.of(context).copyWith(
                          trackHeight: 6,
                          activeTrackColor: color,
                          inactiveTrackColor: QnuColors.border,
                          disabledActiveTrackColor: color,
                          disabledInactiveTrackColor: QnuColors.border,
                          disabledThumbColor: color,
                          thumbColor: color,
                          activeTickMarkColor: Colors.transparent,
                          inactiveTickMarkColor: Colors.transparent,
                          disabledActiveTickMarkColor: Colors.transparent,
                          disabledInactiveTickMarkColor: Colors.transparent,
                        ),
                        child: Slider(
                          focusNode: _focus,
                          value: percent.toDouble(),
                          max: 100,
                          divisions: 100,
                          label: '$percent%',
                          semanticFormatterCallback: (v) => '${v.round()}%',
                          onChangeStart: editable
                              ? (_) => _focus.requestFocus()
                              : null,
                          onChanged: editable
                              ? (v) {
                                  if (!widget.saving) {
                                    setState(() => _preview = v.round());
                                  }
                                }
                              : null,
                          onChangeEnd: editable ? _commit : null,
                        ),
                      ),
                    ),
                  ),
                  if (widget.saving)
                    const SizedBox.square(
                      dimension: 16,
                      child: CircularProgressIndicator(
                        strokeWidth: 2,
                        semanticsLabel: 'Đang lưu',
                      ),
                    ),
                  SizedBox(
                    width: 48,
                    child: Text(
                      '$percent%',
                      textAlign: TextAlign.end,
                      style: QnuText.h2.copyWith(color: color),
                    ),
                  ),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }

  Widget _detail(IconData icon, String text) => Row(
    mainAxisSize: MainAxisSize.min,
    spacing: 6,
    children: [
      Icon(icon, size: 16, color: QnuColors.slate),
      Flexible(child: Text(text, style: QnuText.small)),
    ],
  );
}
