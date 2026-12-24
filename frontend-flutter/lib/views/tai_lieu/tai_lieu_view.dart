import 'dart:typed_data';

import 'package:flutter/material.dart';

import '../../data/web_file_helper.dart';
import '../../models/hoat_dong.dart';
import '../../viewmodels/auth_view_model.dart';
import '../../viewmodels/nghiep_vu_view_model.dart';
import '../layout/qnu_theme.dart';
import '../widgets/common_widgets.dart';

String _formatFileSize(int bytes) {
  if (bytes <= 0) return '—';
  if (bytes < 1024) return '$bytes B';
  if (bytes < 1024 * 1024) return '${(bytes / 1024).toStringAsFixed(1)} KB';
  return '${(bytes / (1024 * 1024)).toStringAsFixed(2)} MB';
}

class TaiLieuView extends StatefulWidget {
  final NghiepVuViewModel viewModel;
  final AuthViewModel? authViewModel;

  const TaiLieuView({super.key, required this.viewModel, this.authViewModel});

  @override
  State<TaiLieuView> createState() => _TaiLieuViewState();
}

class _TaiLieuViewState extends State<TaiLieuView> {
  final _searchCtrl = TextEditingController();
  final _maDeTaiFilterCtrl = TextEditingController();
  String _loaiFilter = '';
  int _activeTab = 0;

  @override
  void initState() {
    super.initState();
    if (widget.authViewModel?.currentUser != null) {
      widget.viewModel.loadTaiLieu();
    }
  }

  @override
  void dispose() {
    _searchCtrl.dispose();
    _maDeTaiFilterCtrl.dispose();
    super.dispose();
  }

  void _applyFilter() {
    widget.viewModel.loadTaiLieu(
      maDeTai: _maDeTaiFilterCtrl.text.trim().toUpperCase(),
      q: _searchCtrl.text.trim(),
      loaiTaiLieu: _loaiFilter,
    );
  }

  void _openUploadDialog() {
    showDialog(
      context: context,
      builder: (_) => _UploadFileDialog(
        viewModel: widget.viewModel,
        initialMaDeTai: _maDeTaiFilterCtrl.text.trim().isNotEmpty
            ? _maDeTaiFilterCtrl.text.trim().toUpperCase()
            : 'DT01',
        filterMaDeTai: _maDeTaiFilterCtrl.text.trim().toUpperCase(),
        filterQ: _searchCtrl.text.trim(),
        filterLoai: _loaiFilter,
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final vm = widget.viewModel;
    final isLoggedIn = widget.authViewModel?.currentUser != null;

    return ListenableBuilder(
      listenable: vm,
      builder: (context, _) => PageBox(
        maxWidth: 1180,
        subtitle: 'PHÒNG KHOA HỌC CÔNG NGHỆ & ĐỔI MỚI SÁNG TẠO — ĐH QUY NHƠN',
        title: 'KHO BIỂU MẪU CHUẨN QNU & HỒ SƠ TÀI LIỆU ĐỀ TÀI',
        trailing: (isLoggedIn && _activeTab == 1)
            ? FilledButton.icon(
                style: FilledButton.styleFrom(
                  backgroundColor: QnuColors.crimson,
                ),
                onPressed: _openUploadDialog,
                icon: const Icon(Icons.upload_file),
                label: const Text('Nộp tài liệu mới'),
              )
            : null,
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            _buildTabChips(vm, isLoggedIn),
            const SizedBox(height: 12),
            MessageBanner(error: vm.error, success: vm.successMsg),
            if (_activeTab == 0 || !isLoggedIn)
              _buildTemplatesSection(vm)
            else
              _buildProjectDocsSection(vm),
          ],
        ),
      ),
    );
  }

  Widget _buildTabChips(NghiepVuViewModel vm, bool isLoggedIn) {
    return Wrap(
      spacing: 8,
      children: [
        ChoiceChip(
          label: const Text('📄 Biểu mẫu chuẩn QNU (5 tệp gốc)'),
          selected: _activeTab == 0,
          onSelected: (_) => setState(() => _activeTab = 0),
        ),
        if (isLoggedIn)
          ChoiceChip(
            label: Text('🗂 Hồ sơ Tài liệu Đề tài (${vm.taiLieuList.length})'),
            selected: _activeTab == 1,
            onSelected: (_) {
              setState(() => _activeTab = 1);
              if (vm.taiLieuList.isEmpty) _applyFilter();
            },
          ),
      ],
    );
  }

  Widget _buildTemplatesSection(NghiepVuViewModel vm) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Container(
          width: double.infinity,
          margin: const EdgeInsets.only(bottom: 14),
          padding: const EdgeInsets.all(12),
          decoration: BoxDecoration(
            color: const Color(0xFFF8FBFF),
            borderRadius: BorderRadius.circular(8),
            border: const Border(
              left: BorderSide(color: QnuColors.navy, width: 4),
            ),
          ),
          child: const Text(
            'Toàn bộ 5 tệp bên dưới là văn bản Quy chế & Biểu mẫu Word (.docx) / PDF gốc tải trực tiếp từ Cổng Phòng KHCN & ĐMST Trường Đại học Quy Nhơn (pkhcn-dmst.qnu.edu.vn).',
            style: TextStyle(
              color: QnuColors.navyDark,
              fontSize: 13,
              fontWeight: FontWeight.w600,
            ),
          ),
        ),
        for (final t in qnuTemplates) _buildTemplateCard(t, vm),
      ],
    );
  }

  Widget _buildTemplateCard(QnuTemplate t, NghiepVuViewModel vm) {
    return Card(
      margin: const EdgeInsets.only(bottom: 10),
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
        child: Row(
          children: [
            Container(
              width: 48,
              height: 44,
              alignment: Alignment.center,
              decoration: BoxDecoration(
                color: t.color,
                borderRadius: BorderRadius.circular(8),
              ),
              child: Text(
                t.ext,
                style: const TextStyle(
                  color: Colors.white,
                  fontWeight: FontWeight.w800,
                  fontSize: 12,
                ),
              ),
            ),
            const SizedBox(width: 16),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    t.title,
                    style: const TextStyle(
                      fontWeight: FontWeight.w700,
                      fontSize: 14.5,
                      color: QnuColors.navyDark,
                    ),
                  ),
                  const SizedBox(height: 3),
                  Text(
                    t.description,
                    style: const TextStyle(
                      color: QnuColors.textMuted,
                      fontSize: 12.5,
                    ),
                  ),
                ],
              ),
            ),
            const SizedBox(width: 12),
            FilledButton.icon(
              style: FilledButton.styleFrom(backgroundColor: QnuColors.navy),
              onPressed: () => vm.downloadBieuMauQnu(t.maMau, t.filename),
              icon: const Icon(Icons.download_rounded, size: 18),
              label: const Text('Tải về'),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildProjectDocsSection(NghiepVuViewModel vm) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        _buildFilterBar(),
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
          _buildDocsTable(vm),
      ],
    );
  }

  Widget _buildFilterBar() {
    return Card(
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
                  border: OutlineInputBorder(),
                  isDense: true,
                ),
                onSubmitted: (_) => _applyFilter(),
              ),
            ),
            SizedBox(
              width: 210,
              child: DropdownButtonFormField<String>(
                initialValue: _loaiFilter,
                isExpanded: true,
                decoration: const InputDecoration(
                  labelText: 'Loại tài liệu',
                  border: OutlineInputBorder(),
                  isDense: true,
                ),
                items: const [
                  DropdownMenuItem(value: '', child: Text('Tất cả loại')),
                  DropdownMenuItem(
                    value: 'THUYET_MINH',
                    child: Text('Bản Thuyết minh'),
                  ),
                  DropdownMenuItem(
                    value: 'BAO_CAO_TIEN_DO',
                    child: Text('Báo cáo tiến độ'),
                  ),
                  DropdownMenuItem(
                    value: 'BAO_CAO_NGHIEM_THU',
                    child: Text('Báo cáo nghiệm thu'),
                  ),
                ],
                onChanged: (v) {
                  setState(() => _loaiFilter = v ?? '');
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
                  border: OutlineInputBorder(),
                  isDense: true,
                ),
                onSubmitted: (_) => _applyFilter(),
              ),
            ),
            FilledButton.icon(
              onPressed: _applyFilter,
              style: FilledButton.styleFrom(backgroundColor: QnuColors.navy),
              icon: const Icon(Icons.search, size: 18),
              label: const Text('Lọc tài liệu'),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildDocsTable(NghiepVuViewModel vm) {
    return DataTableBox(
      minWidth: 1020,
      columnWidths: const {
        0: FixedColumnWidth(105),
        1: FlexColumnWidth(2.6),
        2: FixedColumnWidth(145),
        3: FixedColumnWidth(115),
        4: FixedColumnWidth(95),
        5: FixedColumnWidth(110),
        6: FixedColumnWidth(170),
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
      rows: [for (final tl in vm.taiLieuList) _buildDocRow(tl, vm)],
    );
  }

  TableRow _buildDocRow(TaiLieu tl, NghiepVuViewModel vm) {
    final isPdf = tl.tenFile.toLowerCase().endsWith('.pdf');
    return TableRow(
      children: [
        Padding(
          padding: const EdgeInsets.all(12),
          child: Text(
            tl.maDeTai,
            style: const TextStyle(
              fontWeight: FontWeight.w800,
              color: QnuColors.navyDark,
              fontSize: 13,
            ),
          ),
        ),
        Padding(
          padding: const EdgeInsets.all(12),
          child: Row(
            children: [
              Icon(
                isPdf
                    ? Icons.picture_as_pdf_outlined
                    : Icons.description_outlined,
                color: isPdf ? const Color(0xFFDC2626) : QnuColors.navy,
                size: 18,
              ),
              const SizedBox(width: 8),
              Expanded(
                child: Text(
                  tl.tenFile,
                  style: const TextStyle(
                    fontWeight: FontWeight.w600,
                    fontSize: 13,
                  ),
                ),
              ),
            ],
          ),
        ),
        Padding(
          padding: const EdgeInsets.all(12),
          child: statusBadge(tl.loaiTaiLieu),
        ),
        Padding(
          padding: const EdgeInsets.all(12),
          child: Text(
            tl.nguoiUpload,
            style: const TextStyle(fontSize: 12.5, color: QnuColors.textMuted),
          ),
        ),
        Padding(
          padding: const EdgeInsets.all(12),
          child: Text(
            _formatFileSize(tl.kichThuoc),
            style: const TextStyle(fontSize: 12.5),
          ),
        ),
        Padding(
          padding: const EdgeInsets.all(12),
          child: statusBadge(tl.cheDoXem),
        ),
        _buildDocActions(tl, vm),
      ],
    );
  }

  Widget _buildDocActions(TaiLieu tl, NghiepVuViewModel vm) {
    return Padding(
      padding: const EdgeInsets.all(10),
      child: Wrap(
        spacing: 6,
        runSpacing: 4,
        children: [
          FilledButton.icon(
            style: FilledButton.styleFrom(
              backgroundColor: QnuColors.navy,
              padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
              minimumSize: Size.zero,
            ),
            onPressed: () => vm.downloadTaiLieu(tl),
            icon: const Icon(Icons.download_rounded, size: 15),
            label: const Text('Tải về', style: TextStyle(fontSize: 12)),
          ),
          if (tl.canManage)
            OutlinedButton(
              style: OutlinedButton.styleFrom(
                foregroundColor: QnuColors.crimson,
                side: const BorderSide(color: Color(0xFFFECACA)),
                padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 6),
                minimumSize: Size.zero,
              ),
              onPressed: () => vm.deleteTaiLieu(
                tl,
                filterMaDeTai: _maDeTaiFilterCtrl.text.trim().toUpperCase(),
                filterQ: _searchCtrl.text.trim(),
                filterLoai: _loaiFilter,
              ),
              child: const Icon(Icons.delete_outline, size: 16),
            ),
        ],
      ),
    );
  }
}

class _UploadFileDialog extends StatefulWidget {
  final NghiepVuViewModel viewModel;
  final String initialMaDeTai;
  final String filterMaDeTai;
  final String filterQ;
  final String filterLoai;

  const _UploadFileDialog({
    required this.viewModel,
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
  String _loaiTaiLieu = 'THUYET_MINH';
  String _cheDoXem = 'CONG_KHAI';
  String? _pickedName;
  Uint8List? _pickedBytes;
  bool _uploading = false;
  String? _localErr;

  @override
  void initState() {
    super.initState();
    _maCtrl = TextEditingController(text: widget.initialMaDeTai);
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
    final ma = _maCtrl.text.trim().toUpperCase();
    if (ma.isEmpty) {
      setState(() => _localErr = 'Vui lòng nhập Mã đề tài.');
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
              TextField(
                controller: _maCtrl,
                decoration: const InputDecoration(
                  labelText: 'Mã đề tài * (VD: DT01)',
                  border: OutlineInputBorder(),
                  isDense: true,
                ),
              ),
              const SizedBox(height: 10),
              DropdownButtonFormField<String>(
                initialValue: _loaiTaiLieu,
                decoration: const InputDecoration(
                  labelText: 'Loại tài liệu *',
                  border: OutlineInputBorder(),
                  isDense: true,
                ),
                items: const [
                  DropdownMenuItem(
                    value: 'THUYET_MINH',
                    child: Text('Bản Thuyết minh đề tài (THUYET_MINH)'),
                  ),
                  DropdownMenuItem(
                    value: 'BAO_CAO_TIEN_DO',
                    child: Text('Báo cáo tiến độ (BAO_CAO_TIEN_DO)'),
                  ),
                  DropdownMenuItem(
                    value: 'BAO_CAO_NGHIEM_THU',
                    child: Text(
                      'Báo cáo tổng kết / Nghiệm thu (BAO_CAO_NGHIEM_THU)',
                    ),
                  ),
                ],
                onChanged: (v) =>
                    setState(() => _loaiTaiLieu = v ?? 'THUYET_MINH'),
              ),
              const SizedBox(height: 10),
              DropdownButtonFormField<String>(
                initialValue: _cheDoXem,
                decoration: const InputDecoration(
                  labelText: 'Quyền xem tài liệu',
                  border: OutlineInputBorder(),
                  isDense: true,
                ),
                items: const [
                  DropdownMenuItem(
                    value: 'CONG_KHAI',
                    child: Text('Công khai toàn cổng (CONG_KHAI)'),
                  ),
                  DropdownMenuItem(
                    value: 'CHI_MINH_TOI',
                    child: Text('Nội bộ nhóm & Hội đồng (CHI_MINH_TOI)'),
                  ),
                ],
                onChanged: (v) => setState(() => _cheDoXem = v ?? 'CONG_KHAI'),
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
              if (_localErr != null) ...[
                const SizedBox(height: 8),
                Text(
                  _localErr!,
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
          onPressed: _uploading ? null : () => Navigator.pop(context),
          child: const Text('Hủy'),
        ),
        FilledButton(
          style: FilledButton.styleFrom(backgroundColor: QnuColors.navy),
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
