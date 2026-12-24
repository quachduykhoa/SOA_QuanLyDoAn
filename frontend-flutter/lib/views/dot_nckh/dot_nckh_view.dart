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
    widget.viewModel.initCatalog();
  }

  @override
  void dispose() {
    _searchCtrl.dispose();
    super.dispose();
  }

  void _openCreateDotDialog() {
    final user = widget.authViewModel.currentUser;
    if (user == null || !user.isManager) return;
    showDialog(
      context: context,
      builder: (_) => _CreateDotDialog(viewModel: widget.viewModel),
    );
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
    final user = widget.authViewModel.currentUser;
    final isManager = user != null && user.isManager;

    return ListenableBuilder(
      listenable: vm,
      builder: (context, _) => PageBox(
        maxWidth: 1120,
        subtitle: 'LỊCH TRÌNH NGHIÊN CỨU KHOA HỌC',
        title: 'QUẢN LÝ CÁC ĐỢT NCKH CẤP TRƯỜNG & CẤP KHOA',
        trailing: isManager
            ? FilledButton.icon(
                style: FilledButton.styleFrom(
                  backgroundColor: QnuColors.crimson,
                ),
                onPressed: _openCreateDotDialog,
                icon: const Icon(Icons.add),
                label: const Text('Tạo Đợt NCKH mới'),
              )
            : null,
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            MessageBanner(error: vm.error, success: vm.successMsg),
            _buildFilterBar(),
            _buildList(vm, isManager),
          ],
        ),
      ),
    );
  }

  Widget _buildFilterBar() {
    return Card(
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
              child: TextField(
                controller: _searchCtrl,
                decoration: InputDecoration(
                  hintText: 'Tìm mã đợt, tên đợt NCKH, khoa...',
                  prefixIcon: const Icon(Icons.search, size: 18),
                  suffixIcon: _query.isNotEmpty
                      ? IconButton(
                          icon: const Icon(Icons.clear, size: 16),
                          onPressed: () {
                            _searchCtrl.clear();
                            setState(() => _query = '');
                          },
                        )
                      : null,
                  border: const OutlineInputBorder(),
                  isDense: true,
                ),
                onChanged: (v) =>
                    setState(() => _query = v.trim().toLowerCase()),
              ),
            ),
            SizedBox(
              width: 190,
              child: DropdownButtonFormField<String>(
                initialValue: _statusFilter,
                isExpanded: true,
                decoration: const InputDecoration(
                  border: OutlineInputBorder(),
                  isDense: true,
                ),
                items: const [
                  DropdownMenuItem(value: '', child: Text('Tất cả trạng thái')),
                  DropdownMenuItem(value: 'DANG_MO', child: Text('Đang mở')),
                  DropdownMenuItem(value: 'CHUAN_BI', child: Text('Chuẩn bị')),
                  DropdownMenuItem(value: 'DONG', child: Text('Đã đóng')),
                ],
                onChanged: (v) => setState(() => _statusFilter = v ?? ''),
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildList(DeTaiViewModel vm, bool isManager) {
    final filtered = _filteredDots(vm.dotList);
    return switch ((vm.isLoading, filtered.isEmpty)) {
      (true, _) => const Center(
        child: Padding(
          padding: EdgeInsets.all(40),
          child: CircularProgressIndicator(),
        ),
      ),
      (false, true) => const Text(
        'Không có Đợt NCKH nào phù hợp điều kiện tìm kiếm.',
      ),
      (false, false) => Column(
        children: [for (final d in filtered) _buildDotCard(d, vm, isManager)],
      ),
    };
  }

  Widget _buildDotCard(DotNghienCuu d, DeTaiViewModel vm, bool isManager) {
    return Card(
      margin: const EdgeInsets.only(bottom: 10),
      child: Padding(
        padding: const EdgeInsets.all(14),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                Text(
                  d.maDot,
                  style: const TextStyle(
                    fontWeight: FontWeight.w800,
                    color: QnuColors.navy,
                  ),
                ),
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
            Text(
              d.tenDot,
              style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 15),
            ),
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
                  style: const TextStyle(fontSize: 12),
                ),
                Text(
                  '2. Thuyết minh: ${d.hanNopThuyetMinh}',
                  style: const TextStyle(fontSize: 12),
                ),
                Text(
                  '3. Chấm ĐC: ${d.tuNgayChamDeCuong} → ${d.hanChamDeCuong}',
                  style: const TextStyle(fontSize: 12),
                ),
                Text(
                  '4. Nộp BC: ${d.hanNopBaoCao}',
                  style: const TextStyle(fontSize: 12),
                ),
                Text(
                  '5. Nghiệm thu: ${d.tuNgayChamNghiemThu} → ${d.hanChamNghiemThu}',
                  style: const TextStyle(fontSize: 12),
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

class _CreateDotDialogState extends State<_CreateDotDialog> {
  late final TextEditingController _maCtrl;
  late final TextEditingController _tenCtrl;
  late final TextEditingController _moTaCtrl;
  late final TextEditingController _d1;
  late final TextEditingController _d2;
  late final TextEditingController _d3;
  late final TextEditingController _d4;
  late final TextEditingController _d5;
  late final TextEditingController _d6;
  late final TextEditingController _d7;
  late final TextEditingController _d8;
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
    _d1 = TextEditingController(text: _fmtDate(now));
    _d2 = TextEditingController(
      text: _fmtDate(now.add(const Duration(days: 30))),
    );
    _d3 = TextEditingController(
      text: _fmtDate(now.add(const Duration(days: 45))),
    );
    _d4 = TextEditingController(
      text: _fmtDate(now.add(const Duration(days: 46))),
    );
    _d5 = TextEditingController(
      text: _fmtDate(now.add(const Duration(days: 65))),
    );
    _d6 = TextEditingController(
      text: _fmtDate(now.add(const Duration(days: 150))),
    );
    _d7 = TextEditingController(
      text: _fmtDate(now.add(const Duration(days: 155))),
    );
    _d8 = TextEditingController(
      text: _fmtDate(now.add(const Duration(days: 180))),
    );
  }

  @override
  void dispose() {
    _maCtrl.dispose();
    _tenCtrl.dispose();
    _moTaCtrl.dispose();
    _d1.dispose();
    _d2.dispose();
    _d3.dispose();
    _d4.dispose();
    _d5.dispose();
    _d6.dispose();
    _d7.dispose();
    _d8.dispose();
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
      'ngayMoDangKy': _d1.text.trim(),
      'hanDangKy': _d2.text.trim(),
      'hanNopThuyetMinh': _d3.text.trim(),
      'tuNgayChamDeCuong': _d4.text.trim(),
      'hanChamDeCuong': _d5.text.trim(),
      'hanNopBaoCao': _d6.text.trim(),
      'tuNgayChamNghiemThu': _d7.text.trim(),
      'hanChamNghiemThu': _d8.text.trim(),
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
      title: const Text('Tạo Đợt NCKH mới (Lịch trình 8 mốc)'),
      content: SizedBox(
        width: 520,
        child: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              ..._buildFields(),
              if (widget.viewModel.error != null) ...[
                const SizedBox(height: 6),
                Text(
                  widget.viewModel.error!,
                  style: const TextStyle(
                    color: QnuColors.crimson,
                    fontSize: 12.5,
                  ),
                ),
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
        FilledButton(
          style: FilledButton.styleFrom(backgroundColor: QnuColors.navy),
          onPressed: _submit,
          child: const Text('Tạo & Mở đợt'),
        ),
      ],
    );
  }

  List<Widget> _buildFields() => [
    Row(
      children: [
        Expanded(
          child: TextField(
            controller: _maCtrl,
            decoration: const InputDecoration(
              labelText: 'Mã đợt *',
              border: OutlineInputBorder(),
              isDense: true,
            ),
          ),
        ),
        const SizedBox(width: 10),
        Expanded(
          child: KhoaDropdown(
            khoaList: widget.viewModel.khoaList,
            value: _maKhoa,
            allLabel: 'Cấp Trường (Toàn QNU)',
            labelText: 'Phạm vi Khoa',
            onChanged: (v) => setState(() => _maKhoa = v),
          ),
        ),
      ],
    ),
    const SizedBox(height: 10),
    TextField(
      controller: _tenCtrl,
      decoration: const InputDecoration(
        labelText: 'Tên đợt NCKH *',
        border: OutlineInputBorder(),
        isDense: true,
      ),
    ),
    const SizedBox(height: 10),
    TextField(
      controller: _moTaCtrl,
      decoration: const InputDecoration(
        labelText: 'Mô tả kế hoạch',
        border: OutlineInputBorder(),
        isDense: true,
      ),
    ),
    const SizedBox(height: 12),
    const Align(
      alignment: Alignment.centerLeft,
      child: Text(
        'Lịch trình 8 mốc (YYYY-MM-DD, đã điền sẵn thứ tự chuẩn):',
        style: TextStyle(
          fontSize: 12,
          fontWeight: FontWeight.w700,
          color: QnuColors.navy,
        ),
      ),
    ),
    const SizedBox(height: 8),
    _dateRow('Mở đăng ký', _d1, 'Hạn đăng ký', _d2),
    _dateRow('Hạn nộp TM', _d3, 'Từ ngày chấm ĐC', _d4),
    _dateRow('Hạn chấm ĐC', _d5, 'Hạn nộp BC hoàn thành', _d6),
    _dateRow('Từ ngày nghiệm thu', _d7, 'Hạn nghiệm thu', _d8),
  ];

  Widget _dateRow(
    String l1,
    TextEditingController c1,
    String l2,
    TextEditingController c2,
  ) {
    return Padding(
      padding: const EdgeInsets.only(bottom: 8),
      child: Row(
        children: [
          Expanded(
            child: TextField(
              controller: c1,
              decoration: InputDecoration(
                labelText: l1,
                border: const OutlineInputBorder(),
                isDense: true,
              ),
            ),
          ),
          const SizedBox(width: 8),
          Expanded(
            child: TextField(
              controller: c2,
              decoration: InputDecoration(
                labelText: l2,
                border: const OutlineInputBorder(),
                isDense: true,
              ),
            ),
          ),
        ],
      ),
    );
  }
}
