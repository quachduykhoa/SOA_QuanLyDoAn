import 'package:flutter/material.dart';

import '../../models/hoat_dong.dart';
import '../layout/qnu_theme.dart';

class LecturerTaskTable extends StatelessWidget {
  final List<CongViec> tasks;

  const LecturerTaskTable({super.key, required this.tasks});

  @override
  Widget build(BuildContext context) => LayoutBuilder(
    builder: (context, constraints) {
      final compact = constraints.maxWidth < 720;
      return Card(
        margin: EdgeInsets.zero,
        elevation: 0,
        clipBehavior: Clip.antiAlias,
        child: Column(
          children: [
            Container(
              padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 12),
              color: const Color(0xFFEBF1FA),
              child: DefaultTextStyle.merge(
                style: QnuText.bold,
                child: compact
                    ? const Row(children: [Text('Nhiệm vụ của nhóm')])
                    : _columns(
                        const Text('Nhiệm vụ'),
                        const Text('Phụ trách'),
                        const Text('Tiến độ'),
                        const Text('Trạng thái'),
                      ),
              ),
            ),
            Expanded(
              child: tasks.isEmpty
                  ? const Center(child: Text('Nhóm chưa có nhiệm vụ.'))
                  : ListView.separated(
                      itemCount: tasks.length,
                      separatorBuilder: (_, _) =>
                          const Divider(height: 1, color: QnuColors.border),
                      itemBuilder: (context, i) => _row(tasks[i], compact),
                    ),
            ),
          ],
        ),
      );
    },
  );

  Widget _columns(Widget title, Widget owner, Widget progress, Widget status) =>
      Row(
        spacing: 20,
        children: [
          Expanded(flex: 5, child: title),
          Expanded(flex: 3, child: owner),
          Expanded(flex: 3, child: progress),
          SizedBox(
            width: 128,
            child: Align(alignment: Alignment.centerLeft, child: status),
          ),
        ],
      );

  Widget _row(CongViec task, bool compact) {
    final (label, color) = switch (task.cotTrangThai) {
      'CAN_LAM' => ('Cần làm', QnuColors.slate),
      'DANG_LAM' => ('Đang làm', QnuColors.navy),
      'CHO_DUYET' => ('Chờ duyệt', const Color(0xFF925200)),
      'HOAN_THANH' => ('Hoàn thành', const Color(0xFF14704B)),
      _ => (task.cotTrangThai, QnuColors.slate),
    };
    final title = Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      spacing: 4,
      children: [
        Text(task.tieuDe, style: const TextStyle(fontWeight: FontWeight.w600)),
        if (task.moTa.isNotEmpty) Text(task.moTa, style: QnuText.muted),
      ],
    );
    final assigned = task.tenSvPhuTrach.isNotEmpty;
    final owner = Text(
      assigned ? task.tenSvPhuTrach : 'Chưa phân công',
      style: assigned ? const TextStyle(fontSize: 13) : QnuText.muted,
    );
    final percent = task.tienDoPhanTram.clamp(0, 100);
    final progress = Row(
      spacing: 8,
      children: [
        Expanded(
          child: LinearProgressIndicator(
            value: percent / 100,
            borderRadius: BorderRadius.circular(4),
            minHeight: 6,
            backgroundColor: QnuColors.border,
            color: color,
          ),
        ),
        SizedBox(
          width: 40,
          child: Text(
            '$percent%',
            textAlign: TextAlign.end,
            style: QnuText.small,
          ),
        ),
      ],
    );
    final status = DecoratedBox(
      decoration: BoxDecoration(
        color: color.withValues(alpha: 0.09),
        borderRadius: BorderRadius.circular(6),
      ),
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 5),
        child: Text(
          label,
          style: QnuText.bold.copyWith(color: color, fontSize: 12),
        ),
      ),
    );
    return Padding(
      padding: const EdgeInsets.all(16),
      child: compact
          ? Column(
              spacing: 10,
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                title,
                Row(
                  spacing: 8,
                  children: [
                    Expanded(child: owner),
                    status,
                  ],
                ),
                progress,
              ],
            )
          : _columns(title, owner, progress, status),
    );
  }
}
