import 'dart:typed_data';

import 'package:flutter/material.dart';

import '../../data/web_file_helper.dart';
import '../../models/de_tai.dart';
import '../../models/hoat_dong.dart';
import '../../viewmodels/auth_view_model.dart';
import '../../viewmodels/de_tai_view_model.dart';
import '../../viewmodels/nghiep_vu_view_model.dart';
import '../layout/qnu_theme.dart';
import '../widgets/common_widgets.dart';

String _formatFileSize(int bytes) {
  if (bytes <= 0) return '—';
  if (bytes < 1024) return '$bytes B';
  if (bytes < 1024 * 1024) return '${(bytes / 1024).toStringAsFixed(1)} KB';
  return '${(bytes / (1024 * 1024)).toStringAsFixed(2)} MB';
}

const _closedStatuses = {'DA_NGHIEM_THU', 'DA_HUY', 'TU_CHOI', 'CHO_HUY'};

Widget _visibilityBadge(String mode) {
  final isPublic = mode == 'CONG_KHAI';
  final label = switch (mode) {
    'CONG_KHAI' => 'Công khai',
    'CHI_DINH' => 'Chỉ định',
    _ => 'Nội bộ nhóm & HĐ',
  };
  final bg = isPublic ? const Color(0xFFDCFCE7) : const Color(0xFFE0F2FE);
  final fg = isPublic ? const Color(0xFF166534) : QnuColors.navy;
  return Container(
    padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
    decoration: BoxDecoration(
      color: bg,
      borderRadius: BorderRadius.circular(12),
    ),
    child: Text(
      label,
      style: TextStyle(color: fg, fontSize: 11.5, fontWeight: FontWeight.w700),
    ),
  );
}

class TaiLieuView extends StatefulWidget {
  final NghiepVuViewModel viewModel;
  final AuthViewModel? authViewModel;
  final DeTaiViewModel? deTaiViewModel;

  const TaiLieuView({
    super.key,
    required this.viewModel,
    this.authViewModel,
    this.deTaiViewModel,
  });

  @override
  State<TaiLieuView> createState() => _TaiLieuViewState();
}

class _TaiLieuViewState extends State<TaiLieuView> {
  static const _loaiItems = {
    '': 'Tất cả loại',
    'THUYET_MINH': 'Bản Thuyết minh',
    'BAO_CAO_TIEN_DO': 'Báo cáo tiến độ',
    'BAO_CAO_NGHIEM_THU': 'Báo cáo nghiệm thu',
  };

  final _searchCtrl = TextEditingController();
  final _maDeTaiFilterCtrl = TextEditingController();
  String _loaiFilter = '';
  int _activeTab = 0;
  bool _docsLoaded = false;

  @override
  void initState() {
    super.initState();
    Future.microtask(() {
      if (!mounted) return;
      widget.viewModel.loadBieuMau();
      if (widget.authViewModel?.currentUser != null) {
        _docsLoaded = true;
        widget.viewModel.loadTaiLieu();
        widget.deTaiViewModel?.loadMyTopics(includePending: true);
      }
    });
  }

  Future<void> _confirmDelete(String label, VoidCallback onConfirm) async {
    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('Xác nhận xóa'),
        content: Text('Bạn có chắc muốn xóa "$label"? Thao tác này không thể hoàn tác.'),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(ctx, false),
            child: const Text('Hủy'),
          ),
          FilledButton(
            style: FilledButton.styleFrom(backgroundColor: QnuColors.crimson),
            onPressed: () => Navigator.pop(ctx, true),
            child: const Text('Xóa'),
          ),
        ],
      ),
    );
    if (ok == true) onConfirm();
  }

  @override
  void dispose() {
    _searchCtrl.dispose();
    _maDeTaiFilterCtrl.dispose();
    super.dispose();
  }

  void _applyFilter() {
    _docsLoaded = true;
    widget.viewModel.loadTaiLieu(
      maDeTai: _maDeTaiFilterCtrl.text.trim().toUpperCase(),
      q: _searchCtrl.text.trim(),
      loaiTaiLieu: _loaiFilter,
    );
  }

  List<DeTai> _openUploadTopics(List<DeTai> rawTopics) {
    final user = widget.authViewModel?.currentUser;
    final open = rawTopics
        .where((t) => !_closedStatuses.contains(t.trangThai))
        .toList();
    if (user == null || !user.isStudent) return open;
    return open
        .where(
          (t) =>
              t.maSvChuNhiem == user.maDinhDanh ||
              t.thanhVienList.any(
                (m) =>
                    m.maSv == user.maDinhDanh &&
                    (m.vaiTroThanhVien == 'CHU_NHIEM' ||
                        m.vaiTroThanhVien == 'DAI_DIEN'),
              ),
        )
        .toList();
  }

  Widget? _buildTrailingAction(
    NghiepVuViewModel vm,
    List<DeTai> uploadTopics,
  ) {
    final user = widget.authViewModel?.currentUser;
    if (user == null) return null;
    if (_activeTab == 0 && user.isManager) {
      return FilledButton.icon(
        style: FilledButton.styleFrom(backgroundColor: QnuColors.navy),
        onPressed: () => showDialog(
          context: context,
          builder: (_) => _UploadTemplateDialog(viewModel: vm),
        ),
        icon: const Icon(Icons.post_add_rounded),
        label: const Text('Đăng biểu mẫu mới'),
      );
    }
    if (_activeTab == 1 && (!user.isStudent || uploadTopics.isNotEmpty)) {
      return FilledButton.icon(
        style: FilledButton.styleFrom(backgroundColor: QnuColors.crimson),
        onPressed: () => showDialog(
          context: context,
          builder: (_) => _UploadFileDialog(
            viewModel: vm,
            topics: uploadTopics,
            initialMaDeTai: _maDeTaiFilterCtrl.text.trim().toUpperCase(),
            filterMaDeTai: _maDeTaiFilterCtrl.text.trim().toUpperCase(),
            filterQ: _searchCtrl.text.trim(),
            filterLoai: _loaiFilter,
          ),
        ),
        icon: const Icon(Icons.upload_file),
        label: const Text('Nộp tài liệu mới'),
      );
    }
    return null;
  }

  @override
  Widget build(BuildContext context) {
    final vm = widget.viewModel;
    final user = widget.authViewModel?.currentUser;
    final isLoggedIn = user != null;

    return ListenableBuilder(
      listenable: Listenable.merge([
        vm,
        if (widget.deTaiViewModel != null) widget.deTaiViewModel!,
      ]),
      builder: (context, _) {
        final uploadTopics = _openUploadTopics(
          widget.deTaiViewModel?.myTopics ?? const <DeTai>[],
        );
        return PageBox(
          maxWidth: 1180,
          subtitle: 'PHÒNG KHOA HỌC CÔNG NGHỆ & ĐỔI MỚI SÁNG TẠO — ĐH QUY NHƠN',
          title: 'KHO BIỂU MẪU CHUẨN QNU & HỒ SƠ TÀI LIỆU ĐỀ TÀI',
          trailing: _buildTrailingAction(vm, uploadTopics),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Wrap(
                spacing: 8,
                children: [
                  ChoiceChip(
                    label: Text(
                      'Biểu mẫu chuẩn QNU (${vm.bieuMauList.length})',
                    ),
                    selected: _activeTab == 0,
                    onSelected: (_) => setState(() => _activeTab = 0),
                  ),
                  if (isLoggedIn)
                    ChoiceChip(
                      label: Text(
                        '🗂 Hồ sơ Tài liệu Đề tài (${vm.taiLieuList.length})',
                      ),
                      selected: _activeTab == 1,
                      onSelected: (_) {
                        setState(() => _activeTab = 1);
                        if (!_docsLoaded) _applyFilter();
                      },
                    ),
                ],
              ),
              const SizedBox(height: 12),
              MessageBanner(error: vm.error, success: vm.successMsg),
              if (_activeTab == 0 || !isLoggedIn)
                _buildTemplatesSection(vm, canManage: user?.isManager ?? false)
              else
                _buildProjectDocsSection(vm),
            ],
          ),
        );
      },
    );
  }

  Widget _buildTemplatesSection(
    NghiepVuViewModel vm, {
    required bool canManage,
  }) {
    if (vm.isLoading && vm.bieuMauList.isEmpty) {
      return const Center(
        child: Padding(
          padding: EdgeInsets.all(40),
          child: CircularProgressIndicator(),
        ),
      );
    }
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        const InfoCallout(
          'Biểu mẫu chính thức từ Phòng KHCN & ĐMST — Trường Đại học Quy Nhơn.',
        ),
        if (vm.bieuMauList.isEmpty)
          const Card(
            child: Padding(
              padding: EdgeInsets.all(24),
              child: Center(child: Text('Chưa có biểu mẫu chuẩn nào.')),
            ),
          )
        else
          for (final t in vm.bieuMauList)
            TemplateTile(
              template: t,
              onDownload: () => vm.downloadBieuMauQnu(t.maMau, t.tenFile),
              onDelete: canManage
                  ? () => _confirmDelete(t.tieuDe, () => vm.deleteBieuMau(t))
                  : null,
            ),
      ],
    );
  }

  Widget _buildProjectDocsSection(NghiepVuViewModel vm) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Card(
          child: Padding(
            padding: const EdgeInsets.all(12),
            child: Wrap(
              spacing: 10,
              runSpacing: 10,
              crossAxisAlignment: WrapCrossAlignment.center,
              children: [
                SizedBox(
                  width: 150,
                  child: TextField(
                    controller: _maDeTaiFilterCtrl,
                    decoration: const InputDecoration(
                      labelText: 'Mã đề tài',
                      hintText: 'VD: DT01',
                    ),
                    onSubmitted: (_) => _applyFilter(),
                  ),
                ),
                SizedBox(
                  width: 210,
                  child: QnuDropdown<String>(
                    value: _loaiFilter,
                    labelText: 'Loại tài liệu',
                    items: _loaiItems,
                    onChanged: (v) {
                      setState(() => _loaiFilter = v);
                      _applyFilter();
                    },
                  ),
                ),
                SizedBox(
                  width: 260,
                  child: TextField(
                    controller: _searchCtrl,
                    decoration: const InputDecoration(
                      hintText: 'Tìm theo tên file...',
                    ),
                    onSubmitted: (_) => _applyFilter(),
                  ),
                ),
                FilledButton.icon(
                  onPressed: _applyFilter,
                  icon: const Icon(Icons.search, size: 18),
                  label: const Text('Lọc tài liệu'),
                ),
              ],
            ),
          ),
        ),
        const SizedBox(height: 12),
        if (vm.isLoading)
          const Center(
            child: Padding(
              padding: EdgeInsets.all(40),
              child: CircularProgressIndicator(),
            ),
          )
        else if (vm.taiLieuList.isEmpty)
          const Card(
            child: Padding(
              padding: EdgeInsets.all(24),
              child: Center(
                child: Text(
                  'Không có tài liệu hồ sơ nào phù hợp điều kiện lọc.',
                ),
              ),
            ),
          )
        else
          DataTableBox(
            minWidth: 1060,
            columnWidths: const {
              0: FixedColumnWidth(100),
              1: FlexColumnWidth(2.4),
              2: FixedColumnWidth(140),
              3: FixedColumnWidth(110),
              4: FixedColumnWidth(90),
              5: FixedColumnWidth(145),
              6: FixedColumnWidth(215),
            },
            headers: const [
              'Mã Đề tài',
              'Tên tệp tài liệu',
              'Loại hồ sơ',
              'Người nộp',
              'Dung lượng',
              'Quyền xem',
              'Thao tác',
            ],
            cellRows: [for (final tl in vm.taiLieuList) _docCells(tl, vm)],
          ),
      ],
    );
  }

  List<Widget> _docCells(TaiLieu tl, NghiepVuViewModel vm) {
    final isPdf = tl.tenFile.toLowerCase().endsWith('.pdf');
    final nextMode = tl.cheDoXem == 'CONG_KHAI' ? 'CHI_MINH_TOI' : 'CONG_KHAI';
    return [
      Text(tl.maDeTai, style: QnuText.bold),
      Row(
        children: [
          Icon(
            isPdf ? Icons.picture_as_pdf_outlined : Icons.description_outlined,
            color: isPdf ? const Color(0xFFDC2626) : QnuColors.navy,
            size: 18,
          ),
          const SizedBox(width: 8),
          Expanded(
            child: Text(
              tl.tenFile,
              style: const TextStyle(fontWeight: FontWeight.w600, fontSize: 13),
            ),
          ),
        ],
      ),
      statusBadge(tl.loaiTaiLieu),
      Text(tl.nguoiUpload, style: QnuText.muted),
      Text(_formatFileSize(tl.kichThuoc), style: QnuText.small),
      _visibilityBadge(tl.cheDoXem),
      Wrap(
        spacing: 6,
        runSpacing: 4,
        children: [
          FilledButton.icon(
            style: FilledButton.styleFrom(
              padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
              minimumSize: Size.zero,
            ),
            onPressed: () => vm.downloadTaiLieu(tl),
            icon: const Icon(Icons.download_rounded, size: 15),
            label: const Text('Tải về', style: TextStyle(fontSize: 12)),
          ),
          if (tl.canManage) ...[
            if (tl.cheDoXem != 'CHI_DINH')
              Tooltip(
                message: nextMode == 'CONG_KHAI'
                    ? 'Đổi sang Công khai'
                    : 'Đổi sang Nội bộ nhóm & HĐ',
                child: OutlinedButton(
                  style: OutlinedButton.styleFrom(
                    padding: const EdgeInsets.symmetric(
                      horizontal: 8,
                      vertical: 6,
                    ),
                    minimumSize: Size.zero,
                  ),
                  onPressed: () => vm.capNhatCheDoXemTaiLieu(
                    tl,
                    nextMode,
                    filterMaDeTai: _maDeTaiFilterCtrl.text.trim().toUpperCase(),
                    filterQ: _searchCtrl.text.trim(),
                    filterLoai: _loaiFilter,
                  ),
                  child: Icon(
                    tl.cheDoXem == 'CONG_KHAI'
                        ? Icons.lock_outline
                        : Icons.public,
                    size: 16,
                  ),
                ),
              ),
            OutlinedButton(
              style: OutlinedButton.styleFrom(
                foregroundColor: QnuColors.crimson,
                side: const BorderSide(color: Color(0xFFFECACA)),
                padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 6),
                minimumSize: Size.zero,
              ),
              onPressed: () => _confirmDelete(
                tl.tenFile,
                () => vm.deleteTaiLieu(
                  tl,
                  filterMaDeTai: _maDeTaiFilterCtrl.text.trim().toUpperCase(),
                  filterQ: _searchCtrl.text.trim(),
                  filterLoai: _loaiFilter,
                ),
              ),
              child: const Icon(Icons.delete_outline, size: 16),
            ),
          ],
        ],
      ),
    ];
  }
}

class _UploadTemplateDialog extends StatefulWidget {
  final NghiepVuViewModel viewModel;

  const _UploadTemplateDialog({required this.viewModel});

  @override
  State<_UploadTemplateDialog> createState() => _UploadTemplateDialogState();
}

class _UploadTemplateDialogState extends State<_UploadTemplateDialog> {
  final _tieuDeCtrl = TextEditingController();
  final _moTaCtrl = TextEditingController();
  String? _pickedName;
  Uint8List? _pickedBytes;
  bool _uploading = false;
  String? _localErr;

  @override
  void dispose() {
    _tieuDeCtrl.dispose();
    _moTaCtrl.dispose();
    super.dispose();
  }

  Future<void> _pickFile() async {
    final picked = await pickLocalFile();
    if (picked != null && mounted) {
      setState(() {
        _pickedName = picked.name;
        _pickedBytes = picked.bytes;
        _localErr = null;
      });
    }
  }

  Future<void> _submit() async {
    final title = _tieuDeCtrl.text.trim();
    if (title.isEmpty) {
      setState(() => _localErr = 'Vui lòng nhập tiêu đề biểu mẫu.');
      return;
    }
    if (_pickedName == null || _pickedBytes == null) {
      setState(() => _localErr = 'Vui lòng chọn tệp biểu mẫu để tải lên.');
      return;
    }
    setState(() {
      _uploading = true;
      _localErr = null;
    });
    final ok = await widget.viewModel.uploadBieuMau(
      tieuDe: title,
      moTa: _moTaCtrl.text.trim(),
      filename: _pickedName!,
      bytes: _pickedBytes!,
    );
    if (!mounted) return;
    if (ok) {
      Navigator.pop(context);
    } else {
      setState(() {
        _uploading = false;
        _localErr = widget.viewModel.error ?? 'Đăng biểu mẫu thất bại';
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    return AlertDialog(
      title: const Text('Đăng biểu mẫu chuẩn QNU'),
      content: SizedBox(
        width: 480,
        child: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              TextField(
                controller: _tieuDeCtrl,
                decoration: const InputDecoration(
                  labelText: 'Tiêu đề biểu mẫu *',
                  hintText: 'VD: Mẫu T.06 — Biên bản họp Hội đồng',
                ),
              ),
              const SizedBox(height: 10),
              TextField(
                controller: _moTaCtrl,
                maxLines: 2,
                decoration: const InputDecoration(
                  labelText: 'Mô tả ngắn',
                  hintText: 'Dùng cho mục đích gì, đối tượng áp dụng...',
                ),
              ),
              const SizedBox(height: 14),
              OutlinedButton.icon(
                onPressed: _uploading ? null : _pickFile,
                icon: const Icon(Icons.attach_file),
                label: Text(
                  _pickedName == null
                      ? 'Chọn tệp biểu mẫu (.pdf, .docx, .xlsx...)'
                      : 'Đã chọn: $_pickedName (${_formatFileSize(_pickedBytes?.length ?? 0)})',
                ),
              ),
              const SizedBox(height: 8),
              MessageBanner(error: _localErr),
            ],
          ),
        ),
      ),
      actions: [
        TextButton(
          onPressed: _uploading ? null : () => Navigator.pop(context),
          child: const Text('Hủy'),
        ),
        FilledButton(
          onPressed: _uploading ? null : _submit,
          child: _uploading
              ? const SizedBox(
                  width: 16,
                  height: 16,
                  child: CircularProgressIndicator(
                    strokeWidth: 2,
                    color: Colors.white,
                  ),
                )
              : const Text('Đăng biểu mẫu'),
        ),
      ],
    );
  }
}

class _UploadFileDialog extends StatefulWidget {
  final NghiepVuViewModel viewModel;
  final List<DeTai> topics;
  final String initialMaDeTai, filterMaDeTai, filterQ, filterLoai;

  const _UploadFileDialog({
    required this.viewModel,
    required this.topics,
    required this.initialMaDeTai,
    required this.filterMaDeTai,
    required this.filterQ,
    required this.filterLoai,
  });

  @override
  State<_UploadFileDialog> createState() => _UploadFileDialogState();
}

class _UploadFileDialogState extends State<_UploadFileDialog> {
  late final TextEditingController _maCtrl;
  String _selectedMaDeTai = '';
  String _loaiTaiLieu = 'THUYET_MINH';
  String _cheDoXem = 'CHI_MINH_TOI';
  String? _pickedName;
  Uint8List? _pickedBytes;
  bool _uploading = false;
  String? _localErr;

  @override
  void initState() {
    super.initState();
    final hasInit = widget.topics.any(
      (t) => t.maDeTai == widget.initialMaDeTai,
    );
    _selectedMaDeTai = hasInit
        ? widget.initialMaDeTai
        : (widget.topics.isNotEmpty
              ? widget.topics.first.maDeTai
              : widget.initialMaDeTai);
    _maCtrl = TextEditingController(text: _selectedMaDeTai);
  }

  @override
  void dispose() {
    _maCtrl.dispose();
    super.dispose();
  }

  Future<void> _pickFile() async {
    final picked = await pickLocalFile();
    if (picked != null && mounted) {
      setState(() {
        _pickedName = picked.name;
        _pickedBytes = picked.bytes;
        _localErr = null;
      });
    }
  }

  Future<void> _submit() async {
    final ma = (widget.topics.isNotEmpty ? _selectedMaDeTai : _maCtrl.text)
        .trim()
        .toUpperCase();
    if (ma.isEmpty) {
      setState(() => _localErr = 'Vui lòng chọn đề tài.');
      return;
    }
    if (_pickedName == null || _pickedBytes == null) {
      setState(() => _localErr = 'Vui lòng chọn tệp tài liệu để tải lên.');
      return;
    }
    setState(() {
      _uploading = true;
      _localErr = null;
    });
    final ok = await widget.viewModel.uploadTaiLieu(
      maDeTai: ma,
      loaiTaiLieu: _loaiTaiLieu,
      cheDoXem: _cheDoXem,
      filename: _pickedName!,
      bytes: _pickedBytes!,
      filterMaDeTai: widget.filterMaDeTai,
      filterQ: widget.filterQ,
      filterLoai: widget.filterLoai,
    );
    if (!mounted) return;
    if (ok) {
      Navigator.pop(context);
    } else {
      setState(() {
        _uploading = false;
        _localErr = widget.viewModel.error ?? 'Upload thất bại';
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    return AlertDialog(
      title: const Text('📤 Nộp tài liệu đề tài NCKH'),
      content: SizedBox(
        width: 480,
        child: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              if (widget.topics.isNotEmpty)
                QnuSearchDropdown(
                  value: _selectedMaDeTai,
                  labelText: 'Chọn hoặc tìm đề tài *',
                  items: {
                    for (final t in widget.topics)
                      t.maDeTai: '${t.maDeTai} — ${t.tenDeTai}',
                  },
                  onSelected: (v) => setState(() => _selectedMaDeTai = v),
                )
              else
                TextField(
                  controller: _maCtrl,
                  decoration: const InputDecoration(labelText: 'Mã đề tài *'),
                ),
              const SizedBox(height: 10),
              QnuDropdown<String>(
                value: _loaiTaiLieu,
                labelText: 'Loại tài liệu *',
                items: const {
                  'THUYET_MINH': 'Bản thuyết minh',
                  'BAO_CAO_TIEN_DO': 'Báo cáo tiến độ',
                  'BAO_CAO_NGHIEM_THU': 'Báo cáo nghiệm thu',
                },
                onChanged: (v) => setState(() => _loaiTaiLieu = v),
              ),
              const SizedBox(height: 10),
              QnuDropdown<String>(
                value: _cheDoXem,
                labelText: 'Quyền xem tài liệu',
                items: const {
                  'CHI_MINH_TOI': 'Nội bộ nhóm & Hội đồng',
                  'CONG_KHAI': 'Công khai',
                },
                onChanged: (v) => setState(() => _cheDoXem = v),
              ),
              const SizedBox(height: 14),
              OutlinedButton.icon(
                onPressed: _uploading ? null : _pickFile,
                icon: const Icon(Icons.attach_file),
                label: Text(
                  _pickedName == null
                      ? 'Chọn tệp từ máy (.pdf, .docx, .xlsx, .zip...)'
                      : 'Đã chọn: $_pickedName (${_formatFileSize(_pickedBytes?.length ?? 0)})',
                ),
              ),
              const SizedBox(height: 8),
              MessageBanner(error: _localErr),
            ],
          ),
        ),
      ),
      actions: [
        TextButton(
          onPressed: _uploading ? null : () => Navigator.pop(context),
          child: const Text('Hủy'),
        ),
        FilledButton(
          onPressed: _uploading ? null : _submit,
          child: _uploading
              ? const SizedBox(
                  width: 16,
                  height: 16,
                  child: CircularProgressIndicator(
                    strokeWidth: 2,
                    color: Colors.white,
                  ),
                )
              : const Text('Tải lên'),
        ),
      ],
    );
  }
}
