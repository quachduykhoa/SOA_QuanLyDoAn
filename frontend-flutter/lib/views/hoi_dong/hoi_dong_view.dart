import 'package:flutter/material.dart';

import '../../models/hoat_dong.dart';
import '../../viewmodels/auth_view_model.dart';
import '../../viewmodels/de_tai_view_model.dart';
import '../../viewmodels/nghiep_vu_view_model.dart';
import '../layout/qnu_theme.dart';
import '../widgets/common_widgets.dart';

class HoiDongView extends StatefulWidget {
  final NghiepVuViewModel viewModel;
  final AuthViewModel authViewModel;
  final DeTaiViewModel deTaiViewModel;

  const HoiDongView({
    super.key,
    required this.viewModel,
    required this.authViewModel,
    required this.deTaiViewModel,
  });

  @override
  State<HoiDongView> createState() => _HoiDongViewState();
}

class _HoiDongViewState extends State<HoiDongView> {
  final _maDeTaiCtrl = TextEditingController(text: 'DT01');
  final _diemCtrl = TextEditingController();
  final _nhanXetCtrl = TextEditingController();
  final _councilSearchCtrl = TextEditingController();
  String _councilQuery = '';
  String _loaiDiem = 'DE_CUONG';

  @override
  void initState() {
    super.initState();
    widget.viewModel.loadHoiDong();
    if (widget.deTaiViewModel.deTaiList.isEmpty) {
      widget.deTaiViewModel.initCatalog();
    }
  }

  @override
  void dispose() {
    _maDeTaiCtrl.dispose();
    _diemCtrl.dispose();
    _nhanXetCtrl.dispose();
    _councilSearchCtrl.dispose();
    super.dispose();
  }

  void _openCreateCouncilDialog() {
    final user = widget.authViewModel.currentUser;
    if (user == null || !user.isManager) return;
    showDialog(
      context: context,
      builder: (_) => _CreateCouncilDialog(
        viewModel: widget.viewModel,
        deTaiViewModel: widget.deTaiViewModel,
      ),
    );
  }

  void _openAssignMemberDialog(HoiDong hd) {
    final gvs = widget.viewModel.giangVienList;
    if (gvs.isEmpty) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
          content: Text(
            'Danh sách Giảng viên chưa tải xong, vui lòng thử lại.',
          ),
        ),
      );
      return;
    }
    String selectedMaGv = gvs.first.maGv;
    String vaiTro = 'PHAN_BIEN_1';

    showDialog(
      context: context,
      builder: (ctx) => StatefulBuilder(
        builder: (ctx, setLocal) => AlertDialog(
          title: Text('Phân công Giảng viên — ${hd.maHoiDong}'),
          content: SizedBox(
            width: 440,
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                DropdownButtonFormField<String>(
                  initialValue: selectedMaGv,
                  isExpanded: true,
                  decoration: const InputDecoration(
                    labelText: 'Chọn Giảng viên *',
                    border: OutlineInputBorder(),
                    isDense: true,
                  ),
                  items: gvs
                      .map(
                        (gv) => DropdownMenuItem(
                          value: gv.maGv,
                          child: Text(
                            '${gv.maGv} — ${gv.hoTen} (${gv.khoa})',
                            overflow: TextOverflow.ellipsis,
                          ),
                        ),
                      )
                      .toList(),
                  onChanged: (v) =>
                      setLocal(() => selectedMaGv = v ?? selectedMaGv),
                ),
                const SizedBox(height: 10),
                DropdownButtonFormField<String>(
                  initialValue: vaiTro,
                  decoration: const InputDecoration(
                    labelText: 'Vai trò trong Hội đồng',
                    border: OutlineInputBorder(),
                    isDense: true,
                  ),
                  items: const [
                    DropdownMenuItem(
                      value: 'CHU_TICH',
                      child: Text('Chủ tịch Hội đồng'),
                    ),
                    DropdownMenuItem(
                      value: 'PHAN_BIEN_1',
                      child: Text('Ủy viên Phản biện 1'),
                    ),
                    DropdownMenuItem(
                      value: 'PHAN_BIEN_2',
                      child: Text('Ủy viên Phản biện 2'),
                    ),
                    DropdownMenuItem(
                      value: 'THU_KY',
                      child: Text('Thư ký Hội đồng'),
                    ),
                    DropdownMenuItem(value: 'UY_VIEN', child: Text('Ủy viên')),
                  ],
                  onChanged: (v) => setLocal(() => vaiTro = v ?? 'PHAN_BIEN_1'),
                ),
              ],
            ),
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(ctx),
              child: const Text('Hủy'),
            ),
            FilledButton(
              style: FilledButton.styleFrom(backgroundColor: QnuColors.navy),
              onPressed: () async {
                final gv = gvs.firstWhere(
                  (g) => g.maGv == selectedMaGv,
                  orElse: () => GiangVien(
                    maGv: selectedMaGv,
                    hoTen: selectedMaGv,
                    email: '',
                    hocVi: '',
                    khoa: '',
                    boMon: '',
                    huongNghienCuu: '',
                  ),
                );
                final ok = await widget.viewModel.phanCongGiangVien(
                  hd.maHoiDong,
                  gv.maGv,
                  gv.hoTen,
                  vaiTro,
                );
                if (ok && ctx.mounted) Navigator.pop(ctx);
              },
              child: const Text('Phân công'),
            ),
          ],
        ),
      ),
    );
  }

  void _openAssignTopicDialog(HoiDong hd) {
    final allTopics = widget.deTaiViewModel.deTaiList;
    final candidates = allTopics.where((dt) {
      if (hd.loaiHoiDong == 'DE_CUONG') return dt.trangThai == 'CHO_DUYET';
      return dt.trangThai == 'CHO_NGHIEM_THU' ||
          dt.trangThai == 'DANG_THUC_HIEN' ||
          dt.trangThai == 'DA_DUYET';
    }).toList();
    final list = candidates.isNotEmpty ? candidates : allTopics;
    String selectedMa = list.isNotEmpty ? list.first.maDeTai : '';

    showDialog(
      context: context,
      builder: (ctx) => StatefulBuilder(
        builder: (ctx, setLocal) => AlertDialog(
          title: Text('Gán Đề tài cho ${hd.maHoiDong} (${hd.loaiHoiDong})'),
          content: SizedBox(
            width: 480,
            child: list.isEmpty
                ? const Text(
                    'Không có đề tài phù hợp trong danh sách hiện tại.',
                  )
                : DropdownButtonFormField<String>(
                    initialValue: selectedMa,
                    isExpanded: true,
                    decoration: const InputDecoration(
                      labelText: 'Chọn đề tài cần thẩm định / bảo vệ',
                      border: OutlineInputBorder(),
                    ),
                    items: list
                        .map(
                          (dt) => DropdownMenuItem(
                            value: dt.maDeTai,
                            child: Text(
                              '${dt.maDeTai} [${dt.trangThai}] — ${dt.tenDeTai}',
                              overflow: TextOverflow.ellipsis,
                            ),
                          ),
                        )
                        .toList(),
                    onChanged: (v) =>
                        setLocal(() => selectedMa = v ?? selectedMa),
                  ),
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(ctx),
              child: const Text('Hủy'),
            ),
            if (list.isNotEmpty)
              FilledButton(
                style: FilledButton.styleFrom(backgroundColor: QnuColors.navy),
                onPressed: () async {
                  final dt = list.firstWhere((d) => d.maDeTai == selectedMa);
                  final ok = await widget.viewModel.ganDeTaiHoiDong(
                    hd.maHoiDong,
                    dt.maDeTai,
                    dt.tenDeTai,
                  );
                  if (ok && ctx.mounted) Navigator.pop(ctx);
                },
                child: const Text('Gán đề tài'),
              ),
          ],
        ),
      ),
    );
  }

  Future<void> _submitGrade() async {
    final score = double.tryParse(_diemCtrl.text.trim().replaceAll(',', '.'));
    if (score == null || score < 0 || score > 10) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
          content: Text('Vui lòng nhập điểm hợp lệ từ 0.0 đến 10.0'),
        ),
      );
      return;
    }
    final ok = await widget.viewModel.nhapDiem(
      maDeTai: _maDeTaiCtrl.text.trim().toUpperCase(),
      loaiDiem: _loaiDiem,
      diemSo: score,
      nhanXet: _nhanXetCtrl.text.trim(),
    );
    if (ok) {
      _diemCtrl.clear();
      _nhanXetCtrl.clear();
    }
  }

  List<HoiDong> _filteredCouncils(List<HoiDong> list) {
    final q = _councilQuery.trim().toLowerCase();
    if (q.isEmpty) return list;
    return list.where((hd) {
      final matchBase =
          hd.maHoiDong.toLowerCase().contains(q) ||
          hd.tenHoiDong.toLowerCase().contains(q) ||
          hd.diaDiem.toLowerCase().contains(q) ||
          (hd.maKhoa?.toLowerCase().contains(q) ?? false);
      final matchTopics = hd.deTai.any(
        (dt) => '${dt['maDeTai'] ?? ''}'.toLowerCase().contains(q),
      );
      return matchBase || matchTopics;
    }).toList();
  }

  @override
  Widget build(BuildContext context) {
    final vm = widget.viewModel;
    final user = widget.authViewModel.currentUser;
    final isManager = user?.isManager ?? false;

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
                onPressed: _openCreateCouncilDialog,
                icon: const Icon(Icons.add),
                label: const Text('Lập Hội đồng mới'),
              )
            : null,
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            const TabBar(
              labelColor: QnuColors.navy,
              indicatorColor: QnuColors.navy,
              tabs: [
                Tab(text: 'Quản lý Hội đồng'),
                Tab(text: 'Tra cứu & Chấm điểm'),
              ],
            ),
            const SizedBox(height: 10),
            ListenableBuilder(
              listenable: vm,
              builder: (context, _) => Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  MessageBanner(error: vm.error, success: vm.successMsg),
                  SizedBox(
                    height: 540,
                    child: TabBarView(
                      children: [
                        _buildCouncils(vm, isManager),
                        _buildGrading(vm, user?.isLecturer ?? false),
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
      children: [
        Padding(
          padding: const EdgeInsets.only(bottom: 10),
          child: TextField(
            controller: _councilSearchCtrl,
            decoration: InputDecoration(
              hintText: 'Tìm mã hội đồng, tên hội đồng, khoa, mã đề tài...',
              prefixIcon: const Icon(Icons.search, size: 18),
              suffixIcon: _councilQuery.isNotEmpty
                  ? IconButton(
                      icon: const Icon(Icons.clear, size: 18),
                      onPressed: () {
                        _councilSearchCtrl.clear();
                        setState(() => _councilQuery = '');
                      },
                    )
                  : null,
              border: const OutlineInputBorder(),
              isDense: true,
            ),
            onChanged: (v) => setState(() => _councilQuery = v),
          ),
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
              itemBuilder: (_, i) =>
                  _buildCouncilCard(filtered[i], vm, isManager),
            ),
          },
        ),
      ],
    );
  }

  Widget _buildCouncilCard(HoiDong hd, NghiepVuViewModel vm, bool isManager) {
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
                  hd.maHoiDong,
                  style: const TextStyle(
                    fontWeight: FontWeight.w800,
                    color: QnuColors.navy,
                  ),
                ),
                const SizedBox(width: 8),
                statusBadge(hd.loaiHoiDong),
                if (hd.maKhoa != null) ...[
                  const SizedBox(width: 8),
                  Chip(
                    label: Text(
                      'Khoa ${hd.maKhoa}',
                      style: const TextStyle(fontSize: 11),
                    ),
                    visualDensity: VisualDensity.compact,
                  ),
                ],
                const Spacer(),
                if (isManager) ...[
                  OutlinedButton.icon(
                    onPressed: () => _openAssignMemberDialog(hd),
                    icon: const Icon(Icons.person_add_alt_1, size: 16),
                    label: const Text('Thêm GV'),
                  ),
                  const SizedBox(width: 6),
                  FilledButton.icon(
                    style: FilledButton.styleFrom(
                      backgroundColor: QnuColors.navy,
                    ),
                    onPressed: () => _openAssignTopicDialog(hd),
                    icon: const Icon(Icons.assignment_add, size: 16),
                    label: const Text('Gán đề tài'),
                  ),
                ],
              ],
            ),
            const SizedBox(height: 6),
            Text(
              hd.tenHoiDong,
              style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 15),
            ),
            Text(
              'Ngày họp: ${hd.ngayHop} • Địa điểm: ${hd.diaDiem}',
              style: const TextStyle(fontSize: 12, color: QnuColors.textMuted),
            ),
            const SizedBox(height: 8),
            _buildCouncilMembers(hd, vm, isManager),
            const SizedBox(height: 6),
            _buildCouncilTopics(hd, vm, isManager),
          ],
        ),
      ),
    );
  }

  Widget _buildCouncilMembers(
    HoiDong hd,
    NghiepVuViewModel vm,
    bool isManager,
  ) {
    return Wrap(
      spacing: 6,
      runSpacing: 4,
      children: [
        const Text(
          'Thành viên:',
          style: TextStyle(fontSize: 12, fontWeight: FontWeight.w600),
        ),
        for (final tv in hd.thanhVien)
          InputChip(
            label: Text(
              '${tv['tenGv'] ?? tv['maGv']} (${tv['vaiTro']})',
              style: const TextStyle(fontSize: 11),
            ),
            visualDensity: VisualDensity.compact,
            onDeleted: isManager && tv['id'] != null
                ? () => vm.xoaThanhVienHoiDong(
                    hd.maHoiDong,
                    (tv['id'] as num).toInt(),
                  )
                : null,
          ),
      ],
    );
  }

  Widget _buildCouncilTopics(HoiDong hd, NghiepVuViewModel vm, bool isManager) {
    return Wrap(
      spacing: 6,
      runSpacing: 4,
      children: [
        const Text(
          'Đề tài phân công:',
          style: TextStyle(fontSize: 12, fontWeight: FontWeight.w600),
        ),
        for (final dt in hd.deTai)
          InputChip(
            label: Text(
              '${dt['maDeTai']}',
              style: const TextStyle(fontSize: 11, color: QnuColors.navy),
            ),
            visualDensity: VisualDensity.compact,
            onDeleted: isManager && dt['id'] != null
                ? () =>
                      vm.goDeTaiHoiDong(hd.maHoiDong, (dt['id'] as num).toInt())
                : null,
          ),
      ],
    );
  }

  Widget _buildGrading(NghiepVuViewModel vm, bool isLecturer) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Row(
          children: [
            SizedBox(
              width: 180,
              child: TextField(
                controller: _maDeTaiCtrl,
                decoration: const InputDecoration(
                  labelText: 'Mã đề tài',
                  border: OutlineInputBorder(),
                  isDense: true,
                ),
              ),
            ),
            const SizedBox(width: 10),
            FilledButton(
              onPressed: () =>
                  vm.loadDiem(_maDeTaiCtrl.text.trim().toUpperCase()),
              style: FilledButton.styleFrom(backgroundColor: QnuColors.navy),
              child: const Text('Xem phiếu điểm'),
            ),
          ],
        ),
        const SizedBox(height: 10),
        if (isLecturer) _buildGradeForm(),
        Expanded(child: _buildScoreList(vm)),
      ],
    );
  }

  Widget _buildGradeForm() {
    return Card(
      margin: const EdgeInsets.symmetric(vertical: 8),
      child: Padding(
        padding: const EdgeInsets.all(12),
        child: Wrap(
          spacing: 10,
          runSpacing: 8,
          crossAxisAlignment: WrapCrossAlignment.center,
          children: [
            DropdownButton<String>(
              value: _loaiDiem,
              items: const [
                DropdownMenuItem(value: 'DE_CUONG', child: Text('Đề cương')),
                DropdownMenuItem(value: 'BAO_VE', child: Text('Bảo vệ')),
              ],
              onChanged: (v) => setState(() => _loaiDiem = v ?? 'DE_CUONG'),
            ),
            SizedBox(
              width: 110,
              child: TextField(
                controller: _diemCtrl,
                keyboardType: TextInputType.number,
                decoration: const InputDecoration(
                  labelText: 'Điểm (0-10)',
                  border: OutlineInputBorder(),
                  isDense: true,
                ),
              ),
            ),
            SizedBox(
              width: 240,
              child: TextField(
                controller: _nhanXetCtrl,
                decoration: const InputDecoration(
                  labelText: 'Nhận xét hội đồng',
                  border: OutlineInputBorder(),
                  isDense: true,
                ),
              ),
            ),
            FilledButton(
              style: FilledButton.styleFrom(backgroundColor: QnuColors.crimson),
              onPressed: _submitGrade,
              child: const Text('Lưu điểm'),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildScoreList(NghiepVuViewModel vm) {
    if (vm.diemList.isEmpty) {
      return const Center(
        child: Text('Nhập mã đề tài (VD: DT01) rồi bấm "Xem phiếu điểm".'),
      );
    }
    return ListView.builder(
      itemCount: vm.diemList.length,
      itemBuilder: (_, i) {
        final d = vm.diemList[i];
        return Card(
          child: ListTile(
            leading: CircleAvatar(
              backgroundColor: QnuColors.navy,
              child: Text(
                '${d.diemSo}',
                style: const TextStyle(color: Colors.white, fontSize: 12),
              ),
            ),
            title: Text('${d.tenGv} (${d.maGv}) — ${d.loaiDiem}'),
            subtitle: Text(d.nhanXet.isEmpty ? 'Không có nhận xét' : d.nhanXet),
          ),
        );
      },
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
  late final TextEditingController _maCtrl;
  final _tenCtrl = TextEditingController();
  final _diaDiemCtrl = TextEditingController(
    text: 'Phòng Hội thảo A1 — Trường ĐH Quy Nhơn',
  );
  late final TextEditingController _ngayCtrl;
  String _loai = 'DE_CUONG';
  late String _maKhoa;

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
    final ok = await widget.viewModel.taoHoiDong({
      'maHoiDong': _maCtrl.text.trim().toUpperCase(),
      'tenHoiDong': _tenCtrl.text.trim(),
      'loaiHoiDong': _loai,
      'maKhoa': _maKhoa,
      'maDot': widget.deTaiViewModel.activeDot?.maDot,
      'ngayHop': _ngayCtrl.text.trim(),
      'diaDiem': _diaDiemCtrl.text.trim(),
    });
    if (ok && mounted) Navigator.pop(context);
  }

  @override
  Widget build(BuildContext context) {
    final khoaList = widget.deTaiViewModel.khoaList;
    return AlertDialog(
      title: const Text('Thành lập Hội đồng Khoa học mới'),
      content: SizedBox(
        width: 460,
        child: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              TextField(
                controller: _maCtrl,
                decoration: const InputDecoration(
                  labelText: 'Mã Hội đồng *',
                  border: OutlineInputBorder(),
                  isDense: true,
                ),
              ),
              const SizedBox(height: 10),
              TextField(
                controller: _tenCtrl,
                decoration: const InputDecoration(
                  labelText: 'Tên Hội đồng *',
                  hintText: 'VD: Hội đồng Thẩm định Đề cương CNTT đợt 1',
                  border: OutlineInputBorder(),
                  isDense: true,
                ),
              ),
              const SizedBox(height: 10),
              DropdownButtonFormField<String>(
                initialValue: _loai,
                decoration: const InputDecoration(
                  labelText: 'Loại Hội đồng *',
                  border: OutlineInputBorder(),
                  isDense: true,
                ),
                items: const [
                  DropdownMenuItem(
                    value: 'DE_CUONG',
                    child: Text('Hội đồng Xét duyệt Đề cương (DE_CUONG)'),
                  ),
                  DropdownMenuItem(
                    value: 'BAO_VE_CHINH_THUC',
                    child: Text(
                      'Hội đồng Bảo vệ & Nghiệm thu (BAO_VE_CHINH_THUC)',
                    ),
                  ),
                ],
                onChanged: (v) => setState(() => _loai = v ?? 'DE_CUONG'),
              ),
              const SizedBox(height: 10),
              if (khoaList.isNotEmpty) ...[
                KhoaDropdown(
                  khoaList: khoaList,
                  value: _maKhoa,
                  labelText: 'Khoa phụ trách',
                  onChanged: (v) => setState(() => _maKhoa = v),
                ),
                const SizedBox(height: 10),
              ],
              Row(
                children: [
                  Expanded(
                    child: TextField(
                      controller: _ngayCtrl,
                      decoration: const InputDecoration(
                        labelText: 'Ngày họp (YYYY-MM-DD)',
                        border: OutlineInputBorder(),
                        isDense: true,
                      ),
                    ),
                  ),
                  const SizedBox(width: 8),
                  Expanded(
                    child: TextField(
                      controller: _diaDiemCtrl,
                      decoration: const InputDecoration(
                        labelText: 'Địa điểm',
                        border: OutlineInputBorder(),
                        isDense: true,
                      ),
                    ),
                  ),
                ],
              ),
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
          child: const Text('Thành lập'),
        ),
      ],
    );
  }
}
