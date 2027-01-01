import 'package:flutter/material.dart';

import '../../models/de_tai.dart';
import '../../models/hoat_dong.dart';
import '../../viewmodels/nghiep_vu_view_model.dart';
import '../layout/qnu_theme.dart';
import 'topic_groups.dart';

class GroupChat extends StatelessWidget {
  final NghiepVuViewModel viewModel;
  final List<DeTai> topics;
  final String selectedCode;
  final String userId;
  final ValueChanged<String> onSelected;
  final VoidCallback onSummarize;
  final VoidCallback? onRefresh;
  final TextEditingController controller;
  final VoidCallback? onSend;

  const GroupChat({
    super.key,
    required this.viewModel,
    required this.topics,
    required this.selectedCode,
    required this.userId,
    required this.onSelected,
    required this.onSummarize,
    this.onRefresh,
    required this.controller,
    required this.onSend,
  });

  @override
  Widget build(BuildContext context) => Card(
    elevation: 0,
    margin: EdgeInsets.zero,
    clipBehavior: Clip.antiAlias,
    child: LayoutBuilder(
      builder: (context, constraints) {
        final compact = constraints.maxWidth < 680;
        final topic = topics.firstWhere((t) => t.maDeTai == selectedCode);
        return Row(
          children: [
            if (!compact) ...[
              SizedBox(
                width: (constraints.maxWidth * .29).clamp(220.0, 320.0),
                child: _groups(onSelected),
              ),
              const VerticalDivider(width: 1, color: QnuColors.border),
            ],
            Expanded(
              child: Column(
                children: [
                  _header(context, topic, compact),
                  Expanded(
                    child: ColoredBox(
                      color: const Color(0xFFEEF2F7),
                      child: viewModel.loadingRoom
                          ? const Center(child: CircularProgressIndicator())
                          : _messages(),
                    ),
                  ),
                  Padding(
                    padding: const EdgeInsets.all(10),
                    child: Row(
                      spacing: 8,
                      children: [
                        Expanded(
                          child: TextField(
                            controller: controller,
                            enabled: !viewModel.loadingRoom,
                            minLines: 1,
                            maxLines: 3,
                            textInputAction: TextInputAction.send,
                            onSubmitted: (_) => onSend?.call(),
                            decoration: InputDecoration(
                              hintText: 'Nhập tin nhắn…',
                              filled: true,
                              fillColor: const Color(0xFFF1F5F9),
                              border: OutlineInputBorder(
                                borderRadius: BorderRadius.circular(22),
                                borderSide: BorderSide.none,
                              ),
                            ),
                          ),
                        ),
                        IconButton.filled(
                          tooltip: 'Gửi',
                          onPressed: viewModel.loadingRoom ? null : onSend,
                          icon: const Icon(Icons.send_rounded, size: 20),
                        ),
                      ],
                    ),
                  ),
                ],
              ),
            ),
          ],
        );
      },
    ),
  );

  Widget _groups(ValueChanged<String> select) => TopicGroups(
    topics: topics,
    selectedCode: selectedCode,
    onSelected: select,
  );

  Widget _header(BuildContext context, DeTai topic, bool compact) {
    final online = viewModel.chatWsConnected;
    final title = '$selectedCode — ${topic.tenDeTai}';
    return Padding(
      padding: EdgeInsets.fromLTRB(compact ? 0 : 16, 10, 8, 10),
      child: Row(
        children: [
          if (compact)
            IconButton(
              tooltip: 'Nhóm đề tài',
              icon: const Icon(Icons.forum_outlined),
              onPressed: () => showModalBottomSheet<void>(
                context: context,
                builder: (sheet) => SafeArea(
                  child: _groups((code) {
                    Navigator.pop(sheet);
                    onSelected(code);
                  }),
                ),
              ),
            ),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              spacing: 4,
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
                Row(
                  spacing: 6,
                  children: [
                    Icon(
                      Icons.circle,
                      size: 8,
                      color: online ? Colors.green : QnuColors.textMuted,
                    ),
                    Expanded(
                      child: Text(
                        online ? 'Đã kết nối' : 'Tải thủ công',
                        style: QnuText.muted,
                      ),
                    ),
                  ],
                ),
              ],
            ),
          ),
          if (compact)
            PopupMenuButton<VoidCallback>(
              tooltip: 'Tùy chọn nhóm',
              onSelected: (action) => action(),
              itemBuilder: (_) => [
                for (final (label, icon, action) in _actions)
                  PopupMenuItem(
                    value: action,
                    child: Row(
                      spacing: 10,
                      children: [Icon(icon), Text(label)],
                    ),
                  ),
              ],
            )
          else
            for (final (label, icon, action) in _actions)
              IconButton(tooltip: label, icon: Icon(icon), onPressed: action),
        ],
      ),
    );
  }

  List<(String, IconData, VoidCallback)> get _actions => [
    ('AI Tóm tắt', Icons.auto_awesome_outlined, onSummarize),
    ('Đã đọc', Icons.done_all, () => viewModel.danhDauDaDocChat(selectedCode)),
    (
      'Tải lại tin nhắn',
      Icons.refresh,
      onRefresh ?? () => viewModel.loadCongViecVaChat(selectedCode),
    ),
  ];

  Widget _messages() {
    final messages = viewModel.chatMessages;
    if (messages.isEmpty) {
      return const Center(child: Text('Nhóm chưa có tin nhắn.'));
    }
    return ListView.builder(
      key: ValueKey(selectedCode),
      reverse: true,
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 12),
      itemCount: messages.length,
      itemBuilder: (_, i) => _bubble(messages[messages.length - 1 - i]),
    );
  }

  Widget _bubble(TinNhan message) {
    final mine = userId.isNotEmpty && message.maNguoiGui == userId;
    final time = message.thoiGian.length >= 16
        ? message.thoiGian.substring(0, 16).replaceFirst('T', ' ')
        : message.thoiGian;
    final sender = mine ? 'Bạn' : message.tenNguoiGui;
    const radius = Radius.circular(16);
    const corner = Radius.circular(4);
    return Align(
      alignment: mine ? Alignment.centerRight : Alignment.centerLeft,
      child: FractionallySizedBox(
        widthFactor: .82,
        child: Column(
          crossAxisAlignment: mine
              ? CrossAxisAlignment.end
              : CrossAxisAlignment.start,
          spacing: 4,
          children: [
            Text(
              [sender, time].where((s) => s.isNotEmpty).join('  ·  '),
              style: QnuText.small,
            ),
            Container(
              margin: const EdgeInsets.only(bottom: 12),
              padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
              decoration: BoxDecoration(
                color: mine ? const Color(0xFF8CC8FF) : Colors.white,
                borderRadius: BorderRadius.only(
                  topLeft: radius,
                  topRight: radius,
                  bottomLeft: mine ? radius : corner,
                  bottomRight: mine ? corner : radius,
                ),
              ),
              child: SelectableText(
                message.noiDung,
                style: const TextStyle(
                  color: Colors.black,
                  fontSize: 14,
                  height: 1.4,
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}
