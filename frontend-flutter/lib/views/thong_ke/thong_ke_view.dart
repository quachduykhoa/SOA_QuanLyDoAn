import 'package:flutter/material.dart';

import '../../viewmodels/auth_view_model.dart';
import '../../viewmodels/de_tai_view_model.dart';
import '../../viewmodels/nghiep_vu_view_model.dart';
import '../layout/qnu_theme.dart';
import '../widgets/common_widgets.dart';

class ThongKeView extends StatefulWidget {
  final NghiepVuViewModel viewModel;
  final AuthViewModel authViewModel;
  final DeTaiViewModel deTaiViewModel;

  const ThongKeView({
    super.key,
    required this.viewModel,
    required this.authViewModel,
    required this.deTaiViewModel,
  });

  @override
  State<ThongKeView> createState() => _ThongKeViewState();
}

class _ThongKeViewState extends State<ThongKeView> {
  String _selectedKhoa = '';
  String _selectedDot = '';

  @override
  void initState() {
    super.initState();
    Future.microtask(() {
      if (!mounted) return;
      if (widget.deTaiViewModel.dotList.isEmpty) {
        widget.deTaiViewModel.loadDots();
      } else if (widget.deTaiViewModel.khoaList.isEmpty) {
        widget.deTaiViewModel.loadKhoaList();
      }
      _reload();
    });
  }

  void _reload() => widget.viewModel.loadThongKe(
    khoa: _selectedKhoa,
    maDot: _selectedDot,
  );

  String _tenKhoaDisplay(String maKhoa) {
    final normalized = maKhoa.trim().toUpperCase();
    if (normalized == 'KHAC' || normalized.isEmpty) {
      return 'Khác / Chưa phân khoa';
    }
    for (final k in widget.deTaiViewModel.khoaList) {
      if (k.maKhoa.trim().toUpperCase() == normalized) {
        return '${k.maKhoa} — ${k.tenKhoa}';
      }
    }
    return maKhoa;
  }

  Widget _numCell(String text, {bool bold = false, Color? color}) => Text(
    text,
    textAlign: TextAlign.right,
    style: TextStyle(
      fontWeight: bold ? FontWeight.w700 : FontWeight.w500,
      color: color ?? QnuColors.text,
      fontSize: 13,
    ),
  );

  @override
  Widget build(BuildContext context) {
    final vm = widget.viewModel;
    final canExport =
        widget.authViewModel.currentUser?.isAdminOrManager ?? false;

    return PageBox(
      maxWidth: 1180,
      subtitle: 'BÁO CÁO & GIÁM SÁT TOÀN TRƯỜNG',
      title: 'THỐNG KÊ NGHIÊN CỨU KHOA HỌC',
      trailing: Wrap(
        spacing: 10,
        runSpacing: 8,
        crossAxisAlignment: WrapCrossAlignment.center,
        children: [
          ListenableBuilder(
            listenable: widget.deTaiViewModel,
            builder: (context, _) => Wrap(
              spacing: 10,
              runSpacing: 8,
              children: [
                SizedBox(
                  width: 230,
                  child: QnuDropdown<String>(
                    value: _selectedDot,
                    labelText: 'Đợt NCKH',
                    items: {
                      '': 'Tất cả đợt NCKH',
                      for (final d in widget.deTaiViewModel.dotList)
                        d.maDot: '${d.maDot} — ${d.tenDot}',
                    },
                    onChanged: (v) {
                      setState(() => _selectedDot = v);
                      _reload();
                    },
                  ),
                ),
                SizedBox(
                  width: 240,
                  child: KhoaDropdown(
                    khoaList: widget.deTaiViewModel.khoaList,
                    value: _selectedKhoa,
                    allLabel: 'Toàn trường',
                    labelText: 'Phạm vi Khoa',
                    onChanged: (v) {
                      setState(() => _selectedKhoa = v);
                      _reload();
                    },
                  ),
                ),
              ],
            ),
          ),
          if (canExport)
            FilledButton.icon(
              style: FilledButton.styleFrom(
                backgroundColor: const Color(0xFF15803D),
              ),
              onPressed: () => vm.xuatBaoCaoExcel(
                khoa: _selectedKhoa,
                maDot: _selectedDot,
              ),
              icon: const Icon(Icons.download_rounded, size: 18),
              label: const Text('Xuất CSV'),
            ),
        ],
      ),
      child: ListenableBuilder(
        listenable: Listenable.merge([vm, widget.deTaiViewModel]),
        builder: (context, _) => Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            MessageBanner(error: vm.error, success: vm.successMsg),
            _buildStats(vm),
          ],
        ),
      ),
    );
  }

  Widget _buildStats(NghiepVuViewModel vm) {
    final tk = vm.thongKe;
    if (vm.isLoading) {
      return const Center(
        child: Padding(
          padding: EdgeInsets.all(40),
          child: CircularProgressIndicator(),
        ),
      );
    }
    if (tk == null) return const Text('Chưa có dữ liệu thống kê.');

    final metrics = [
      ('Tổng số đề tài', tk.tongSoDeTai, QnuColors.navy),
      ('Chờ duyệt ĐC', tk.choDuyet, const Color(0xFFD97706)),
      ('Đã duyệt', tk.daDuyet, const Color(0xFF2563EB)),
      ('Đang thực hiện', tk.dangThucHien, const Color(0xFF0284C7)),
      ('Chờ nghiệm thu', tk.choNghiemThu, const Color(0xFF7C3AED)),
      ('Đã nghiệm thu', tk.daNghiemThu, const Color(0xFF16A34A)),
      ('Từ chối', tk.tuChoi, const Color(0xFFDC2626)),
      ('Đã hủy', tk.daHuy, QnuColors.crimson),
      if (tk.choHuy > 0) ('Chờ hủy 24h', tk.choHuy, const Color(0xFF9333EA)),
    ];
    final tiLe = vm.tiLeKetQua;

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Wrap(
          spacing: 12,
          runSpacing: 12,
          children: [
            for (final (label, value, color) in metrics)
              SizedBox(
                width: 180,
                child: Card(
                  elevation: 1.5,
                  child: Padding(
                    padding: const EdgeInsets.symmetric(
                      horizontal: 16,
                      vertical: 14,
                    ),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(label, style: QnuText.muted),
                        const SizedBox(height: 6),
                        Text(
                          '$value',
                          style: TextStyle(
                            fontSize: 26,
                            fontWeight: FontWeight.w800,
                            color: color,
                          ),
                        ),
                      ],
                    ),
                  ),
                ),
              ),
          ],
        ),
        if (tiLe != null) _buildPassRateCard(tiLe),
        if (vm.thongKeTheoKhoa.isNotEmpty) _buildFacultyTable(vm),
      ],
    );
  }

  Widget _buildPassRateCard(Map<String, dynamic> tiLe) {
    final pct = ((tiLe['tyLeDatPhanTram'] as num?)?.toDouble() ?? 0);
    return Padding(
      padding: const EdgeInsets.only(top: 16),
      child: Card(
        child: Padding(
          padding: const EdgeInsets.all(16),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                'Tỷ lệ đã nghiệm thu — ${tiLe['kyBaoCao'] ?? 'Toàn trường QNU'}',
                style: QnuText.h2,
              ),
              const SizedBox(height: 10),
              LinearProgressIndicator(
                value: (pct / 100).clamp(0.0, 1.0),
                minHeight: 10,
                borderRadius: BorderRadius.circular(6),
                color: const Color(0xFF16A34A),
                backgroundColor: const Color(0xFFE2E8F0),
              ),
              const SizedBox(height: 8),
              Text(
                'Đã nghiệm thu: ${tiLe['soLuongDat'] ?? 0} / ${tiLe['tongSo'] ?? 0} đề tài ($pct%)  •  Hủy / Từ chối: ${tiLe['soLuongKhongDat'] ?? 0}',
                style: const TextStyle(fontSize: 13, color: QnuColors.text),
              ),
            ],
          ),
        ),
      ),
    );
  }

  Widget _buildFacultyTable(NghiepVuViewModel vm) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        const SizedBox(height: 20),
        const Text(
          'PHÂN BỐ ĐỀ TÀI NCKH THEO TỪNG KHOA — TRƯỜNG ĐẠI HỌC QUY NHƠN',
          style: QnuText.h2,
        ),
        const SizedBox(height: 10),
        DataTableBox(
          minWidth: 880,
          columnWidths: const {
            0: FlexColumnWidth(2.2),
            1: FixedColumnWidth(85),
            2: FixedColumnWidth(90),
            3: FixedColumnWidth(125),
            4: FixedColumnWidth(85),
            5: FixedColumnWidth(85),
            6: FixedColumnWidth(95),
            7: FixedColumnWidth(125),
          },
          headers: const [
            'Khoa / Đơn vị',
            'Tổng ĐT',
            'Chờ duyệt',
            'Đang triển khai',
            'Chờ NT',
            'Đã NT',
            'Hủy/TC',
            'Tỷ lệ NT',
          ],
          rightAlignHeaders: const {1, 2, 3, 4, 5, 6, 7},
          cellRows: [
            for (final r in vm.thongKeTheoKhoa)
              [
                Text(
                  _tenKhoaDisplay('${r['maKhoa'] ?? ''}'),
                  style: QnuText.bold,
                ),
                _numCell('${r['tongSo'] ?? 0}', bold: true),
                _numCell('${r['choDuyet'] ?? 0}'),
                _numCell('${r['dangThucHien'] ?? 0}'),
                _numCell('${r['choNghiemThu'] ?? 0}'),
                _numCell(
                  '${r['daNghiemThu'] ?? 0}',
                  color: const Color(0xFF15803D),
                ),
                _numCell('${r['huyTuChoi'] ?? 0}', color: QnuColors.crimson),
                _numCell(
                  '${r['tyLeDat'] ?? 0}%',
                  bold: true,
                  color: QnuColors.navy,
                ),
              ],
          ],
        ),
      ],
    );
  }
}
