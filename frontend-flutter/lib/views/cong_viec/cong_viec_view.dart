import 'package:flutter/material.dart';

import '../../viewmodels/de_tai_view_model.dart';
import '../../viewmodels/nghiep_vu_view_model.dart';
import '../layout/qnu_theme.dart';
import '../widgets/common_widgets.dart';

class CongViecChatView extends StatefulWidget {
  final NghiepVuViewModel viewModel;
  final DeTaiViewModel deTaiViewModel;

  const CongViecChatView({
    super.key,
    required this.viewModel,
    required this.deTaiViewModel,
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
  String _selectedMaDeTai = '';

  @override
  void initState() {
    super.initState();
    Future.microtask(_initUserTopics);
  }

  Future<void> _initUserTopics() async {
    final topics = await widget.deTaiViewModel.loadMyTopics();
    if (!mounted || topics.isEmpty) return;
    setState(() => _selectedMaDeTai = topics.first.maDeTai);
    widget.viewModel.loadCongViecVaChat(_selectedMaDeTai);
  }

  @override
  void dispose() {
    widget.viewModel.disconnectChatWs();
    _taskTitleCtrl.dispose();
    _chatCtrl.dispose();
    super.dispose();
  }

  String _effectiveCode() {
    final topics = widget.deTaiViewModel.myTopics;
    return topics.any((t) => t.maDeTai == _selectedMaDeTai)
        ? _selectedMaDeTai
        : (topics.isNotEmpty ? topics.first.maDeTai : '');
  }

  Future<void> _addTask() async {
    final title = _taskTitleCtrl.text.trim();
    final maDeTai = _effectiveCode();
    if (title.isEmpty || maDeTai.isEmpty) return;
    if (await widget.viewModel.taoCongViec(maDeTai, title, '')) {
      _taskTitleCtrl.clear();
    }
  }

  Future<void> _sendChat() async {
    final text = _chatCtrl.text.trim();
    final maDeTai = _effectiveCode();
    if (text.isEmpty || maDeTai.isEmpty) return;
    if (await widget.viewModel.guiTinNhan(maDeTai, text)) {
      _chatCtrl.clear();
    }
  }

  Future<void> _summarizeChat() async {
    final maDeTai = _effectiveCode();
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
    final dtVm = widget.deTaiViewModel;

    return DefaultTabController(
      length: 2,
      child: ListenableBuilder(
        listenable: Listenable.merge([vm, dtVm]),
        builder: (context, _) {
          final topics = dtVm.myTopics;
          final effectiveCode = _effectiveCode();

          return PageBox(
            maxWidth: 1120,
            title: 'TIẾN ĐỘ KANBAN & CHAT NHÓM ĐỀ TÀI',
            titleSize: 18,
            trailing: topics.isNotEmpty
                ? QnuSearchDropdown(
                    width: 420,
                    value: effectiveCode,
                    labelText: 'Chọn hoặc tìm đề tài',
                    items: {
                      for (final t in topics)
                        t.maDeTai: '${t.maDeTai} — ${t.tenDeTai}',
                    },
                    onSelected: (v) {
                      setState(() => _selectedMaDeTai = v);
                      vm.loadCongViecVaChat(v);
                    },
                  )
                : null,
            child: topics.isEmpty
                ? const Card(
                    child: Padding(
                      padding: EdgeInsets.all(24),
                      child: Center(
                        child: Text(
                          'Bạn chưa có đề tài NCKH nào ở trạng thái đã duyệt để mở bảng Kanban & Chat nhóm.',
                        ),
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
                        height: 500,
                        child: vm.isLoading
                            ? const Center(child: CircularProgressIndicator())
                            : TabBarView(
                                children: [_buildKanban(vm), _buildChat(vm)],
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
    return Column(
      children: [
        Row(
          children: [
            Expanded(
              child: TextField(
                controller: _taskTitleCtrl,
                decoration: const InputDecoration(
                  hintText: 'Thêm đầu việc mới cho nhóm...',
                ),
                onSubmitted: (_) => _addTask(),
              ),
            ),
            const SizedBox(width: 8),
            FilledButton.icon(
              onPressed: _addTask,
              icon: const Icon(Icons.add),
              label: const Text('Thêm việc'),
              style: FilledButton.styleFrom(backgroundColor: QnuColors.crimson),
            ),
          ],
        ),
        const SizedBox(height: 10),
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
                              vm.diChuyenCongViec(_effectiveCode(), cv.id, next);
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
                      final ma = _effectiveCode();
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
                final ma = _effectiveCode();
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
