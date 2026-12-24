import 'package:flutter/material.dart';

import '../../models/de_tai.dart';
import '../../models/hoat_dong.dart';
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
  final _taskTitleCtrl = TextEditingController();
  final _chatCtrl = TextEditingController();
  String _selectedMaDeTai = '';

  @override
  void initState() {
    super.initState();
    _initUserTopics();
  }

  Future<void> _initUserTopics() async {
    final topics = await widget.deTaiViewModel.loadMyApprovedTopics();
    if (!mounted) return;
    if (topics.isNotEmpty) {
      setState(() => _selectedMaDeTai = topics.first.maDeTai);
      widget.viewModel.loadCongViecVaChat(_selectedMaDeTai);
    }
  }

  @override
  void dispose() {
    _taskTitleCtrl.dispose();
    _chatCtrl.dispose();
    super.dispose();
  }

  Future<void> _addTask() async {
    final title = _taskTitleCtrl.text.trim();
    if (title.isEmpty || _selectedMaDeTai.isEmpty) return;
    final ok = await widget.viewModel.taoCongViec(_selectedMaDeTai, title, '');
    if (ok) _taskTitleCtrl.clear();
  }

  Future<void> _sendChat() async {
    final text = _chatCtrl.text.trim();
    if (text.isEmpty || _selectedMaDeTai.isEmpty) return;
    final ok = await widget.viewModel.guiTinNhan(_selectedMaDeTai, text);
    if (ok) _chatCtrl.clear();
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
          final effectiveCode = topics.any((t) => t.maDeTai == _selectedMaDeTai)
              ? _selectedMaDeTai
              : (topics.isNotEmpty ? topics.first.maDeTai : '');

          return PageBox(
            maxWidth: 1120,
            title: 'TIẾN ĐỘ KANBAN & CHAT NHÓM ĐỀ TÀI',
            titleSize: 18,
            trailing: topics.isNotEmpty
                ? _buildTopicPicker(topics, effectiveCode, vm)
                : null,
            child: topics.isEmpty ? _buildEmptyState() : _buildWorkspace(vm),
          );
        },
      ),
    );
  }

  Widget _buildTopicPicker(
    List<DeTai> topics,
    String effectiveCode,
    NghiepVuViewModel vm,
  ) {
    return SizedBox(
      width: 420,
      child: DropdownButtonFormField<String>(
        key: ValueKey(effectiveCode),
        initialValue: effectiveCode,
        isExpanded: true,
        decoration: const InputDecoration(
          labelText: 'Chọn đề tài của bạn',
          border: OutlineInputBorder(),
          isDense: true,
        ),
        items: topics
            .take(50)
            .map(
              (t) => DropdownMenuItem(
                value: t.maDeTai,
                child: Text(
                  '${t.maDeTai} — ${t.tenDeTai}',
                  overflow: TextOverflow.ellipsis,
                ),
              ),
            )
            .toList(),
        onChanged: (v) {
          if (v != null && v.isNotEmpty) {
            setState(() => _selectedMaDeTai = v);
            vm.loadCongViecVaChat(v);
          }
        },
      ),
    );
  }

  Widget _buildEmptyState() {
    return const Card(
      child: Padding(
        padding: EdgeInsets.all(24),
        child: Center(
          child: Text(
            'Bạn chưa có đề tài NCKH nào ở trạng thái đã duyệt để mở bảng Kanban & Chat nhóm.',
          ),
        ),
      ),
    );
  }

  Widget _buildWorkspace(NghiepVuViewModel vm) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        const TabBar(
          labelColor: QnuColors.navy,
          indicatorColor: QnuColors.navy,
          tabs: [
            Tab(text: 'Bảng Công việc (Kanban)'),
            Tab(text: 'Chat nhóm đề tài'),
          ],
        ),
        const SizedBox(height: 10),
        MessageBanner(error: vm.error, success: vm.successMsg),
        SizedBox(
          height: 500,
          child: vm.isLoading
              ? const Center(child: CircularProgressIndicator())
              : TabBarView(children: [_buildKanban(vm), _buildChat(vm)]),
        ),
      ],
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
                  border: OutlineInputBorder(),
                  isDense: true,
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
                  itemBuilder: (_, i) =>
                      _buildKanbanCard(vm.congViecList[i], vm),
                ),
        ),
      ],
    );
  }

  Widget _buildKanbanCard(CongViec cv, NghiepVuViewModel vm) {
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
          value: cv.cotTrangThai,
          items: const [
            DropdownMenuItem(value: 'CAN_LAM', child: Text('Cần làm')),
            DropdownMenuItem(value: 'DANG_LAM', child: Text('Đang làm')),
            DropdownMenuItem(value: 'CHO_DUYET', child: Text('Chờ duyệt')),
            DropdownMenuItem(value: 'HOAN_THANH', child: Text('Hoàn thành')),
          ],
          onChanged: (next) {
            if (next != null) {
              vm.diChuyenCongViec(_selectedMaDeTai, cv.id, next);
            }
          },
        ),
      ),
    );
  }

  Widget _buildChat(NghiepVuViewModel vm) {
    return Column(
      children: [
        Expanded(
          child: vm.chatMessages.isEmpty
              ? const Center(
                  child: Text('Chưa có tin nhắn nào trong phòng chat nhóm.'),
                )
              : ListView.builder(
                  itemCount: vm.chatMessages.length,
                  itemBuilder: (_, i) => _buildChatTile(vm.chatMessages[i]),
                ),
        ),
        Row(
          children: [
            Expanded(
              child: TextField(
                controller: _chatCtrl,
                decoration: const InputDecoration(
                  hintText: 'Nhập tin nhắn trao đổi với nhóm...',
                  border: OutlineInputBorder(),
                  isDense: true,
                ),
                onSubmitted: (_) => _sendChat(),
              ),
            ),
            const SizedBox(width: 8),
            FilledButton.icon(
              onPressed: _sendChat,
              icon: const Icon(Icons.send),
              label: const Text('Gửi'),
              style: FilledButton.styleFrom(backgroundColor: QnuColors.navy),
            ),
          ],
        ),
      ],
    );
  }

  Widget _buildChatTile(TinNhan m) {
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
        '${m.tenNguoiGui} (${m.vaiTro})',
        style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 13),
      ),
      subtitle: Text(m.noiDung),
    );
  }
}
