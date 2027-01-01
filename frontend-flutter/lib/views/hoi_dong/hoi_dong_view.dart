import 'package:flutter/material.dart';

import '../../models/hoat_dong.dart';
import '../../viewmodels/auth_view_model.dart';
import '../../viewmodels/de_tai_view_model.dart';
import '../../viewmodels/lecturer_evaluation_view_model.dart';
import '../../viewmodels/nghiep_vu_view_model.dart';
import '../layout/qnu_theme.dart';
import '../widgets/common_widgets.dart';

class HoiDongView extends StatefulWidget {
  final NghiepVuViewModel viewModel;
  final AuthViewModel authViewModel;
  final DeTaiViewModel deTaiViewModel;
  final LecturerEvaluationViewModel? evaluation;

  const HoiDongView({
    super.key,
    required this.viewModel,
    required this.authViewModel,
    required this.deTaiViewModel,
    this.evaluation,
  });

  @override
  State<HoiDongView> createState() => _HoiDongViewState();
}

class _HoiDongViewState extends State<HoiDongView> {
  static const _vaiTroItems = {
    'CHU_TICH': 'Chủ tịch Hội đồng',
    'PHAN_BIEN_1': 'Ủy viên Phản biện 1',
    'PHAN_BIEN_2': 'Ủy viên Phản biện 2',
    'THU_KY': 'Thư ký Hội đồng',
    'UY_VIEN': 'Ủy viên',
  };

  final _councilSearchCtrl = TextEditingController();
  String _selectedMaDeTai = '';
  String _councilQuery = '';
  String? _selectedCycle;
  static const _limitHint =
      'Mỗi giảng viên được phân công tối đa ${CouncilWorkload.maxTopics} mã đề tài trong một đợt.';

  @override
  void initState() {
    super.initState();
    if (widget.authViewModel.currentUser?.isLecturer == true) return;
    widget.viewModel.loadHoiDong();
    widget.deTaiViewModel.loadMyTopics(includePending: true);
    if (widget.deTaiViewModel.deTaiList.isEmpty) {
      widget.deTaiViewModel.initCatalog();
    }
  }

  @override
  void dispose() {
    _councilSearchCtrl.dispose();
    super.dispose();
  }

  void _openAssignMemberDialog(HoiDong hd) {
    final existingGvs = {for (final tv in hd.thanhVien) '${tv['maGv'] ?? ''}'};
    final topicCodes = {for (final p in hd.deTai) '${p['maDeTai'] ?? ''}'};
    final coiGvs = {
      for (final dt in widget.deTaiViewModel.myTopics)
        if (topicCodes.contains(dt.maDeTai)) dt.maGvhd,
    };
    final workload = CouncilWorkload(
      widget.viewModel.hoiDongList,
      hd.cycleCode,
    );
    final candidates = widget.viewModel.giangVienList
        .where((g) => !existingGvs.contains(g.maGv) && !coiGvs.contains(g.maGv))
        .toList();
    final gvs = candidates
        .where((g) => workload.canAssign(g.maGv, topicCodes))
        .toList();
    if (gvs.isEmpty) {
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: Text(
            candidates.isEmpty
                ? 'Không còn giảng viên khả dụng để phân công.'
                : 'Không còn giảng viên đủ hạn mức. $_limitHint',
          ),
        ),
      );
      return;
    }
    final takenRoles = {for (final tv in hd.thanhVien) '${tv['vaiTro'] ?? ''}'}
      ..remove('UY_VIEN');
    final availableRoles = Map.fromEntries(
      _vaiTroItems.entries.where((e) => !takenRoles.contains(e.key)),
    );
    var selectedMaGv = gvs.first.maGv;
    var vaiTro = availableRoles.keys.first;
    String? localErr;

    showDialog(
      context: context,
      builder: (ctx) => StatefulBuilder(
        builder: (ctx, setLocal) => AlertDialog(
          title: Text('Phân công Giảng viên — ${hd.maHoiDong}'),
          content: SizedBox(
            width: 460,
            child: Column(
              mainAxisSize: MainAxisSize.min,
              spacing: 10,
              children: [
                QnuSearchDropdown(
                  value: selectedMaGv,
                  labelText: 'Chọn hoặc tìm Giảng viên *',
                  items: {
                    for (final g in gvs)
                      g.maGv: '${g.maGv} — ${g.hoTen} (${g.khoa})',
                  },
                  onSelected: (v) => setLocal(() => selectedMaGv = v),
                ),
                QnuDropdown<String>(
                  value: vaiTro,
                  labelText: 'Vai trò trong Hội đồng',
                  items: availableRoles,
                  onChanged: (v) => setLocal(() => vaiTro = v),
                ),
                if (gvs.length < candidates.length)
                  const Text(_limitHint, style: QnuText.muted),
                MessageBanner(error: localErr),
              ],
            ),
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(ctx),
              child: const Text('Hủy'),
            ),
            FilledButton(
              onPressed: () async {
                final gv = gvs.firstWhere((g) => g.maGv == selectedMaGv);
                final ok = await widget.viewModel.phanCongGiangVien(
                  hd.maHoiDong,
                  gv.maGv,
                  gv.hoTen,
                  vaiTro,
                );
                if (!ctx.mounted) return;
                if (ok) {
                  Navigator.pop(ctx);
                } else {
                  setLocal(() => localErr = widget.viewModel.error);
                }
              },
              child: const Text('Phân công'),
            ),
          ],
        ),
      ),
    );
  }

  void _openAssignTopicDialog(HoiDong hd) {
    final councilGvs = {for (final tv in hd.thanhVien) '${tv['maGv'] ?? ''}'};
    final assignedSameType = {
      for (final c in widget.viewModel.hoiDongList)
        if (c.loaiHoiDong == hd.loaiHoiDong)
          for (final p in c.deTai) '${p['maDeTai'] ?? ''}',
    };
    final targetStatus = hd.loaiHoiDong == 'DE_CUONG'
        ? 'CHO_DUYET'
        : 'CHO_NGHIEM_THU';
    final workload = CouncilWorkload(
      widget.viewModel.hoiDongList,
      hd.cycleCode,
    );
    final candidates = widget.deTaiViewModel.myTopics
        .where(
          (dt) =>
              dt.trangThai == targetStatus &&
              (hd.maDot == null || dt.maDot == hd.maDot) &&
              !assignedSameType.contains(dt.maDeTai) &&
              !councilGvs.contains(dt.maGvhd),
        )
        .toList();
    final list = candidates
        .where(
          (dt) =>
              councilGvs.every((gv) => workload.canAssign(gv, [dt.maDeTai])),
        )
        .toList();
    var selectedMa = list.isNotEmpty ? list.first.maDeTai : '';
    String? localErr;

    showDialog(
      context: context,
      builder: (ctx) => StatefulBuilder(
        builder: (ctx, setLocal) => AlertDialog(
          title: Text('Gán đề tài cho ${hd.maHoiDong}'),
          content: SizedBox(
            width: 480,
            child: Column(
              mainAxisSize: MainAxisSize.min,
              spacing: 10,
              children: [
                if (list.isEmpty && candidates.isNotEmpty)
                  const Text(
                    'Gán thêm đề tài sẽ vượt hạn mức của thành viên hội đồng. $_limitHint',
                  )
                else if (list.isEmpty)
                  Text(
                    hd.loaiHoiDong == 'DE_CUONG'
                        ? 'Không có đề tài Chờ duyệt phù hợp (cùng đợt, chưa gán hội đồng và không trùng GVHD).'
                        : 'Không có đề tài Chờ nghiệm thu phù hợp (cùng đợt, chưa gán hội đồng và không trùng GVHD).',
                  )
                else
                  QnuSearchDropdown(
                    value: selectedMa,
                    labelText: 'Chọn hoặc tìm đề tài phù hợp',
                    items: {
                      for (final dt in list)
                        dt.maDeTai: '${dt.maDeTai} — ${dt.tenDeTai}',
                    },
                    onSelected: (v) => setLocal(() => selectedMa = v),
                  ),
                if (list.isNotEmpty && list.length < candidates.length)
                  const Text(_limitHint, style: QnuText.muted),
                MessageBanner(error: localErr),
              ],
            ),
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(ctx),
              child: const Text('Hủy'),
            ),
            if (list.isNotEmpty)
              FilledButton(
                onPressed: () async {
                  final dt = list.firstWhere((d) => d.maDeTai == selectedMa);
                  final ok = await widget.viewModel.ganDeTaiHoiDong(
                    hd.maHoiDong,
                    dt.maDeTai,
                    dt.tenDeTai,
                  );
                  if (!ctx.mounted) return;
                  if (ok) {
                    Navigator.pop(ctx);
                  } else {
                    setLocal(() => localErr = widget.viewModel.error);
                  }
                },
                child: const Text('Gán đề tài'),
              ),
          ],
        ),
      ),
    );
  }

  Map<String, String> _gradingTopics() {
    return {
      for (final t in widget.deTaiViewModel.myTopics)
        t.maDeTai: '${t.maDeTai} — ${t.tenDeTai}',
    };
  }

  String _effectiveGradingCode() {
    final items = _gradingTopics();
    return items.containsKey(_selectedMaDeTai)
        ? _selectedMaDeTai
        : (items.isNotEmpty ? items.keys.first : '');
  }

  List<HoiDong> _filteredCouncils(List<HoiDong> list) {
    final q = _councilQuery.trim().toLowerCase();
    if (q.isEmpty) return list;
    return list
        .where(
          (hd) =>
              hd.maHoiDong.toLowerCase().contains(q) ||
              hd.tenHoiDong.toLowerCase().contains(q) ||
              hd.diaDiem.toLowerCase().contains(q) ||
              (hd.maKhoa?.toLowerCase().contains(q) ?? false) ||
              hd.deTai.any(
                (dt) => '${dt['maDeTai'] ?? ''}'.toLowerCase().contains(q),
              ),
        )
        .toList();
  }

  @override
  Widget build(BuildContext context) {
    final vm = widget.viewModel;
    final user = widget.authViewModel.currentUser;
    final isManager = user?.isManager ?? false;

    if (user?.isLecturer == true) {
      final evaluation = widget.evaluation;
      if (evaluation == null || evaluation.councils.isEmpty) {
        return const SizedBox.shrink();
      }
      final overview = evaluation.councilOverview(_selectedCycle);
      final cycleLabels = {
        for (final code in overview.cycles)
          code: code.isEmpty ? 'Chưa xác định đợt' : 'Đợt $code',
      };
      return PageBox(
        maxWidth: 1120,
        title: 'HỘI ĐỒNG THAM GIA',
        trailing: IconButton(
          tooltip: 'Tải lại hội đồng',
          onPressed: evaluation.loading ? null : () => evaluation.refresh(),
          icon: const Icon(Icons.refresh),
        ),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            if (evaluation.loading) const LinearProgressIndicator(),
            MessageBanner(error: evaluation.error),
            Padding(
              padding: const EdgeInsets.only(bottom: 12),
              child: Wrap(
                spacing: 16,
                runSpacing: 8,
                crossAxisAlignment: WrapCrossAlignment.center,
                children: [
                  if (cycleLabels.length > 1)
                    SizedBox(
                      width: 240,
                      child: QnuDropdown<String>(
                        labelText: 'Đợt nghiên cứu',
                        value: overview.selected,
                        items: cycleLabels,
                        onChanged: (v) => setState(() => _selectedCycle = v),
                      ),
                    )
                  else
                    Text(cycleLabels.values.first, style: QnuText.bold),
                  Text(
                    overview.total > CouncilWorkload.maxTopics
                        ? 'Hiển thị ${CouncilWorkload.maxTopics} trong ${overview.total} mã đề tài, ưu tiên hội đồng có ngày họp mới nhất.'
                        : '${overview.total}/${CouncilWorkload.maxTopics} mã đề tài',
                    style: QnuText.muted,
                  ),
                ],
              ),
            ),
            for (final entry in overview.byCouncil.entries)
              _councilCard(entry.key, vm, false, visibleTopics: entry.value),
          ],
        ),
      );
    }

    return DefaultTabController(
      length: 2,
      child: PageBox(
        maxWidth: 1120,
        subtitle: 'THẨM ĐỊNH & ĐÁNH GIÁ ĐỘC LẬP',
        title: 'HỘI ĐỒNG KHOA HỌC & CHẤM ĐIỂM',
        trailing: isManager
            ? FilledButton.icon(
                style: FilledButton.styleFrom(
                  backgroundColor: QnuColors.crimson,
                ),
                onPressed: () => showDialog(
                  context: context,
                  builder: (_) => _CreateCouncilDialog(
                    viewModel: vm,
                    deTaiViewModel: widget.deTaiViewModel,
                  ),
                ),
                icon: const Icon(Icons.add),
                label: const Text('Lập Hội đồng mới'),
              )
            : null,
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          spacing: 10,
          children: [
            const TabBar(
              tabs: [
                Tab(text: 'Quản lý Hội đồng'),
                Tab(text: 'Tra cứu & Chấm điểm'),
              ],
            ),
            ListenableBuilder(
              listenable: Listenable.merge([vm, widget.deTaiViewModel]),
              builder: (context, _) => Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  MessageBanner(error: vm.error, success: vm.successMsg),
                  SizedBox(
                    height: 540,
                    child: TabBarView(
                      children: [
                        _buildCouncils(vm, isManager),
                        _buildGrading(vm),
                      ],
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

  Widget _buildCouncils(NghiepVuViewModel vm, bool isManager) {
    final filtered = _filteredCouncils(vm.hoiDongList);
    return Column(
      spacing: 10,
      children: [
        SearchInput(
          controller: _councilSearchCtrl,
          hintText: 'Tìm mã hội đồng, tên hội đồng, khoa, mã đề tài...',
          query: _councilQuery,
          onChanged: (v) => setState(() => _councilQuery = v),
          onClear: () => setState(() => _councilQuery = ''),
        ),
        Expanded(
          child: switch ((vm.isLoading, filtered.isEmpty)) {
            (true, _) => const Center(child: CircularProgressIndicator()),
            (false, true) => Center(
              child: Text(
                _councilQuery.trim().isEmpty
                    ? 'Chưa có hội đồng nào.'
                    : 'Không tìm thấy hội đồng phù hợp.',
              ),
            ),
            (false, false) => ListView.builder(
              itemCount: filtered.length,
              itemBuilder: (_, i) => _councilCard(filtered[i], vm, isManager),
            ),
          },
        ),
      ],
    );
  }

  Widget _councilCard(
    HoiDong hd,
    NghiepVuViewModel vm,
    bool isManager, {
    List<Map<String, dynamic>>? visibleTopics,
  }) => Card(
    elevation: 0,
    margin: const EdgeInsets.only(bottom: 10),
    child: Padding(
      padding: const EdgeInsets.all(14),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        spacing: 6,
        children: [
          Wrap(
            spacing: 8,
            runSpacing: 6,
            crossAxisAlignment: WrapCrossAlignment.center,
            children: [
              Text(hd.maHoiDong, style: QnuText.bold),
              statusBadge(hd.loaiHoiDong),
              if (hd.maKhoa != null)
                Chip(
                  label: Text(
                    'Khoa ${hd.maKhoa}',
                    style: const TextStyle(fontSize: 11),
                  ),
                  visualDensity: VisualDensity.compact,
                ),
              if (isManager) ...[
                OutlinedButton.icon(
                  onPressed: () => _openAssignMemberDialog(hd),
                  icon: const Icon(Icons.person_add_alt_1, size: 16),
                  label: const Text('Thêm GV'),
                ),
                FilledButton.icon(
                  onPressed: () => _openAssignTopicDialog(hd),
                  icon: const Icon(Icons.assignment_add, size: 16),
                  label: const Text('Gán đề tài'),
                ),
              ],
            ],
          ),
          Text(hd.tenHoiDong, style: QnuText.h2),
          if (hd.ngayHop.isNotEmpty || hd.diaDiem.isNotEmpty)
            Text(
              [
                if (hd.ngayHop.isNotEmpty) 'Ngày họp ${hd.ngayHop}',
                if (hd.diaDiem.isNotEmpty) hd.diaDiem,
              ].join('  •  '),
              style: QnuText.muted,
            ),
          _chipRow(
            'Thành viên:',
            hd.thanhVien,
            (tv) => [
              '${tv['tenGv'] ?? tv['maGv']}',
              if (tv['vaiTro'] != null)
                _vaiTroItems[tv['vaiTro']] ?? '${tv['vaiTro']}',
            ].join(' · '),
            isManager ? (id) => vm.xoaThanhVienHoiDong(hd.maHoiDong, id) : null,
          ),
          if (visibleTopics != null && visibleTopics.isEmpty)
            Text(
              hd.deTai.isEmpty
                  ? 'Chưa phân công đề tài'
                  : '${hd.deTai.length} đề tài được phân công',
              style: QnuText.muted,
            )
          else
            _chipRow(
              'Đề tài phân công:',
              visibleTopics ?? hd.deTai,
              (dt) => [
                '${dt['maDeTai']}',
                if (widget.evaluation != null &&
                    '${dt['tenDeTai'] ?? ''}'.isNotEmpty)
                  '${dt['tenDeTai']}',
              ].join(' — '),
              isManager ? (id) => vm.goDeTaiHoiDong(hd.maHoiDong, id) : null,
              labelColor: QnuColors.navy,
            ),
        ],
      ),
    ),
  );

  Widget _chipRow(
    String title,
    List<Map<String, dynamic>> items,
    String Function(Map<String, dynamic>) labelOf,
    void Function(int id)? onDelete, {
    Color? labelColor,
  }) => Wrap(
    spacing: 6,
    runSpacing: 4,
    crossAxisAlignment: WrapCrossAlignment.center,
    children: [
      Text(
        title,
        style: const TextStyle(fontSize: 12, fontWeight: FontWeight.w600),
      ),
      for (final item in items)
        Chip(
          label: Text(
            labelOf(item),
            style: TextStyle(fontSize: 12, color: labelColor ?? QnuColors.text),
          ),
          side: const BorderSide(color: QnuColors.border),
          visualDensity: VisualDensity.compact,
          onDeleted: onDelete != null && item['id'] != null
              ? () => onDelete((item['id'] as num).toInt())
              : null,
        ),
    ],
  );

  Widget _buildGrading(NghiepVuViewModel vm) {
    final topicItems = _gradingTopics();
    final maDeTai = _effectiveGradingCode();
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      spacing: 10,
      children: [
        Wrap(
          spacing: 10,
          runSpacing: 8,
          crossAxisAlignment: WrapCrossAlignment.center,
          children: [
            if (topicItems.isNotEmpty)
              QnuSearchDropdown(
                width: 440,
                value: maDeTai,
                labelText: 'Chọn hoặc tìm đề tài',
                items: topicItems,
                onSelected: (v) {
                  setState(() => _selectedMaDeTai = v);
                  vm.loadDiem(v);
                },
              ),
            FilledButton(
              onPressed: maDeTai.isEmpty ? null : () => vm.loadDiem(maDeTai),
              child: const Text('Xem phiếu điểm'),
            ),
          ],
        ),
        Expanded(
          child: vm.diemList.isEmpty
              ? const Center(
                  child: Text('Chọn đề tài rồi bấm "Xem phiếu điểm".'),
                )
              : ListView.builder(
                  itemCount: vm.diemList.length,
                  itemBuilder: (_, i) {
                    final d = vm.diemList[i];
                    return Card(
                      child: ListTile(
                        leading: CircleAvatar(
                          backgroundColor: QnuColors.navy,
                          child: Text(
                            '${d.diemSo}',
                            style: const TextStyle(
                              color: Colors.white,
                              fontSize: 12,
                            ),
                          ),
                        ),
                        title: Text('${d.tenGv} (${d.maGv}) — ${d.loaiDiem}'),
                        subtitle: Text(
                          d.nhanXet.isEmpty ? 'Không có nhận xét' : d.nhanXet,
                        ),
                      ),
                    );
                  },
                ),
        ),
      ],
    );
  }
}

class _CreateCouncilDialog extends StatefulWidget {
  final NghiepVuViewModel viewModel;
  final DeTaiViewModel deTaiViewModel;

  const _CreateCouncilDialog({
    required this.viewModel,
    required this.deTaiViewModel,
  });

  @override
  State<_CreateCouncilDialog> createState() => _CreateCouncilDialogState();
}

class _CreateCouncilDialogState extends State<_CreateCouncilDialog> {
  late final TextEditingController _maCtrl, _ngayCtrl;
  final _tenCtrl = TextEditingController();
  final _diaDiemCtrl = TextEditingController(
    text: 'Phòng Hội thảo A1 — Trường ĐH Quy Nhơn',
  );
  String _loai = 'DE_CUONG';
  late String _maKhoa;
  String? _maDot;
  String? _err;

  @override
  void initState() {
    super.initState();
    final now = DateTime.now();
    _maCtrl = TextEditingController(
      text: 'HD${now.millisecondsSinceEpoch % 10000}',
    );
    _ngayCtrl = TextEditingController(
      text:
          '${now.year}-${now.month.toString().padLeft(2, '0')}-${now.day.toString().padLeft(2, '0')}',
    );
    final khoaList = widget.deTaiViewModel.khoaList;
    _maKhoa = khoaList.any((k) => k.maKhoa == 'CNTT')
        ? 'CNTT'
        : (khoaList.isNotEmpty ? khoaList.first.maKhoa : 'CNTT');
    final openDots = widget.deTaiViewModel.dotList
        .where((d) => d.trangThai == 'DANG_MO')
        .toList();
    _maDot =
        widget.deTaiViewModel.activeDot?.maDot ?? openDots.firstOrNull?.maDot;
  }

  @override
  void dispose() {
    _maCtrl.dispose();
    _tenCtrl.dispose();
    _diaDiemCtrl.dispose();
    _ngayCtrl.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    if (_maCtrl.text.trim().isEmpty || _tenCtrl.text.trim().isEmpty) return;
    setState(() => _err = null);
    final ok = await widget.viewModel.taoHoiDong({
      'maHoiDong': _maCtrl.text.trim().toUpperCase(),
      'tenHoiDong': _tenCtrl.text.trim(),
      'loaiHoiDong': _loai,
      'maKhoa': _maKhoa,
      'maDot': _maDot,
      'ngayHop': _ngayCtrl.text.trim(),
      'diaDiem': _diaDiemCtrl.text.trim(),
    });
    if (!mounted) return;
    if (ok) {
      Navigator.pop(context);
    } else {
      setState(() => _err = widget.viewModel.error);
    }
  }

  @override
  Widget build(BuildContext context) {
    final khoaList = widget.deTaiViewModel.khoaList;
    final openDots = widget.deTaiViewModel.dotList
        .where((d) => d.trangThai == 'DANG_MO')
        .toList();
    return AlertDialog(
      title: const Text('Thành lập Hội đồng Khoa học mới'),
      content: SizedBox(
        width: 460,
        child: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            spacing: 10,
            children: [
              TextField(
                controller: _maCtrl,
                decoration: const InputDecoration(labelText: 'Mã Hội đồng *'),
              ),
              TextField(
                controller: _tenCtrl,
                decoration: const InputDecoration(
                  labelText: 'Tên Hội đồng *',
                  hintText: 'VD: Hội đồng Thẩm định Đề cương CNTT đợt 1',
                ),
              ),
              if (openDots.isNotEmpty)
                QnuDropdown<String>(
                  value: _maDot ?? openDots.first.maDot,
                  labelText: 'Đợt NCKH *',
                  items: {
                    for (final d in openDots)
                      d.maDot: '${d.maDot} — ${d.tenDot}',
                  },
                  onChanged: (v) => setState(() => _maDot = v),
                ),
              QnuDropdown<String>(
                value: _loai,
                labelText: 'Loại Hội đồng *',
                items: const {
                  'DE_CUONG': 'Hội đồng Đề cương',
                  'BAO_VE_CHINH_THUC': 'Hội đồng Nghiệm thu',
                },
                onChanged: (v) => setState(() => _loai = v),
              ),
              if (khoaList.isNotEmpty)
                KhoaDropdown(
                  khoaList: khoaList,
                  value: _maKhoa,
                  labelText: 'Khoa phụ trách',
                  onChanged: (v) => setState(() => _maKhoa = v),
                ),
              Row(
                spacing: 8,
                children: [
                  Expanded(
                    child: TextField(
                      controller: _ngayCtrl,
                      decoration: const InputDecoration(labelText: 'Ngày họp'),
                    ),
                  ),
                  Expanded(
                    child: TextField(
                      controller: _diaDiemCtrl,
                      decoration: const InputDecoration(labelText: 'Địa điểm'),
                    ),
                  ),
                ],
              ),
              MessageBanner(error: _err),
            ],
          ),
        ),
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.pop(context),
          child: const Text('Hủy'),
        ),
        FilledButton(onPressed: _submit, child: const Text('Thành lập')),
      ],
    );
  }
}
