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
  late final TextEditingController _gvCtrl, _tenGvCtrl, _svCtrl;

  String _linhVuc = _linhVucList.first;
  late String _maKhoa;
  String _loaiDeTai = 'SINH_VIEN';
  Map<String, dynamic>? _dupResult;
  String? _dialogErr;
  bool _checkingDup = false;

  @override
  void initState() {
    super.initState();
    final u = widget.user;
    _gvCtrl = TextEditingController(
      text: u.isLecturer ? u.maDinhDanh : 'GV004',
    );
    _tenGvCtrl = TextEditingController(
      text: u.isLecturer ? u.hoTen : 'ThS. Phạm Quốc Bảo',
    );
    _svCtrl = TextEditingController(text: u.isStudent ? u.maDinhDanh : '');
    _maKhoa = u.maKhoa ?? 'CNTT';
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
    final user = widget.user;
    return AlertDialog(
      title: const Text('Đề xuất / Tạo mới Đề tài NCKH'),
      content: SizedBox(
        width: 480,
        child: Form(
          key: _formKey,
          child: SingleChildScrollView(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              spacing: 10,
              children: [
                TextFormField(
                  controller: _tenCtrl,
                  decoration: const InputDecoration(labelText: 'Tên đề tài *'),
                  validator: (v) => (v == null || v.trim().isEmpty)
                      ? 'Bắt buộc nhập tên đề tài'
                      : null,
                ),
                TextFormField(
                  controller: _moTaCtrl,
                  maxLines: 2,
                  decoration: const InputDecoration(
                    labelText: 'Mô tả mục tiêu nghiên cứu *',
                  ),
                  validator: (v) => (v == null || v.trim().isEmpty)
                      ? 'Bắt buộc nhập mô tả'
                      : null,
                ),
                if (!user.isStudent)
                  QnuDropdown<String>(
                    value: _loaiDeTai,
                    labelText: 'Loại đề tài',
                    items: const {
                      'SINH_VIEN': 'NCKH Sinh viên',
                      'GIANG_VIEN': 'NCKH Cấp cơ sở Giảng viên',
                    },
                    onChanged: (v) => setState(() => _loaiDeTai = v),
                  ),
                TextFormField(
                  controller: _svCtrl,
                  readOnly: user.isStudent,
                  decoration: InputDecoration(
                    labelText: 'Mã SV chủ nhiệm',
                    hintText: user.isLecturer
                        ? 'Để trống nếu kêu gọi SV đăng ký'
                        : 'VD: SV001',
                  ),
                ),
                Row(
                  spacing: 8,
                  children: [
                    Expanded(
                      child: TextFormField(
                        controller: _gvCtrl,
                        readOnly: user.isLecturer,
                        decoration: const InputDecoration(
                          labelText: 'Mã GVHD *',
                        ),
                      ),
                    ),
                    Expanded(
                      child: TextFormField(
                        controller: _tenGvCtrl,
                        readOnly: user.isLecturer,
                        decoration: const InputDecoration(
                          labelText: 'Tên GVHD *',
                        ),
                      ),
                    ),
                  ],
                ),
                if (widget.viewModel.khoaList.isNotEmpty)
                  KhoaDropdown(
                    khoaList: widget.viewModel.khoaList,
                    value: _maKhoa,
                    labelText: 'Khoa quản lý',
                    onChanged: (v) => setState(() => _maKhoa = v),
                  ),
                QnuDropdown<String>(
                  value: _linhVuc,
                  labelText: 'Lĩnh vực nghiên cứu *',
                  items: {for (final lv in _linhVucList) lv: lv},
                  onChanged: (v) => setState(() => _linhVuc = v),
                ),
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
                MessageBanner(error: _dialogErr),
                if (_dupResult != null) _buildDuplicateBox(_dupResult!),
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
          onPressed: (_dupResult?['biChan'] == true) ? null : _submit,
          child: const Text('Lưu đề tài'),
        ),
      ],
    );
  }

  Widget _buildDuplicateBox(Map<String, dynamic> dup) {
    final (bg, border) = switch (dup['mucDo']) {
      'TRUNG_LAP_CAO' => (const Color(0xFFFEF2F2), QnuColors.crimson),
      'CANH_BAO_KE_THUA' => (const Color(0xFFFFFBEB), const Color(0xFFF59E0B)),
      _ => (const Color(0xFFECFDF5), const Color(0xFF10B981)),
    };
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
            '${dup['mucDo']} — Cao nhất: ${dup['tyLeCaoNhat']}%',
            style: QnuText.bold,
          ),
          Text('${dup['thongDiep'] ?? ''}', style: QnuText.small),
          for (final m in (dup['danhSachTrung'] as List? ?? []).take(3))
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
  bool _loading = true;
  bool _busy = false;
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
    final hoSoFuture = widget.viewModel
        .getHoSoStatus(widget.dt.maDeTai)
        .catchError((_) => <String, dynamic>{});
    final evalFuture =
        widget.nghiepVuViewModel?.loadTopicEvaluation(widget.dt.maDeTai) ??
        Future.value((councils: <HoiDong>[], scores: <DiemPhieu>[]));
    final hoSo = await hoSoFuture;
    final eval = await evalFuture;
    if (!mounted) return;
    setState(() {
      _hoSo = hoSo;
      _councils = eval.councils;
      _scores = eval.scores;
      _loading = false;
    });
  }

  Future<void> _run(Future<bool> Function() fn) async {
    if (_busy) return;
    setState(() {
      _busy = true;
      _dialogErr = null;
    });
    final ok = await fn();
    if (!mounted) return;
    if (ok) {
      Navigator.pop(context);
    } else {
      setState(() {
        _busy = false;
        _dialogErr = widget.viewModel.error ?? 'Thao tác không thành công.';
      });
    }
  }

  bool get _isAdvisorOrManager =>
      widget.user.isManager ||
      (widget.user.isLecturer && widget.user.maDinhDanh == widget.dt.maGvhd);

  bool get _isOwnerOrAdvisor =>
      _isAdvisorOrManager ||
      (widget.user.isStudent &&
          widget.user.maDinhDanh == widget.dt.maSvChuNhiem);

  bool get _canReview =>
      widget.user.isManager ||
      (widget.user.isLecturer && widget.user.maDinhDanh != widget.dt.maGvhd);

  bool get _isFinished => const {
    'DA_NGHIEM_THU',
    'DA_HUY',
    'TU_CHOI',
  }.contains(widget.dt.trangThai);

  Widget _btn(
    IconData icon,
    String label,
    Future<bool> Function() fn, {
    Color? color,
    bool outlined = false,
    bool text = false,
  }) {
    if (text) {
      return TextButton.icon(
        style: TextButton.styleFrom(foregroundColor: color),
        onPressed: _busy ? null : () => _run(fn),
        icon: Icon(icon, size: 16),
        label: Text(label),
      );
    }
    if (outlined) {
      return OutlinedButton.icon(
        style: color != null
            ? OutlinedButton.styleFrom(foregroundColor: color)
            : null,
        onPressed: _busy ? null : () => _run(fn),
        icon: Icon(icon, size: 16),
        label: Text(label),
      );
    }
    return FilledButton.icon(
      style: color != null
          ? FilledButton.styleFrom(backgroundColor: color)
          : null,
      onPressed: _busy ? null : () => _run(fn),
      icon: Icon(icon, size: 16),
      label: Text(label),
    );
  }

  @override
  Widget build(BuildContext context) {
    final dt = widget.dt;
    final stage = switch (dt.trangThai) {
      'CHO_DUYET' => 1,
      'DA_DUYET' || 'DANG_THUC_HIEN' => 2,
      'CHO_NGHIEM_THU' => 3,
      'DA_NGHIEM_THU' => 4,
      _ => 0,
    };
    return AlertDialog(
      title: Text('Điều hành Đề tài ${dt.maDeTai} (${dt.maKhoa})'),
      content: SizedBox(
        width: 560,
        child: SingleChildScrollView(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            mainAxisSize: MainAxisSize.min,
            spacing: 10,
            children: [
              Text(dt.tenDeTai, style: QnuText.h2),
              Row(
                spacing: 8,
                children: [
                  statusBadge(dt.trangThai),
                  Text(
                    'GVHD: ${dt.tenGvhd} • Đợt: ${dt.maDot ?? 'N/A'}',
                    style: QnuText.muted,
                  ),
                ],
              ),
              Wrap(
                spacing: 6,
                runSpacing: 6,
                children: [
                  for (final (idx, label) in const [
                    (1, '1. Duyệt ĐC'),
                    (2, '2. Triển khai'),
                    (3, '3. Chờ NT'),
                    (4, '4. Nghiệm thu'),
                  ])
                    Chip(
                      label: Text(
                        label,
                        style: TextStyle(
                          fontSize: 11,
                          color: stage >= idx
                              ? Colors.white
                              : QnuColors.textMuted,
                        ),
                      ),
                      backgroundColor: stage >= idx
                          ? QnuColors.navy
                          : const Color(0xFFE2E8F0),
                      visualDensity: VisualDensity.compact,
                    ),
                ],
              ),
              _buildChecklist(dt),
              MessageBanner(error: _dialogErr),
              if (_isAdvisorOrManager &&
                  !_isFinished &&
                  dt.thanhVienList.isNotEmpty)
                _buildMembers(dt),
              if (_isOwnerOrAdvisor && dt.dangKyChoDuyetList.isNotEmpty)
                _buildPending(dt),
              _buildActions(dt),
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

  Widget _buildChecklist(DeTai dt) {
    if (_loading) {
      return Container(
        width: double.infinity,
        padding: const EdgeInsets.all(16),
        decoration: BoxDecoration(
          color: const Color(0xFFF8FAFC),
          borderRadius: BorderRadius.circular(8),
          border: Border.all(color: const Color(0xFFCBD5E1)),
        ),
        child: const Row(
          mainAxisAlignment: MainAxisAlignment.center,
          spacing: 10,
          children: [
            SizedBox(
              width: 16,
              height: 16,
              child: CircularProgressIndicator(strokeWidth: 2),
            ),
            Text(
              'Đang kiểm tra điều kiện nghiệp vụ QNU...',
              style: QnuText.small,
            ),
          ],
        ),
      );
    }

    bool hasHd(String t) => _councils.any(
      (h) =>
          h.loaiHoiDong == t && h.deTai.any((p) => p['maDeTai'] == dt.maDeTai),
    );
    List<DiemPhieu> scores(String t) =>
        _scores.where((s) => s.loaiDiem == t && s.maGv != dt.maGvhd).toList();
    double avg(List<DiemPhieu> l) => l.isEmpty
        ? 0
        : l.map((s) => s.diemSo).reduce((a, b) => a + b) / l.length;
    final dc = scores('DE_CUONG');
    final bv = scores('BAO_VE');

    Widget check(bool ok, String text) => Row(
      spacing: 6,
      children: [
        Icon(
          ok ? Icons.check_circle : Icons.radio_button_unchecked,
          size: 16,
          color: ok ? const Color(0xFF16A34A) : const Color(0xFF94A3B8),
        ),
        Expanded(child: Text(text, style: QnuText.small)),
      ],
    );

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
        spacing: 4,
        children: [
          const Text('Bảng kiểm điều kiện nghiệp vụ QNU:', style: QnuText.bold),
          check(_hoSo['hasThuyetMinh'] == true, 'Bản thuyết minh'),
          check(hasHd('DE_CUONG'), 'Đã gán Hội đồng Đề cương'),
          check(
            dc.length >= 2,
            'Phiếu chấm Đề cương độc lập: ${dc.length}/2 phiếu (ĐTB: ${avg(dc).toStringAsFixed(2)})',
          ),
          const Divider(height: 10),
          check(_hoSo['hasBaoCaoNghiemThu'] == true, 'Báo cáo hoàn thành'),
          check(hasHd('BAO_VE_CHINH_THUC'), 'Đã gán Hội đồng Nghiệm thu'),
          check(
            bv.length >= 2,
            'Phiếu chấm Bảo vệ độc lập: ${bv.length}/2 phiếu (ĐTB: ${avg(bv).toStringAsFixed(2)})',
          ),
          if (widget.onNavigateTab != null)
            Wrap(
              spacing: 8,
              children: [
                for (final (tab, icon, label) in const [
                  ('HOIDONG', Icons.groups, 'Đi tới Hội đồng & Điểm'),
                  ('TAILIEU', Icons.folder_open, 'Đi tới Kho Tài liệu'),
                ])
                  TextButton.icon(
                    onPressed: () {
                      Navigator.pop(context);
                      widget.onNavigateTab!(tab);
                    },
                    icon: Icon(icon, size: 16),
                    label: Text(label),
                  ),
              ],
            ),
        ],
      ),
    );
  }

  Widget _buildMembers(DeTai dt) => Column(
    crossAxisAlignment: CrossAxisAlignment.start,
    spacing: 4,
    children: [
      Text(
        'Thành viên chính thức (${dt.thanhVienList.length}/${dt.soLuongToiDa}):',
        style: QnuText.bold,
      ),
      for (final tv in dt.thanhVienList)
        Card(
          margin: EdgeInsets.zero,
          child: ListTile(
            dense: true,
            title: Text(
              '${tv.hoTen} (${tv.maSv})${tv.vaiTroThanhVien == 'CHU_NHIEM' || tv.vaiTroThanhVien == 'DAI_DIEN' ? " ★ Đại diện" : ""}',
              style: QnuText.bold,
            ),
            subtitle: Text(
              'Lớp: ${tv.lop ?? 'N/A'} • Khoa: ${tv.khoa ?? 'N/A'}',
            ),
            trailing:
                tv.vaiTroThanhVien == 'CHU_NHIEM' ||
                    tv.vaiTroThanhVien == 'DAI_DIEN'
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
                        onPressed: _busy
                            ? null
                            : () => _run(
                                () => widget.viewModel.phanCongDaiDien(
                                  dt.maDeTai,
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
                        onPressed: _busy
                            ? null
                            : () => _run(
                                () => widget.viewModel.kickThanhVien(
                                  dt.maDeTai,
                                  tv.id,
                                ),
                              ),
                        child: const Text(
                          'Đuổi',
                          style: TextStyle(fontSize: 11),
                        ),
                      ),
                    ],
                  ),
          ),
        ),
    ],
  );

  Widget _buildPending(DeTai dt) => Column(
    crossAxisAlignment: CrossAxisAlignment.start,
    spacing: 4,
    children: [
      Text(
        'Sinh viên xin vào nhóm (${dt.dangKyChoDuyetList.length}):',
        style: QnuText.bold,
      ),
      for (final sv in dt.dangKyChoDuyetList)
        Card(
          margin: EdgeInsets.zero,
          child: ListTile(
            dense: true,
            title: Text('${sv.hoTen} (${sv.maSv})', style: QnuText.bold),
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
                  onPressed: _busy
                      ? null
                      : () => _run(
                          () => widget.viewModel.duyetThanhVien(
                            dt.maDeTai,
                            sv.id,
                            true,
                          ),
                        ),
                  child: const Text('Duyệt', style: TextStyle(fontSize: 12)),
                ),
                OutlinedButton(
                  onPressed: _busy
                      ? null
                      : () => _run(
                          () => widget.viewModel.duyetThanhVien(
                            dt.maDeTai,
                            sv.id,
                            false,
                          ),
                        ),
                  child: const Text('Từ chối', style: TextStyle(fontSize: 12)),
                ),
              ],
            ),
          ),
        ),
    ],
  );

  Widget _buildActions(DeTai dt) {
    final vm = widget.viewModel;
    final inProgress =
        dt.trangThai == 'DA_DUYET' || dt.trangThai == 'DANG_THUC_HIEN';
    final canCancel =
        (dt.trangThai == 'CHO_DUYET' && _isOwnerOrAdvisor) ||
        (inProgress && _isAdvisorOrManager);
    final canDelete =
        widget.user.isManager ||
        (_isOwnerOrAdvisor &&
            (dt.trangThai == 'DA_HUY' || dt.trangThai == 'TU_CHOI'));

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      spacing: 8,
      children: [
        const Text('Thao tác xử lý vòng đời:', style: QnuText.bold),
        if (dt.trangThai == 'CHO_DUYET' && _canReview)
          TextField(
            controller: _rejectCtrl,
            decoration: const InputDecoration(labelText: 'Lý do từ chối'),
          ),
        Wrap(
          spacing: 8,
          runSpacing: 8,
          children: [
            if (dt.trangThai == 'CHO_DUYET' && _canReview) ...[
              _btn(
                Icons.check_circle_outline,
                'Duyệt triển khai',
                () => vm.xetDuyetThuyetMinh(dt.maDeTai, true),
                color: const Color(0xFF16A34A),
              ),
              _btn(
                Icons.cancel_outlined,
                'Không chấp nhận',
                () => vm.xetDuyetThuyetMinh(
                  dt.maDeTai,
                  false,
                  lyDo: _rejectCtrl.text,
                ),
                color: QnuColors.crimson,
                outlined: true,
              ),
            ],
            if (inProgress && widget.user.isManager)
              _btn(
                Icons.schedule,
                'Gia hạn đề tài',
                () => vm.giaHanDeTai(dt.maDeTai),
                outlined: true,
              ),
            if (inProgress && _isOwnerOrAdvisor)
              _btn(
                Icons.upload_file,
                'Nộp BC Nghiệm thu',
                () => vm.nopBaoCaoNghiemThu(dt.maDeTai),
              ),
            if (dt.trangThai == 'CHO_NGHIEM_THU' && _canReview)
              _btn(
                Icons.emoji_events_outlined,
                'Xác nhận Nghiệm thu',
                () => vm.nghiemThuDeTai(dt.maDeTai),
                color: const Color(0xFF16A34A),
              ),
            if (dt.trangThai == 'CHO_HUY' && _isAdvisorOrManager)
              _btn(Icons.restore, 'Khôi phục', () => vm.boHuyDeTai(dt.maDeTai)),
            if (canCancel)
              _btn(
                Icons.cancel_schedule_send_outlined,
                dt.trangThai == 'CHO_DUYET' ? 'Hủy đề tài' : 'Đặt lịch hủy 24h',
                () => vm.huyDeTai(dt.maDeTai),
                color: QnuColors.crimson,
                text: true,
              ),
            if (canDelete)
              _btn(
                Icons.delete_forever_outlined,
                'Xóa vĩnh viễn',
                () => vm.xoaDeTai(dt.maDeTai),
                color: QnuColors.crimson,
                text: true,
              ),
          ],
        ),
      ],
    );
  }
}
