import 'package:flutter/material.dart';

import '../../models/auth_user.dart';
import '../../models/de_tai.dart';
import '../../viewmodels/de_tai_view_model.dart';
import '../../viewmodels/nghiep_vu_view_model.dart';
import '../layout/qnu_theme.dart';
import '../widgets/common_widgets.dart';
import 'desktop_task_board.dart';
import 'group_chat.dart';
import 'lecturer_task_table.dart';

class CongViecChatView extends StatefulWidget {
  final NghiepVuViewModel viewModel;
  final DeTaiViewModel deTaiViewModel;
  final AuthUser user;

  const CongViecChatView({
    super.key,
    required this.viewModel,
    required this.deTaiViewModel,
    required this.user,
  });

  @override
  State<CongViecChatView> createState() => _CongViecChatViewState();
}

class _CongViecChatViewState extends State<CongViecChatView> {
  static const _kanbanColumns = {
    'CAN_LAM',
    'DANG_LAM',
    'CHO_DUYET',
    'HOAN_THANH',
  };

  final _taskTitleCtrl = TextEditingController();
  final _chatCtrl = TextEditingController();
  List<DeTai>? _topics;
  Future<Map<String, String>>? _deadlines;
  String? _topicError;
  bool _adding = false;
  bool _sending = false;
  String _selectedMaDeTai = '';
  bool? _desktop;
  int _topicsRequest = 0;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    final desktop = isDesktopLayout(context);
    if (_desktop == desktop) return;
    _desktop = desktop;
    _topics = null;
    Future.microtask(_initUserTopics);
  }

  Future<void> _initUserTopics() async {
    if (!mounted) return;
    final request = ++_topicsRequest;
    setState(() => _topicError = null);
    try {
      final all = await widget.deTaiViewModel.fetchMyTopics();
      if (!mounted || request != _topicsRequest) return;
      final topics = _desktop == true
          ? await widget.viewModel.topicsAwaitingDefense(all)
          : all;
      if (!mounted || request != _topicsRequest) return;
      final next = topics.any((topic) => topic.maDeTai == _selectedMaDeTai)
          ? _selectedMaDeTai
          : topics.firstOrNull?.maDeTai ?? '';
      setState(() {
        _topics = topics;
        _deadlines = null;
      });
      if (next.isEmpty) {
        _selectedMaDeTai = '';
        _taskTitleCtrl.clear();
        _chatCtrl.clear();
        widget.viewModel.disconnectChatWs();
      } else if (next == _selectedMaDeTai) {
        widget.viewModel.loadCongViecVaChat(next);
      } else {
        _selectTopic(next);
      }
    } catch (e) {
      if (!mounted || request != _topicsRequest) return;
      widget.viewModel.disconnectChatWs();
      setState(() {
        _topics = null;
        _topicError = e.toString();
      });
    }
  }

  @override
  void dispose() {
    widget.viewModel.disconnectChatWs();
    _taskTitleCtrl.dispose();
    _chatCtrl.dispose();
    super.dispose();
  }

  void _selectTopic(String code) {
    if (code == _selectedMaDeTai) return;
    _taskTitleCtrl.clear();
    _chatCtrl.clear();
    setState(() => _selectedMaDeTai = code);
    widget.viewModel.loadCongViecVaChat(code);
  }

  Future<void> _addTask() async {
    final title = _taskTitleCtrl.text.trim();
    final maDeTai = _selectedMaDeTai;
    if (_adding ||
        title.isEmpty ||
        maDeTai.isEmpty ||
        widget.viewModel.loadingRoom) {
      return;
    }
    setState(() => _adding = true);
    final ok = await widget.viewModel.taoCongViec(maDeTai, title, '');
    if (!mounted) return;
    setState(() => _adding = false);
    if (ok &&
        maDeTai == _selectedMaDeTai &&
        title == _taskTitleCtrl.text.trim()) {
      _taskTitleCtrl.clear();
    }
  }

  Future<void> _sendChat() async {
    final text = _chatCtrl.text.trim();
    final maDeTai = _selectedMaDeTai;
    if (_sending ||
        text.isEmpty ||
        maDeTai.isEmpty ||
        widget.viewModel.loadingRoom) {
      return;
    }
    setState(() => _sending = true);
    final ok = await widget.viewModel.guiTinNhan(maDeTai, text);
    if (!mounted) return;
    setState(() => _sending = false);
    if (ok && maDeTai == _selectedMaDeTai && text == _chatCtrl.text.trim()) {
      _chatCtrl.clear();
    }
  }

  Future<void> _summarizeChat() async {
    final maDeTai = _selectedMaDeTai;
    if (maDeTai.isEmpty) return;
    final res = await widget.viewModel.tomTatChatAi(maDeTai);
    if (!mounted || res == null) return;
    final source = '${res['nguonXuLy'] ?? 'AI'}';
    final count = res['soTinChuaDoc'] ?? 0;
    final content = '${res['noiDungTomTat'] ?? ''}';
    showDialog(
      context: context,
      builder: (ctx) => AlertDialog(
        title: Text('Tóm tắt AI — $maDeTai ($count tin)'),
        content: SizedBox(
          width: 520,
          child: SingleChildScrollView(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text('Nguồn xử lý: $source', style: QnuText.muted),
                const SizedBox(height: 10),
                SelectableText(content, style: const TextStyle(height: 1.5)),
              ],
            ),
          ),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(ctx),
            child: const Text('Đóng'),
          ),
        ],
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final vm = widget.viewModel;
    final lecturer = widget.user.isLecturer;
    final desktop = isDesktopLayout(context);
    final topics = _topics;
    if (topics == null) {
      return PageBox(
        title: 'TIẾN ĐỘ & CHAT',
        child: _topicError == null
            ? const LinearProgressIndicator()
            : Column(
                children: [
                  MessageBanner(error: _topicError),
                  TextButton(
                    onPressed: _initUserTopics,
                    child: const Text('Thử lại'),
                  ),
                ],
              ),
      );
    }

    return DefaultTabController(
      length: 2,
      child: ListenableBuilder(
        listenable: vm,
        builder: (context, _) {
          return PageBox(
            maxWidth: 1120,
            title: desktop || lecturer
                ? 'TIẾN ĐỘ & CHAT NHÓM ĐỀ TÀI'
                : 'TIẾN ĐỘ KANBAN & CHAT NHÓM ĐỀ TÀI',
            titleSize: 18,
            trailing: !desktop && !lecturer && topics.isNotEmpty
                ? QnuSearchDropdown(
                    width: 420,
                    value: _selectedMaDeTai,
                    labelText: 'Chọn hoặc tìm đề tài',
                    items: {
                      for (final t in topics)
                        t.maDeTai: '${t.maDeTai} — ${t.tenDeTai}',
                    },
                    onSelected: _selectTopic,
                  )
                : null,
            child: topics.isEmpty
                ? Card(
                    child: Padding(
                      padding: const EdgeInsets.all(24),
                      child: Column(
                        spacing: 10,
                        children: [
                          Text(
                            desktop
                                ? 'Không có đề tài cần theo dõi. Đề tài đã có điểm bảo vệ được ẩn khỏi Tiến độ & Chat.'
                                : 'Bạn chưa có đề tài NCKH nào ở trạng thái đã duyệt để mở bảng Kanban & Chat nhóm.',
                          ),
                          if (desktop)
                            TextButton.icon(
                              onPressed: _initUserTopics,
                              icon: const Icon(Icons.refresh),
                              label: const Text('Tải lại đề tài'),
                            ),
                        ],
                      ),
                    ),
                  )
                : Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      const TabBar(
                        tabs: [
                          Tab(text: 'Bảng công việc'),
                          Tab(text: 'Chat nhóm đề tài'),
                        ],
                      ),
                      const SizedBox(height: 10),
                      MessageBanner(error: vm.error, success: vm.successMsg),
                      SizedBox(
                        height: desktop || lecturer
                            ? (MediaQuery.sizeOf(context).height - 320).clamp(
                                460.0,
                                720.0,
                              )
                            : 500,
                        child: !desktop && !lecturer && vm.loadingRoom
                            ? const Center(child: CircularProgressIndicator())
                            : TabBarView(
                                children: [
                                  if (desktop)
                                    DesktopTaskBoard(
                                      viewModel: vm,
                                      topics: topics,
                                      selectedCode: _selectedMaDeTai,
                                      user: widget.user,
                                      onSelected: _selectTopic,
                                      onRefresh: _initUserTopics,
                                      deadlines: _deadlines ??= widget
                                          .deTaiViewModel
                                          .fetchReportDeadlines(),
                                    )
                                  else
                                    _buildKanban(vm),
                                  if (desktop || lecturer)
                                    GroupChat(
                                      viewModel: vm,
                                      topics: topics,
                                      selectedCode: _selectedMaDeTai,
                                      userId: widget.user.maDinhDanh,
                                      onSelected: _selectTopic,
                                      onRefresh: desktop
                                          ? _initUserTopics
                                          : null,
                                      onSummarize: _summarizeChat,
                                      controller: _chatCtrl,
                                      onSend: _sending ? null : _sendChat,
                                    )
                                  else
                                    _buildChat(vm),
                                ],
                              ),
                      ),
                    ],
                  ),
          );
        },
      ),
    );
  }

  Widget _buildKanban(NghiepVuViewModel vm) {
    final lecturer = widget.user.isLecturer;
    return Column(
      children: [
        if (lecturer)
          Padding(
            padding: const EdgeInsets.symmetric(vertical: 12),
            child: QnuDropdown<String>(
              value: _selectedMaDeTai,
              labelText: 'Đề tài hướng dẫn',
              items: {
                for (final t in _topics!)
                  t.maDeTai: '${t.maDeTai} — ${t.tenDeTai}',
              },
              onChanged: _selectTopic,
            ),
          ),
        Row(
          children: [
            Expanded(
              child: TextField(
                controller: _taskTitleCtrl,
                enabled: !vm.loadingRoom,
                decoration: const InputDecoration(
                  hintText: 'Thêm đầu việc mới cho nhóm...',
                ),
                onSubmitted: (_) => _addTask(),
              ),
            ),
            const SizedBox(width: 8),
            FilledButton.icon(
              onPressed: _adding || vm.loadingRoom ? null : _addTask,
              icon: const Icon(Icons.add),
              label: const Text('Thêm việc'),
              style: FilledButton.styleFrom(backgroundColor: QnuColors.crimson),
            ),
          ],
        ),
        const SizedBox(height: 10),
        if (lecturer)
          Expanded(
            child: vm.loadingRoom
                ? const Center(child: CircularProgressIndicator())
                : LecturerTaskTable(tasks: vm.congViecList),
          )
        else
          Expanded(
            child: vm.congViecList.isEmpty
                ? const Center(
                    child: Text('Chưa có công việc nào trong bảng Kanban.'),
                  )
                : ListView.builder(
                    itemCount: vm.congViecList.length,
                    itemBuilder: (_, i) {
                      final cv = vm.congViecList[i];
                      return Card(
                        child: ListTile(
                          title: Text(
                            cv.tieuDe,
                            style: const TextStyle(fontWeight: FontWeight.w600),
                          ),
                          subtitle: Text(
                            'Phụ trách: ${cv.tenSvPhuTrach} • Tiến độ: ${cv.tienDoPhanTram}%',
                          ),
                          trailing: DropdownButton<String>(
                            value: _kanbanColumns.contains(cv.cotTrangThai)
                                ? cv.cotTrangThai
                                : 'CAN_LAM',
                            items: const [
                              DropdownMenuItem(
                                value: 'CAN_LAM',
                                child: Text('Cần làm'),
                              ),
                              DropdownMenuItem(
                                value: 'DANG_LAM',
                                child: Text('Đang làm'),
                              ),
                              DropdownMenuItem(
                                value: 'CHO_DUYET',
                                child: Text('Chờ duyệt'),
                              ),
                              DropdownMenuItem(
                                value: 'HOAN_THANH',
                                child: Text('Hoàn thành'),
                              ),
                            ],
                            onChanged: (next) {
                              if (next != null) {
                                vm.diChuyenCongViec(
                                  _selectedMaDeTai,
                                  cv.id,
                                  next,
                                );
                              }
                            },
                          ),
                        ),
                      );
                    },
                  ),
          ),
      ],
    );
  }

  Widget _buildChat(NghiepVuViewModel vm) {
    final online = vm.chatWsConnected;
    return Column(
      children: [
        Padding(
          padding: const EdgeInsets.only(bottom: 6),
          child: Wrap(
            spacing: 8,
            runSpacing: 6,
            crossAxisAlignment: WrapCrossAlignment.center,
            alignment: WrapAlignment.spaceBetween,
            children: [
              Row(
                mainAxisSize: MainAxisSize.min,
                children: [
                  Icon(
                    Icons.circle,
                    size: 10,
                    color: online ? Colors.green : Colors.grey,
                  ),
                  const SizedBox(width: 6),
                  Text(
                    online
                        ? 'Đang kết nối chat realtime (WebSocket)'
                        : 'Đang dùng chế độ tải thủ công',
                    style: TextStyle(
                      fontSize: 12,
                      color: online ? Colors.green : Colors.grey,
                    ),
                  ),
                ],
              ),
              Wrap(
                spacing: 8,
                children: [
                  OutlinedButton.icon(
                    onPressed: _summarizeChat,
                    icon: const Icon(Icons.auto_awesome, size: 16),
                    label: const Text('AI Tóm tắt'),
                  ),
                  OutlinedButton.icon(
                    onPressed: () {
                      final ma = _selectedMaDeTai;
                      if (ma.isNotEmpty) vm.danhDauDaDocChat(ma);
                    },
                    icon: const Icon(Icons.done_all, size: 16),
                    label: const Text('Đã đọc'),
                  ),
                ],
              ),
            ],
          ),
        ),
        Expanded(
          child: vm.chatMessages.isEmpty
              ? const Center(
                  child: Text('Chưa có tin nhắn nào trong phòng chat nhóm.'),
                )
              : ListView.builder(
                  itemCount: vm.chatMessages.length,
                  itemBuilder: (_, i) {
                    final m = vm.chatMessages[i];
                    final meta = m.thoiGian.length >= 16
                        ? m.thoiGian.substring(0, 16).replaceFirst('T', ' ')
                        : m.thoiGian;
                    return ListTile(
                      dense: true,
                      leading: CircleAvatar(
                        backgroundColor: QnuColors.navy,
                        child: Text(
                          m.vaiTro.isNotEmpty ? m.vaiTro[0] : 'U',
                          style: const TextStyle(color: Colors.white),
                        ),
                      ),
                      title: Text(
                        '${m.tenNguoiGui} (${m.vaiTro})${meta.isNotEmpty ? " • $meta" : ""}',
                        style: QnuText.bold,
                      ),
                      subtitle: Text(m.noiDung),
                    );
                  },
                ),
        ),
        Row(
          children: [
            Expanded(
              child: TextField(
                controller: _chatCtrl,
                decoration: const InputDecoration(
                  hintText: 'Nhập tin nhắn trao đổi với nhóm...',
                ),
                onSubmitted: (_) => _sendChat(),
              ),
            ),
            const SizedBox(width: 8),
            IconButton(
              tooltip: 'Tải lại tin nhắn',
              onPressed: () {
                final ma = _selectedMaDeTai;
                if (ma.isNotEmpty) vm.loadCongViecVaChat(ma);
              },
              icon: const Icon(Icons.refresh),
            ),
            FilledButton.icon(
              onPressed: _sendChat,
              icon: const Icon(Icons.send),
              label: const Text('Gửi'),
            ),
          ],
        ),
      ],
    );
  }
}
