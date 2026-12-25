import 'package:flutter/material.dart';

import '../../models/de_tai.dart';
import '../../viewmodels/auth_view_model.dart';
import '../../viewmodels/de_tai_view_model.dart';
import '../layout/qnu_theme.dart';
import '../widgets/common_widgets.dart';

class DotNckhView extends StatefulWidget {
  final DeTaiViewModel viewModel;
  final AuthViewModel authViewModel;

  const DotNckhView({
    super.key,
    required this.viewModel,
    required this.authViewModel,
  });

  @override
  State<DotNckhView> createState() => _DotNckhViewState();
}

class _DotNckhViewState extends State<DotNckhView> {
  final _searchCtrl = TextEditingController();
  String _query = '';
  String _statusFilter = '';

  @override
  void initState() {
    super.initState();
    widget.viewModel.loadDots();
  }

  @override
  void dispose() {
    _searchCtrl.dispose();
    super.dispose();
  }

  List<DotNghienCuu> _filteredDots(List<DotNghienCuu> list) => list.where((d) {
    if (_statusFilter.isNotEmpty && d.trangThai != _statusFilter) return false;
    if (_query.isEmpty) return true;
    return d.maDot.toLowerCase().contains(_query) ||
        d.tenDot.toLowerCase().contains(_query) ||
        (d.maKhoa ?? '').toLowerCase().contains(_query);
  }).toList();

  @override
  Widget build(BuildContext context) {
    final vm = widget.viewModel;
    final isManager = widget.authViewModel.currentUser?.isManager ?? false;

    return ListenableBuilder(
      listenable: vm,
      builder: (context, _) {
        final filtered = _filteredDots(vm.dotList);
        return PageBox(
          maxWidth: 1120,
          subtitle: 'LỊCH TRÌNH NGHIÊN CỨU KHOA HỌC',
          title: 'QUẢN LÝ CÁC ĐỢT NCKH CẤP TRƯỜNG & CẤP KHOA',
          trailing: isManager
              ? FilledButton.icon(
                  style: FilledButton.styleFrom(
                    backgroundColor: QnuColors.crimson,
                  ),
                  onPressed: () => showDialog(
                    context: context,
                    builder: (_) => _CreateDotDialog(viewModel: vm),
                  ),
                  icon: const Icon(Icons.add),
                  label: const Text('Tạo Đợt NCKH mới'),
                )
              : null,
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              MessageBanner(error: vm.error, success: vm.successMsg),
              Card(
                margin: const EdgeInsets.only(bottom: 12),
                child: Padding(
                  padding: const EdgeInsets.all(12),
                  child: Wrap(
                    spacing: 10,
                    runSpacing: 8,
                    crossAxisAlignment: WrapCrossAlignment.center,
                    children: [
                      SizedBox(
                        width: 300,
                        child: SearchInput(
                          controller: _searchCtrl,
                          hintText: 'Tìm mã đợt, tên đợt NCKH, khoa...',
                          query: _query,
                          onChanged: (v) =>
                              setState(() => _query = v.trim().toLowerCase()),
                          onClear: () => setState(() => _query = ''),
                        ),
                      ),
                      SizedBox(
                        width: 190,
                        child: QnuDropdown<String>(
                          value: _statusFilter,
                          items: const {
                            '': 'Tất cả trạng thái',
                            'DANG_MO': 'Đang mở',
                            'CHUAN_BI': 'Chuẩn bị',
                            'DONG': 'Đã đóng',
                          },
                          onChanged: (v) => setState(() => _statusFilter = v),
                        ),
                      ),
                    ],
                  ),
                ),
              ),
              if (vm.isLoading)
                const Center(
                  child: Padding(
                    padding: EdgeInsets.all(40),
                    child: CircularProgressIndicator(),
                  ),
                )
              else if (filtered.isEmpty)
                const Text('Không có Đợt NCKH nào phù hợp điều kiện tìm kiếm.')
              else
                for (final d in filtered) _dotCard(d, vm, isManager),
            ],
          ),
        );
      },
    );
  }

  Widget _dotCard(DotNghienCuu d, DeTaiViewModel vm, bool isManager) {
    return Card(
      margin: const EdgeInsets.only(bottom: 10),
      child: Padding(
        padding: const EdgeInsets.all(14),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                Text(d.maDot, style: QnuText.bold),
                const SizedBox(width: 8),
                statusBadge(d.trangThai),
                const SizedBox(width: 8),
                Chip(
                  label: Text(
                    d.maKhoa != null ? 'Khoa ${d.maKhoa}' : 'Cấp Trường',
                    style: const TextStyle(fontSize: 11),
                  ),
                  visualDensity: VisualDensity.compact,
                ),
                const Spacer(),
                if (isManager)
                  OutlinedButton(
                    onPressed: () => vm.toggleDotStatus(d),
                    child: Text(
                      d.trangThai == 'DANG_MO' ? 'Đóng đợt' : 'Mở lại đợt',
                    ),
                  ),
              ],
            ),
            const SizedBox(height: 6),
            Text(d.tenDot, style: QnuText.h2),
            const SizedBox(height: 4),
            Text(
              'Giai đoạn hiện tại: ${d.tenGiaiDoanHienTai}',
              style: const TextStyle(
                fontSize: 12,
                color: QnuColors.navy,
                fontWeight: FontWeight.w600,
              ),
            ),
            const SizedBox(height: 8),
            Wrap(
              spacing: 14,
              runSpacing: 6,
              children: [
                Text(
                  '1. Đăng ký: ${d.ngayMoDangKy} → ${d.hanDangKy}',
                  style: QnuText.small,
                ),
                Text(
                  '2. Thuyết minh: ${d.hanNopThuyetMinh}',
                  style: QnuText.small,
                ),
                Text(
                  '3. Chấm ĐC: ${d.tuNgayChamDeCuong} → ${d.hanChamDeCuong}',
                  style: QnuText.small,
                ),
                Text('4. Nộp BC: ${d.hanNopBaoCao}', style: QnuText.small),
                Text(
                  '5. Nghiệm thu: ${d.tuNgayChamNghiemThu} → ${d.hanChamNghiemThu}',
                  style: QnuText.small,
                ),
              ],
            ),
          ],
        ),
      ),
    );
  }
}

class _CreateDotDialog extends StatefulWidget {
  final DeTaiViewModel viewModel;

  const _CreateDotDialog({required this.viewModel});

  @override
  State<_CreateDotDialog> createState() => _CreateDotDialogState();
}

class _Milestone {
  final String key;
  final String label;
  final int daysOffset;

  const _Milestone(this.key, this.label, this.daysOffset);
}

class _CreateDotDialogState extends State<_CreateDotDialog> {
  static const _milestones = [
    _Milestone('ngayMoDangKy', 'Mở đăng ký', 0),
    _Milestone('hanDangKy', 'Hạn đăng ký', 30),
    _Milestone('hanNopThuyetMinh', 'Hạn nộp TM', 45),
    _Milestone('tuNgayChamDeCuong', 'Từ ngày chấm ĐC', 46),
    _Milestone('hanChamDeCuong', 'Hạn chấm ĐC', 65),
    _Milestone('hanNopBaoCao', 'Hạn nộp BC hoàn thành', 150),
    _Milestone('tuNgayChamNghiemThu', 'Từ ngày nghiệm thu', 155),
    _Milestone('hanChamNghiemThu', 'Hạn nghiệm thu', 180),
  ];

  late final TextEditingController _maCtrl;
  late final TextEditingController _tenCtrl;
  late final TextEditingController _moTaCtrl;
  late final Map<String, TextEditingController> _dateCtrls;
  String _maKhoa = '';

  String _fmtDate(DateTime d) =>
      '${d.year}-${d.month.toString().padLeft(2, '0')}-${d.day.toString().padLeft(2, '0')}';

  @override
  void initState() {
    super.initState();
    final now = DateTime.now();
    _maCtrl = TextEditingController(
      text: 'DOT${now.year}_${now.month.toString().padLeft(2, '0')}',
    );
    _tenCtrl = TextEditingController(
      text: 'Đợt NCKH sinh viên năm học ${now.year}-${now.year + 1}',
    );
    _moTaCtrl = TextEditingController(
      text: 'Triển khai theo Quy chế NCKH Trường ĐH Quy Nhơn',
    );
    _dateCtrls = {
      for (final m in _milestones)
        m.key: TextEditingController(
          text: _fmtDate(now.add(Duration(days: m.daysOffset))),
        ),
    };
  }

  @override
  void dispose() {
    _maCtrl.dispose();
    _tenCtrl.dispose();
    _moTaCtrl.dispose();
    for (final c in _dateCtrls.values) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> _submit() async {
    final ok = await widget.viewModel.taoDot({
      'maDot': _maCtrl.text.trim().toUpperCase(),
      'tenDot': _tenCtrl.text.trim(),
      'moTa': _moTaCtrl.text.trim(),
      'maKhoa': _maKhoa.isEmpty ? null : _maKhoa,
      'loaiDot': _maKhoa.isEmpty ? 'CAP_TRUONG' : 'CAP_KHOA',
      'trangThai': 'DANG_MO',
      for (final e in _dateCtrls.entries) e.key: e.value.text.trim(),
    });
    if (!mounted) return;
    if (ok) {
      Navigator.pop(context);
    } else {
      setState(() {});
    }
  }

  @override
  Widget build(BuildContext context) {
    return AlertDialog(
      title: const Text('Tạo Đợt NCKH mới'),
      content: SizedBox(
        width: 520,
        child: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Row(
                children: [
                  Expanded(
                    child: TextField(
                      controller: _maCtrl,
                      decoration: const InputDecoration(labelText: 'Mã đợt *'),
                    ),
                  ),
                  const SizedBox(width: 10),
                  Expanded(
                    child: KhoaDropdown(
                      khoaList: widget.viewModel.khoaList,
                      value: _maKhoa,
                      allLabel: 'Cấp Trường',
                      labelText: 'Phạm vi Khoa',
                      onChanged: (v) => setState(() => _maKhoa = v),
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 10),
              TextField(
                controller: _tenCtrl,
                decoration: const InputDecoration(labelText: 'Tên đợt NCKH *'),
              ),
              const SizedBox(height: 10),
              TextField(
                controller: _moTaCtrl,
                decoration: const InputDecoration(labelText: 'Mô tả kế hoạch'),
              ),
              const SizedBox(height: 12),
              const Align(
                alignment: Alignment.centerLeft,
                child: Text('Lịch trình 8 mốc:', style: QnuText.bold),
              ),
              const SizedBox(height: 8),
              for (int i = 0; i < _milestones.length; i += 2)
                Padding(
                  padding: const EdgeInsets.only(bottom: 8),
                  child: Row(
                    children: [
                      Expanded(
                        child: TextField(
                          controller: _dateCtrls[_milestones[i].key],
                          decoration: InputDecoration(
                            labelText: _milestones[i].label,
                          ),
                        ),
                      ),
                      const SizedBox(width: 8),
                      Expanded(
                        child: TextField(
                          controller: _dateCtrls[_milestones[i + 1].key],
                          decoration: InputDecoration(
                            labelText: _milestones[i + 1].label,
                          ),
                        ),
                      ),
                    ],
                  ),
                ),
              if (widget.viewModel.error != null) ...[
                const SizedBox(height: 6),
                MessageBanner(error: widget.viewModel.error),
              ],
            ],
          ),
        ),
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.pop(context),
          child: const Text('Hủy'),
        ),
        FilledButton(onPressed: _submit, child: const Text('Tạo & Mở đợt')),
      ],
    );
  }
}
