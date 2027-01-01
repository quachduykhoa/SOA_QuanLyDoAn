import 'package:flutter/material.dart';

import '../../models/auth_user.dart';
import '../../models/de_tai.dart';
import '../../viewmodels/nghiep_vu_view_model.dart';
import '../layout/qnu_theme.dart';
import 'add_task_dialog.dart';
import 'task_progress_card.dart';
import 'topic_groups.dart';

class DesktopTaskBoard extends StatelessWidget {
  final NghiepVuViewModel viewModel;
  final List<DeTai> topics;
  final String selectedCode;
  final AuthUser user;
  final ValueChanged<String> onSelected;
  final VoidCallback onRefresh;
  final Future<Map<String, String>> deadlines;

  const DesktopTaskBoard({
    super.key,
    required this.viewModel,
    required this.topics,
    required this.selectedCode,
    required this.user,
    required this.onSelected,
    required this.onRefresh,
    required this.deadlines,
  });

  @override
  Widget build(BuildContext context) {
    final topic = topics.firstWhere((topic) => topic.maDeTai == selectedCode);
    final tasks = viewModel.congViecList;
    final student = user.isStudent && user.maDinhDanh.isNotEmpty;
    return Card(
      margin: EdgeInsets.zero,
      clipBehavior: Clip.antiAlias,
      elevation: 0,
      child: LayoutBuilder(
        builder: (context, constraints) => Row(
          children: [
            SizedBox(
              width: (constraints.maxWidth * .29).clamp(220.0, 320.0),
              child: TopicGroups(
                topics: topics,
                selectedCode: selectedCode,
                onSelected: onSelected,
                icon: Icons.assignment_outlined,
              ),
            ),
            const VerticalDivider(width: 1, color: QnuColors.border),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  _header(context, topic),
                  const Divider(height: 1, color: QnuColors.border),
                  Expanded(
                    child: ColoredBox(
                      color: const Color(0xFFEEF2F7),
                      child: viewModel.loadingRoom
                          ? const Center(child: CircularProgressIndicator())
                          : tasks.isEmpty
                          ? const Center(child: Text('Nhóm chưa có nhiệm vụ.'))
                          : ListView.separated(
                              key: ValueKey(selectedCode),
                              primary: false,
                              padding: const EdgeInsets.all(16),
                              itemCount: tasks.length,
                              separatorBuilder: (_, _) =>
                                  const SizedBox(height: 12),
                              itemBuilder: (_, i) {
                                final task = tasks[i];
                                return TaskProgressCard(
                                  key: ValueKey(task.id),
                                  task: task,
                                  saving: viewModel.savingTask(task.id),
                                  onClaim:
                                      student &&
                                          task.unassigned &&
                                          !task.completed
                                      ? () => viewModel.nhanNhiemVu(
                                          selectedCode,
                                          task.id,
                                          user,
                                        )
                                      : null,
                                  onSave:
                                      student &&
                                          task.assignedTo(user.maDinhDanh)
                                      ? (percent) => viewModel.capNhatTienDo(
                                          selectedCode,
                                          task.id,
                                          user,
                                          percent,
                                        )
                                      : null,
                                );
                              },
                            ),
                    ),
                  ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _header(BuildContext context, DeTai topic) {
    final title = '${topic.maDeTai} — ${topic.tenDeTai}';
    final tasks = viewModel.congViecList;
    final completed = tasks.where((t) => t.completed).length;
    final busy = viewModel.loadingRoom || viewModel.savingTasks;
    return Padding(
      padding: const EdgeInsets.all(16),
      child: Row(
        spacing: 12,
        children: [
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              spacing: 8,
              children: [
                Tooltip(
                  message: title,
                  child: Text(
                    title,
                    maxLines: 2,
                    overflow: TextOverflow.ellipsis,
                    style: QnuText.h2,
                  ),
                ),
                Wrap(
                  spacing: 16,
                  runSpacing: 6,
                  crossAxisAlignment: WrapCrossAlignment.center,
                  children: [
                    FutureBuilder<Map<String, String>>(
                      future: deadlines,
                      builder: (_, snapshot) {
                        if (topic.maDot?.isNotEmpty != true) {
                          return const SizedBox.shrink();
                        }
                        final due = taskDate(snapshot.data?[topic.maDot] ?? '');
                        if (snapshot.hasError) {
                          return const Text(
                            'Không tải được hạn nộp báo cáo.',
                            style: QnuText.muted,
                          );
                        }
                        if (due.isEmpty) return const SizedBox.shrink();
                        return Row(
                          mainAxisSize: MainAxisSize.min,
                          spacing: 6,
                          children: [
                            const Icon(
                              Icons.event_outlined,
                              color: QnuColors.navy,
                              size: 17,
                            ),
                            Flexible(
                              child: Text(
                                'Hạn nộp báo cáo $due',
                                style: QnuText.bold,
                              ),
                            ),
                          ],
                        );
                      },
                    ),
                    if (tasks.isNotEmpty)
                      Text(
                        '$completed/${tasks.length} nhiệm vụ hoàn thành',
                        style: QnuText.muted,
                      ),
                  ],
                ),
              ],
            ),
          ),
          IconButton(
            tooltip: 'Tải lại nhiệm vụ',
            onPressed: busy ? null : onRefresh,
            icon: const Icon(Icons.refresh),
          ),
          FilledButton.icon(
            onPressed: busy
                ? null
                : () => showDialog<void>(
                    context: context,
                    barrierDismissible: false,
                    builder: (_) =>
                        AddTaskDialog(topic: topic, viewModel: viewModel),
                  ),
            icon: const Icon(Icons.add),
            label: const Text('Thêm việc'),
          ),
        ],
      ),
    );
  }
}
