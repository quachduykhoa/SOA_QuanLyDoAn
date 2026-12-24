import 'package:flutter/material.dart';

import '../../models/auth_user.dart';
import '../../models/de_tai.dart';
import '../../models/hoat_dong.dart';
import '../../viewmodels/auth_view_model.dart';
import '../../viewmodels/de_tai_view_model.dart';
import '../../viewmodels/nghiep_vu_view_model.dart';
import '../layout/qnu_theme.dart';
import '../widgets/common_widgets.dart';

void showCreateDeTaiDialog({
  required BuildContext context,
  required DeTaiViewModel viewModel,
  required AuthViewModel authViewModel,
}) {
  final user = authViewModel.currentUser;
  if (user == null) return;
  showDialog(
    context: context,
    builder: (_) => _CreateDeTaiDialog(viewModel: viewModel, user: user),
  );
}

Future<void> showTopicControlDialog({
  required BuildContext context,
  required DeTai dt,
  required DeTaiViewModel viewModel,
  required AuthViewModel authViewModel,
  NghiepVuViewModel? nghiepVuViewModel,
  void Function(String tab)? onNavigateTab,
}) async {
  final user = authViewModel.currentUser;
  if (user == null) return;
  await showDialog(
    context: context,
    builder: (_) => _TopicDetailDialog(
      dt: dt,
      user: user,
      viewModel: viewModel,
      nghiepVuViewModel: nghiepVuViewModel,
      onNavigateTab: onNavigateTab,
    ),
  );
}

class _CreateDeTaiDialog extends StatefulWidget {
  final DeTaiViewModel viewModel;
  final AuthUser user;

  const _CreateDeTaiDialog({required this.viewModel, required this.user});

  @override
  State<_CreateDeTaiDialog> createState() => _CreateDeTaiDialogState();
}

class _CreateDeTaiDialogState extends State<_CreateDeTaiDialog> {
  static const _linhVucList = [
    'Công nghệ thông tin',
    'Toán học và Thống kê',
    'Kỹ thuật và Công nghệ',
    'Khoa học Tự nhiên',
    'Kinh tế và Kế toán',
    'Tài chính - Quản trị kinh doanh',
    'Luật và Quản lý Nhà nước',
    'Ngôn ngữ và Văn hóa',
    'Khoa học Giáo dục & Sư phạm',
    'Khoa học Xã hội và Nhân văn',
  ];

  final _formKey = GlobalKey<FormState>();
  final _tenCtrl = TextEditingController();
  final _moTaCtrl = TextEditingController();
  late final TextEditingController _gvCtrl;
  late final TextEditingController _tenGvCtrl;
  late final TextEditingController _svCtrl;

  String _linhVuc = 'Công nghệ thông tin';
  late String _maKhoa;
  String _loaiDeTai = 'SINH_VIEN';
  Map<String, dynamic>? _dupResult;
  String? _dialogErr;
  bool _checkingDup = false;

  @override
  void initState() {
    super.initState();
    final user = widget.user;
    _gvCtrl = TextEditingController(
      text: user.isLecturer ? user.maDinhDanh : 'GV004',
    );
    _tenGvCtrl = TextEditingController(
      text: user.isLecturer ? user.hoTen : 'ThS. Phạm Quốc Bảo',
    );
    _svCtrl = TextEditingController(
      text: user.isStudent ? user.maDinhDanh : '',
    );
    _maKhoa = user.maKhoa ?? 'CNTT';
  }

  @override
  void dispose() {
    _tenCtrl.dispose();
    _moTaCtrl.dispose();
    _gvCtrl.dispose();
    _tenGvCtrl.dispose();
    _svCtrl.dispose();
    super.dispose();
  }

  Future<void> _checkDuplicate() async {
    if (_tenCtrl.text.trim().isEmpty) {
      setState(
        () => _dialogErr = 'Vui lòng nhập tên đề tài trước khi kiểm tra trùng.',
      );
      return;
    }
    setState(() {
      _checkingDup = true;
      _dialogErr = null;
    });
    try {
      final res = await widget.viewModel.kiemTraTrung(
        _tenCtrl.text.trim(),
        _moTaCtrl.text.trim(),
      );
      if (mounted) setState(() => _dupResult = res);
    } catch (e) {
      if (mounted) setState(() => _dialogErr = e.toString());
    } finally {
      if (mounted) setState(() => _checkingDup = false);
    }
  }

  Future<void> _submit() async {
    if (!(_formKey.currentState?.validate() ?? false)) return;
    setState(() => _dialogErr = null);
    final ok = await widget.viewModel.taoDeTai({
      'tenDeTai': _tenCtrl.text.trim(),
      'moTa': _moTaCtrl.text.trim(),
      'linhVuc': _linhVuc,
      'loaiDeTai': _loaiDeTai,
      'maKhoa': _maKhoa,
      'maSvChuNhiem': _svCtrl.text.trim(),
      'maGvhd': _gvCtrl.text.trim(),
      'tenGvhd': _tenGvCtrl.text.trim(),
      'kinhPhiDuKien': 15000000,
      'soLuongToiDa': 5,
    });
    if (!mounted) return;
    if (ok) {
      Navigator.pop(context);
    } else {
      setState(
        () => _dialogErr = widget.viewModel.error ?? 'Không thể tạo đề tài.',
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    return AlertDialog(
      title: const Text('Đề xuất / Tạo mới Đề tài NCKH'),
      content: SizedBox(
        width: 480,
        child: Form(
          key: _formKey,
          child: SingleChildScrollView(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                ..._buildFields(),
                const SizedBox(height: 10),
                Align(
                  alignment: Alignment.centerLeft,
                  child: OutlinedButton.icon(
                    icon: const Icon(Icons.fact_check_outlined, size: 18),
                    label: Text(
                      _checkingDup
                          ? 'Đang đối chiếu...'
                          : 'Kiểm tra trùng các năm trước',
                    ),
                    onPressed: _checkingDup ? null : _checkDuplicate,
                  ),
                ),
                if (_dialogErr != null) ...[
                  const SizedBox(height: 8),
                  MessageBanner(error: _dialogErr),
                ],
                if (_dupResult != null) ...[
                  const SizedBox(height: 8),
                  _buildDuplicateBox(_dupResult!),
                ],
              ],
            ),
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
          onPressed: (_dupResult?['biChan'] == true) ? null : _submit,
          child: const Text('Lưu đề tài'),
        ),
      ],
    );
  }

  List<Widget> _buildFields() {
    final user = widget.user;
    return [
      TextFormField(
        controller: _tenCtrl,
        decoration: const InputDecoration(
          labelText: 'Tên đề tài *',
          border: OutlineInputBorder(),
        ),
        validator: (v) =>
            (v == null || v.trim().isEmpty) ? 'Bắt buộc nhập tên đề tài' : null,
      ),
      const SizedBox(height: 10),
      TextFormField(
        controller: _moTaCtrl,
        maxLines: 2,
        decoration: const InputDecoration(
          labelText: 'Mô tả mục tiêu nghiên cứu *',
          border: OutlineInputBorder(),
        ),
        validator: (v) =>
            (v == null || v.trim().isEmpty) ? 'Bắt buộc nhập mô tả' : null,
      ),
      const SizedBox(height: 10),
      if (!user.isStudent) ...[
        DropdownButtonFormField<String>(
          initialValue: _loaiDeTai,
          decoration: const InputDecoration(
            labelText: 'Loại đề tài',
            border: OutlineInputBorder(),
          ),
          items: const [
            DropdownMenuItem(
              value: 'SINH_VIEN',
              child: Text('NCKH Sinh viên (GV mở kêu gọi SV)'),
            ),
            DropdownMenuItem(
              value: 'GIANG_VIEN',
              child: Text('NCKH Cấp cơ sở Giảng viên'),
            ),
          ],
          onChanged: (v) => setState(() => _loaiDeTai = v ?? 'SINH_VIEN'),
        ),
        const SizedBox(height: 10),
      ],
      TextFormField(
        controller: _svCtrl,
        readOnly: user.isStudent,
        decoration: InputDecoration(
          labelText: 'Mã SV chủ nhiệm',
          hintText: user.isLecturer
              ? 'Để trống nếu kêu gọi SV đăng ký'
              : 'VD: SV001',
          border: const OutlineInputBorder(),
        ),
      ),
      const SizedBox(height: 10),
      Row(
        children: [
          Expanded(
            child: TextFormField(
              controller: _gvCtrl,
              readOnly: user.isLecturer,
              decoration: const InputDecoration(
                labelText: 'Mã GVHD *',
                border: OutlineInputBorder(),
              ),
            ),
          ),
          const SizedBox(width: 8),
          Expanded(
            child: TextFormField(
              controller: _tenGvCtrl,
              readOnly: user.isLecturer,
              decoration: const InputDecoration(
                labelText: 'Tên GVHD *',
                border: OutlineInputBorder(),
              ),
            ),
          ),
        ],
      ),
      const SizedBox(height: 10),
      if (widget.viewModel.khoaList.isNotEmpty) ...[
        KhoaDropdown(
          khoaList: widget.viewModel.khoaList,
          value: _maKhoa,
          labelText: 'Khoa quản lý',
          isDense: false,
          onChanged: (v) => setState(() => _maKhoa = v),
        ),
        const SizedBox(height: 10),
      ],
      DropdownButtonFormField<String>(
        initialValue: _linhVuc,
        decoration: const InputDecoration(
          labelText: 'Lĩnh vực nghiên cứu *',
          border: OutlineInputBorder(),
        ),
        items: _linhVucList
            .map((lv) => DropdownMenuItem(value: lv, child: Text(lv)))
            .toList(),
        onChanged: (v) => setState(() => _linhVuc = v ?? _linhVuc),
      ),
    ];
  }

  Widget _buildDuplicateBox(Map<String, dynamic> dup) {
    final mucDo = dup['mucDo'];
    final (bg, border) = switch (mucDo) {
      'TRUNG_LAP_CAO' => (const Color(0xFFFEF2F2), QnuColors.crimson),
      'CANH_BAO_KE_THUA' => (const Color(0xFFFFFBEB), const Color(0xFFF59E0B)),
      _ => (const Color(0xFFECFDF5), const Color(0xFF10B981)),
    };
    final matches = (dup['danhSachTrung'] as List? ?? []).take(3);

    return Container(
      width: double.infinity,
      padding: const EdgeInsets.all(10),
      decoration: BoxDecoration(
        color: bg,
        borderRadius: BorderRadius.circular(8),
        border: Border.all(color: border),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            '$mucDo — Cao nhất: ${dup['tyLeCaoNhat']}%',
            style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 12),
          ),
          Text(
            '${dup['thongDiep'] ?? ''}',
            style: const TextStyle(fontSize: 12),
          ),
          for (final m in matches)
            Text(
              '• ${m['maDeTai']} (${m['maDot'] ?? 'N/A'} · ${m['maKhoa'] ?? 'QNU'}): ${m['tenDeTai']} (${m['tyLeTrung']}%)',
              style: const TextStyle(fontSize: 11),
            ),
        ],
      ),
    );
  }
}

class _TopicDetailDialog extends StatefulWidget {
  final DeTai dt;
  final AuthUser user;
  final DeTaiViewModel viewModel;
  final NghiepVuViewModel? nghiepVuViewModel;
  final void Function(String tab)? onNavigateTab;

  const _TopicDetailDialog({
    required this.dt,
    required this.user,
    required this.viewModel,
    this.nghiepVuViewModel,
    this.onNavigateTab,
  });

  @override
  State<_TopicDetailDialog> createState() => _TopicDetailDialogState();
}

class _TopicDetailDialogState extends State<_TopicDetailDialog> {
  final _rejectCtrl = TextEditingController();
  Map<String, dynamic> _hoSo = {};
  List<HoiDong> _councils = [];
  List<DiemPhieu> _scores = [];
  String? _dialogErr;

  @override
  void initState() {
    super.initState();
    _loadData();
  }

  @override
  void dispose() {
    _rejectCtrl.dispose();
    super.dispose();
  }

  Future<void> _loadData() async {
    final results = await Future.wait([
      widget.viewModel
          .getHoSoStatus(widget.dt.maDeTai)
          .catchError((_) => <String, dynamic>{}),
      widget.nghiepVuViewModel?.loadTopicEvaluation(widget.dt.maDeTai) ??
          Future.value((councils: <HoiDong>[], scores: <DiemPhieu>[])),
    ]);
    if (!mounted) return;
    final eval =
        results[1] as ({List<HoiDong> councils, List<DiemPhieu> scores});
    setState(() {
      _hoSo = results[0] as Map<String, dynamic>;
      _councils = eval.councils;
      _scores = eval.scores;
    });
  }

  Future<void> _runAction(Future<bool> Function() fn) async {
    setState(() => _dialogErr = null);
    final ok = await fn();
    if (!mounted) return;
    if (ok) {
      Navigator.pop(context);
    } else {
      setState(
        () =>
            _dialogErr = widget.viewModel.error ?? 'Thao tác không thành công.',
      );
    }
  }

  int _stageIndex(String status) => switch (status) {
    'CHO_DUYET' => 1,
    'DA_DUYET' || 'DANG_THUC_HIEN' => 2,
    'CHO_NGHIEM_THU' => 3,
    'DA_NGHIEM_THU' => 4,
    _ => 0,
  };

  bool get _isAdvisorOrManager =>
      widget.user.isManager ||
      (widget.user.isLecturer && widget.user.maDinhDanh == widget.dt.maGvhd);

  bool get _isOwnerOrAdvisor =>
      _isAdvisorOrManager ||
      (widget.user.isStudent &&
          widget.user.maDinhDanh == widget.dt.maSvChuNhiem);

  bool get _canReviewCouncil =>
      widget.user.isManager ||
      (widget.user.isLecturer && widget.user.maDinhDanh != widget.dt.maGvhd);

  bool get _isFinished =>
      widget.dt.trangThai == 'DA_NGHIEM_THU' ||
      widget.dt.trangThai == 'DA_HUY' ||
      widget.dt.trangThai == 'TU_CHOI';

  @override
  Widget build(BuildContext context) {
    final dt = widget.dt;
    return AlertDialog(
      title: Text('Điều hành Đề tài ${dt.maDeTai} (${dt.maKhoa})'),
      content: SizedBox(
        width: 560,
        child: SingleChildScrollView(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            mainAxisSize: MainAxisSize.min,
            children: [
              Text(
                dt.tenDeTai,
                style: const TextStyle(
                  fontWeight: FontWeight.w700,
                  fontSize: 15,
                ),
              ),
              const SizedBox(height: 4),
              Row(
                children: [
                  statusBadge(dt.trangThai),
                  const SizedBox(width: 8),
                  Text(
                    'GVHD: ${dt.tenGvhd} • Đợt: ${dt.maDot ?? 'N/A'}',
                    style: const TextStyle(
                      fontSize: 12,
                      color: QnuColors.textMuted,
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 12),
              _buildStepper(_stageIndex(dt.trangThai)),
              const SizedBox(height: 12),
              _buildChecklist(),
              if (_dialogErr != null) ...[
                const SizedBox(height: 10),
                MessageBanner(error: _dialogErr),
              ],
              if (_isAdvisorOrManager &&
                  !_isFinished &&
                  dt.thanhVienList.isNotEmpty)
                _buildMembers(),
              if (_isOwnerOrAdvisor && dt.dangKyChoDuyetList.isNotEmpty)
                _buildPendingRequests(),
              _buildActions(),
            ],
          ),
        ),
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.pop(context),
          child: const Text('Đóng'),
        ),
      ],
    );
  }

  Widget _buildStepper(int stage) {
    const steps = [
      (1, '1. Duyệt ĐC'),
      (2, '2. Triển khai'),
      (3, '3. Chờ NT'),
      (4, '4. Nghiệm thu'),
    ];
    return Wrap(
      spacing: 6,
      runSpacing: 6,
      children: [
        for (final (idx, label) in steps)
          Chip(
            label: Text(
              label,
              style: TextStyle(
                fontSize: 11,
                color: stage >= idx ? Colors.white : QnuColors.textMuted,
              ),
            ),
            backgroundColor: stage >= idx
                ? QnuColors.navy
                : const Color(0xFFE2E8F0),
            visualDensity: VisualDensity.compact,
          ),
      ],
    );
  }

  Widget _buildChecklist() {
    final dt = widget.dt;
    final hasTm = _hoSo['hasThuyetMinh'] == true;
    final hasBc = _hoSo['hasBaoCaoNghiemThu'] == true;
    final hasHdDc = _councils.any(
      (h) =>
          h.loaiHoiDong == 'DE_CUONG' &&
          h.deTai.any((p) => p['maDeTai'] == dt.maDeTai),
    );
    final hasHdBv = _councils.any(
      (h) =>
          h.loaiHoiDong == 'BAO_VE_CHINH_THUC' &&
          h.deTai.any((p) => p['maDeTai'] == dt.maDeTai),
    );
    final dcScores = _scores
        .where((s) => s.loaiDiem == 'DE_CUONG' && s.maGv != dt.maGvhd)
        .toList();
    final bvScores = _scores
        .where((s) => s.loaiDiem == 'BAO_VE' && s.maGv != dt.maGvhd)
        .toList();
    final dcAvg = dcScores.isEmpty
        ? 0.0
        : dcScores.map((s) => s.diemSo).reduce((a, b) => a + b) /
              dcScores.length;
    final bvAvg = bvScores.isEmpty
        ? 0.0
        : bvScores.map((s) => s.diemSo).reduce((a, b) => a + b) /
              bvScores.length;

    return Container(
      width: double.infinity,
      padding: const EdgeInsets.all(12),
      decoration: BoxDecoration(
        color: const Color(0xFFF8FAFC),
        borderRadius: BorderRadius.circular(8),
        border: Border.all(color: const Color(0xFFCBD5E1)),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          const Text(
            'Bảng kiểm điều kiện nghiệp vụ QNU:',
            style: TextStyle(
              fontWeight: FontWeight.w700,
              fontSize: 13,
              color: QnuColors.navyDark,
            ),
          ),
          const SizedBox(height: 6),
          _checkLine(hasTm, 'Bản Thuyết minh (THUYET_MINH)'),
          _checkLine(hasHdDc, 'Đã gán Hội đồng Đề cương (DE_CUONG)'),
          _checkLine(
            dcScores.length >= 2,
            'Phiếu chấm Đề cương độc lập: ${dcScores.length}/2 phiếu (ĐTB: ${dcAvg.toStringAsFixed(2)})',
          ),
          const Divider(height: 14),
          _checkLine(hasBc, 'Báo cáo hoàn thành (BAO_CAO_NGHIEM_THU)'),
          _checkLine(hasHdBv, 'Đã gán Hội đồng Nghiệm thu (BAO_VE_CHINH_THUC)'),
          _checkLine(
            bvScores.length >= 2,
            'Phiếu chấm Bảo vệ độc lập: ${bvScores.length}/2 phiếu (ĐTB: ${bvAvg.toStringAsFixed(2)})',
          ),
          if (widget.onNavigateTab != null) _buildQuickLinks(),
        ],
      ),
    );
  }

  Widget _buildQuickLinks() {
    return Padding(
      padding: const EdgeInsets.only(top: 8),
      child: Wrap(
        spacing: 8,
        children: [
          TextButton.icon(
            onPressed: () {
              Navigator.pop(context);
              widget.onNavigateTab!('HOIDONG');
            },
            icon: const Icon(Icons.groups, size: 16),
            label: const Text('Đi tới Hội đồng & Điểm'),
          ),
          TextButton.icon(
            onPressed: () {
              Navigator.pop(context);
              widget.onNavigateTab!('TAILIEU');
            },
            icon: const Icon(Icons.folder_open, size: 16),
            label: const Text('Đi tới Kho Tài liệu'),
          ),
        ],
      ),
    );
  }

  Widget _buildMembers() {
    final dt = widget.dt;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        const SizedBox(height: 12),
        Text(
          'Thành viên chính thức (${dt.thanhVienList.length}/${dt.soLuongToiDa}):',
          style: const TextStyle(
            fontWeight: FontWeight.w700,
            fontSize: 13,
            color: QnuColors.navyDark,
          ),
        ),
        const SizedBox(height: 6),
        for (final tv in dt.thanhVienList) _buildMemberCard(tv),
      ],
    );
  }

  Widget _buildMemberCard(ThanhVienDeTai tv) {
    final isLead =
        tv.vaiTroThanhVien == 'CHU_NHIEM' || tv.vaiTroThanhVien == 'DAI_DIEN';
    return Card(
      margin: const EdgeInsets.only(bottom: 4),
      child: ListTile(
        dense: true,
        title: Text(
          '${tv.hoTen} (${tv.maSv})${isLead ? " ★ Đại diện" : ""}',
          style: const TextStyle(fontWeight: FontWeight.w600, fontSize: 12.5),
        ),
        subtitle: Text('Lớp: ${tv.lop ?? 'N/A'} • Khoa: ${tv.khoa ?? 'N/A'}'),
        trailing: isLead
            ? null
            : Wrap(
                spacing: 4,
                children: [
                  OutlinedButton(
                    style: OutlinedButton.styleFrom(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 8,
                        vertical: 4,
                      ),
                      minimumSize: Size.zero,
                    ),
                    onPressed: () => _runAction(
                      () => widget.viewModel.phanCongDaiDien(
                        widget.dt.maDeTai,
                        tv.maSv,
                      ),
                    ),
                    child: const Text(
                      'Giao đại diện',
                      style: TextStyle(fontSize: 11),
                    ),
                  ),
                  TextButton(
                    style: TextButton.styleFrom(
                      foregroundColor: QnuColors.crimson,
                      padding: const EdgeInsets.symmetric(
                        horizontal: 8,
                        vertical: 4,
                      ),
                      minimumSize: Size.zero,
                    ),
                    onPressed: () => _runAction(
                      () => widget.viewModel.kickThanhVien(
                        widget.dt.maDeTai,
                        tv.id,
                      ),
                    ),
                    child: const Text('Đuổi', style: TextStyle(fontSize: 11)),
                  ),
                ],
              ),
      ),
    );
  }

  Widget _buildPendingRequests() {
    final dt = widget.dt;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        const SizedBox(height: 12),
        Text(
          'Sinh viên xin vào nhóm (${dt.dangKyChoDuyetList.length}):',
          style: const TextStyle(
            fontWeight: FontWeight.w700,
            fontSize: 13,
            color: QnuColors.navyDark,
          ),
        ),
        const SizedBox(height: 6),
        for (final sv in dt.dangKyChoDuyetList)
          Card(
            margin: const EdgeInsets.only(bottom: 6),
            child: ListTile(
              dense: true,
              title: Text(
                '${sv.hoTen} (${sv.maSv})',
                style: const TextStyle(
                  fontWeight: FontWeight.w600,
                  fontSize: 13,
                ),
              ),
              subtitle: Text(
                'Lớp: ${sv.lop ?? 'N/A'} • Khoa: ${sv.khoa ?? 'N/A'} • ${sv.email ?? ''}',
              ),
              trailing: Wrap(
                spacing: 4,
                children: [
                  FilledButton(
                    style: FilledButton.styleFrom(
                      backgroundColor: const Color(0xFF16A34A),
                    ),
                    onPressed: () => _runAction(
                      () => widget.viewModel.duyetThanhVien(
                        dt.maDeTai,
                        sv.id,
                        true,
                      ),
                    ),
                    child: const Text('Duyệt', style: TextStyle(fontSize: 12)),
                  ),
                  OutlinedButton(
                    onPressed: () => _runAction(
                      () => widget.viewModel.duyetThanhVien(
                        dt.maDeTai,
                        sv.id,
                        false,
                      ),
                    ),
                    child: const Text(
                      'Từ chối',
                      style: TextStyle(fontSize: 12),
                    ),
                  ),
                ],
              ),
            ),
          ),
      ],
    );
  }

  Widget _buildActions() {
    final dt = widget.dt;
    final vm = widget.viewModel;
    final isInProgress =
        dt.trangThai == 'DA_DUYET' || dt.trangThai == 'DANG_THUC_HIEN';
    final canCancel =
        (dt.trangThai == 'CHO_DUYET' && _isOwnerOrAdvisor) ||
        (isInProgress && _isAdvisorOrManager);
    final canDelete =
        widget.user.isManager ||
        (_isOwnerOrAdvisor &&
            (dt.trangThai == 'DA_HUY' || dt.trangThai == 'TU_CHOI'));

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        const SizedBox(height: 14),
        const Text(
          'Thao tác xử lý vòng đời:',
          style: TextStyle(
            fontWeight: FontWeight.w700,
            fontSize: 13,
            color: QnuColors.navyDark,
          ),
        ),
        const SizedBox(height: 8),
        if (dt.trangThai == 'CHO_DUYET' && _canReviewCouncil) ...[
          TextField(
            controller: _rejectCtrl,
            decoration: const InputDecoration(
              labelText: 'Lý do (nếu chọn Không chấp nhận)',
              border: OutlineInputBorder(),
              isDense: true,
            ),
          ),
          const SizedBox(height: 8),
        ],
        Wrap(
          spacing: 8,
          runSpacing: 8,
          children: [
            if (dt.trangThai == 'CHO_DUYET' && _canReviewCouncil) ...[
              FilledButton.icon(
                style: FilledButton.styleFrom(
                  backgroundColor: const Color(0xFF16A34A),
                ),
                onPressed: () =>
                    _runAction(() => vm.xetDuyetThuyetMinh(dt.maDeTai, true)),
                icon: const Icon(Icons.check_circle_outline, size: 16),
                label: const Text('Duyệt triển khai'),
              ),
              OutlinedButton.icon(
                style: OutlinedButton.styleFrom(
                  foregroundColor: QnuColors.crimson,
                ),
                onPressed: () => _runAction(
                  () => vm.xetDuyetThuyetMinh(
                    dt.maDeTai,
                    false,
                    lyDo: _rejectCtrl.text,
                  ),
                ),
                icon: const Icon(Icons.cancel_outlined, size: 16),
                label: const Text('Không chấp nhận'),
              ),
            ],
            if (isInProgress && widget.user.isManager)
              OutlinedButton.icon(
                onPressed: () => _runAction(() => vm.giaHanDeTai(dt.maDeTai)),
                icon: const Icon(Icons.schedule, size: 16),
                label: const Text('Gia hạn đề tài'),
              ),
            if (isInProgress && _isOwnerOrAdvisor)
              FilledButton.icon(
                style: FilledButton.styleFrom(backgroundColor: QnuColors.navy),
                onPressed: () =>
                    _runAction(() => vm.nopBaoCaoNghiemThu(dt.maDeTai)),
                icon: const Icon(Icons.upload_file, size: 16),
                label: const Text('Nộp BC Nghiệm thu'),
              ),
            if (dt.trangThai == 'CHO_NGHIEM_THU' && _canReviewCouncil)
              FilledButton.icon(
                style: FilledButton.styleFrom(
                  backgroundColor: const Color(0xFF16A34A),
                ),
                onPressed: () =>
                    _runAction(() => vm.nghiemThuDeTai(dt.maDeTai)),
                icon: const Icon(Icons.emoji_events_outlined, size: 16),
                label: const Text('Xác nhận Nghiệm thu'),
              ),
            if (dt.trangThai == 'CHO_HUY' && _isAdvisorOrManager)
              FilledButton.icon(
                onPressed: () => _runAction(() => vm.boHuyDeTai(dt.maDeTai)),
                icon: const Icon(Icons.restore, size: 16),
                label: const Text('Khôi phục (Bỏ hủy)'),
              ),
            if (canCancel)
              TextButton.icon(
                style: TextButton.styleFrom(foregroundColor: QnuColors.crimson),
                onPressed: () => _runAction(() => vm.huyDeTai(dt.maDeTai)),
                icon: const Icon(Icons.cancel_schedule_send_outlined, size: 16),
                label: Text(
                  dt.trangThai == 'CHO_DUYET'
                      ? 'Hủy đề tài'
                      : 'Đặt lịch hủy 24h',
                ),
              ),
            if (canDelete)
              TextButton.icon(
                style: TextButton.styleFrom(foregroundColor: QnuColors.crimson),
                onPressed: () => _runAction(() => vm.xoaDeTai(dt.maDeTai)),
                icon: const Icon(Icons.delete_forever_outlined, size: 16),
                label: const Text('Xóa vĩnh viễn'),
              ),
          ],
        ),
      ],
    );
  }

  Widget _checkLine(bool ok, String text) {
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 2),
      child: Row(
        children: [
          Icon(
            ok ? Icons.check_circle : Icons.radio_button_unchecked,
            size: 16,
            color: ok ? const Color(0xFF16A34A) : const Color(0xFF94A3B8),
          ),
          const SizedBox(width: 6),
          Expanded(child: Text(text, style: const TextStyle(fontSize: 12))),
        ],
      ),
    );
  }
}
