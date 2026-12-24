import 'package:flutter/material.dart';

import '../../models/hoat_dong.dart';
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
  int _activeTab = 0;

  @override
  void initState() {
    super.initState();
    final canAudit =
        widget.authViewModel.currentUser?.isAdminOrManager ?? false;
    if (widget.deTaiViewModel.khoaList.isEmpty) {
      widget.deTaiViewModel.initCatalog();
    }
    widget.viewModel.loadThongKe(khoa: _selectedKhoa, includeAudit: canAudit);
  }

  String _tenKhoaDisplay(String maKhoa) {
    for (final k in widget.deTaiViewModel.khoaList) {
      if (k.maKhoa == maKhoa) return '${k.maKhoa} — ${k.tenKhoa}';
    }
    return maKhoa;
  }

  @override
  Widget build(BuildContext context) {
    final vm = widget.viewModel;
    final canAudit =
        widget.authViewModel.currentUser?.isAdminOrManager ?? false;

    return PageBox(
      maxWidth: 1180,
      subtitle: 'BÁO CÁO & GIÁM SÁT TOÀN TRƯỜNG',
      title: 'THỐNG KÊ NGHIÊN CỨU KHOA HỌC & KIỂM TOÁN',
      trailing: _buildHeaderControls(vm, canAudit),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          if (canAudit) _buildTabChips(),
          ListenableBuilder(
            listenable: vm,
            builder: (context, _) => Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                MessageBanner(error: vm.error, success: vm.successMsg),
                if (_activeTab == 0 || !canAudit)
                  _buildStats(vm)
                else
                  _buildAudit(vm),
              ],
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildHeaderControls(NghiepVuViewModel vm, bool canAudit) {
    return Wrap(
      spacing: 10,
      runSpacing: 8,
      crossAxisAlignment: WrapCrossAlignment.center,
      children: [
        SizedBox(
          width: 260,
          child: ListenableBuilder(
            listenable: widget.deTaiViewModel,
            builder: (context, _) => KhoaDropdown(
              khoaList: widget.deTaiViewModel.khoaList,
              value: _selectedKhoa,
              allLabel: 'Toàn trường QNU (12 Khoa)',
              labelText: 'Phạm vi Khoa',
              onChanged: (v) {
                setState(() => _selectedKhoa = v);
                vm.loadThongKe(khoa: _selectedKhoa, includeAudit: canAudit);
              },
            ),
          ),
        ),
        if (canAudit)
          FilledButton.icon(
            style: FilledButton.styleFrom(
              backgroundColor: const Color(0xFF15803D),
            ),
            onPressed: () => vm.xuatBaoCaoExcel(khoa: _selectedKhoa),
            icon: const Icon(Icons.download_rounded, size: 18),
            label: const Text('Xuất Excel (.csv)'),
          ),
      ],
    );
  }

  Widget _buildTabChips() {
    return Padding(
      padding: const EdgeInsets.only(bottom: 14),
      child: Wrap(
        spacing: 8,
        children: [
          ChoiceChip(
            label: const Text('📊 Tổng hợp số liệu (12 Khoa)'),
            selected: _activeTab == 0,
            onSelected: (_) => setState(() => _activeTab = 0),
          ),
          ChoiceChip(
            label: const Text('🔐 Nhật ký Kiểm toán (Audit Log SHA-256)'),
            selected: _activeTab == 1,
            onSelected: (_) => setState(() => _activeTab = 1),
          ),
        ],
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

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        _buildMetricCards(tk),
        if (vm.tiLeKetQua != null) _buildProgressCard(vm.tiLeKetQua!),
        if (vm.thongKeTheoKhoa.isNotEmpty) _buildKhoaTable(vm.thongKeTheoKhoa),
      ],
    );
  }

  Widget _buildMetricCards(ThongKeTrangThai tk) {
    return Wrap(
      spacing: 12,
      runSpacing: 12,
      children: [
        _metricCard('Tổng số đề tài', tk.tongSoDeTai, QnuColors.navy),
        _metricCard('Chờ duyệt ĐC', tk.choDuyet, const Color(0xFFD97706)),
        _metricCard('Đã duyệt', tk.daDuyet, const Color(0xFF2563EB)),
        _metricCard('Đang thực hiện', tk.dangThucHien, const Color(0xFF0284C7)),
        _metricCard('Chờ nghiệm thu', tk.choNghiemThu, const Color(0xFF7C3AED)),
        _metricCard('Đã nghiệm thu', tk.daNghiemThu, const Color(0xFF16A34A)),
        _metricCard('Từ chối', tk.tuChoi, const Color(0xFFDC2626)),
        _metricCard('Đã hủy', tk.daHuy, QnuColors.crimson),
        if (tk.choHuy > 0)
          _metricCard('Chờ hủy 24h', tk.choHuy, const Color(0xFF9333EA)),
      ],
    );
  }

  Widget _buildProgressCard(Map<String, dynamic> tiLe) {
    final ratio = (((tiLe['tyLeDatPhanTram'] as num?)?.toDouble() ?? 0) / 100)
        .clamp(0.0, 1.0);
    return Padding(
      padding: const EdgeInsets.only(top: 16),
      child: Card(
        child: Padding(
          padding: const EdgeInsets.all(16),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                'Tỷ lệ hoàn thành nghiệm thu — ${tiLe['kyBaoCao'] ?? 'Toàn trường QNU'}',
                style: const TextStyle(
                  fontWeight: FontWeight.w700,
                  color: QnuColors.navyDark,
                  fontSize: 15,
                ),
              ),
              const SizedBox(height: 10),
              LinearProgressIndicator(
                value: ratio,
                minHeight: 10,
                borderRadius: BorderRadius.circular(6),
                color: const Color(0xFF16A34A),
                backgroundColor: const Color(0xFFE2E8F0),
              ),
              const SizedBox(height: 8),
              Text(
                'Đạt nghiệm thu: ${tiLe['soLuongDat'] ?? 0} / ${tiLe['tongSo'] ?? 0} đề tài (${tiLe['tyLeDatPhanTram'] ?? 0}%)  •  Không đạt / Hủy: ${tiLe['soLuongKhongDat'] ?? 0}',
                style: const TextStyle(fontSize: 13, color: QnuColors.text),
              ),
            ],
          ),
        ),
      ),
    );
  }

  Widget _buildKhoaTable(List<Map<String, dynamic>> rows) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        const SizedBox(height: 20),
        const Text(
          'PHÂN BỐ ĐỀ TÀI NCKH THEO TỪNG KHOA — TRƯỜNG ĐẠI HỌC QUY NHƠN',
          style: TextStyle(
            color: QnuColors.navyDark,
            fontSize: 15,
            fontWeight: FontWeight.w800,
          ),
        ),
        const SizedBox(height: 10),
        DataTableBox(
          minWidth: 860,
          columnWidths: const {
            0: FlexColumnWidth(2.2),
            1: FixedColumnWidth(90),
            2: FixedColumnWidth(95),
            3: FixedColumnWidth(110),
            4: FixedColumnWidth(95),
            5: FixedColumnWidth(95),
            6: FixedColumnWidth(100),
            7: FixedColumnWidth(115),
          },
          headers: const [
            'Khoa / Đơn vị',
            'Tổng ĐT',
            'Chờ duyệt',
            'Đang làm',
            'Chờ NT',
            'Đã NT',
            'Hủy/TC',
            'Tỷ lệ đạt',
          ],
          rightAlignHeaders: const {1, 2, 3, 4, 5, 6, 7},
          rows: [for (final row in rows) _buildKhoaRow(row)],
        ),
      ],
    );
  }

  TableRow _buildKhoaRow(Map<String, dynamic> row) {
    return TableRow(
      children: [
        Padding(
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 11),
          child: Text(
            _tenKhoaDisplay('${row['maKhoa'] ?? ''}'),
            style: const TextStyle(
              fontWeight: FontWeight.w700,
              color: QnuColors.navyDark,
              fontSize: 13,
            ),
          ),
        ),
        _Td('${row['tongSo'] ?? 0}', bold: true),
        _Td('${row['choDuyet'] ?? 0}'),
        _Td('${row['dangThucHien'] ?? 0}'),
        _Td('${row['choNghiemThu'] ?? 0}'),
        _Td('${row['daNghiemThu'] ?? 0}', color: const Color(0xFF15803D)),
        _Td('${row['huyTuChoi'] ?? 0}', color: QnuColors.crimson),
        _Td('${row['tyLeDat'] ?? 0}%', bold: true, color: QnuColors.navy),
      ],
    );
  }

  Widget _buildAudit(NghiepVuViewModel vm) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Wrap(
          spacing: 10,
          runSpacing: 8,
          children: [
            FilledButton.icon(
              style: FilledButton.styleFrom(backgroundColor: QnuColors.navy),
              onPressed: vm.verifyAuditChain,
              icon: const Icon(Icons.verified_user_outlined, size: 18),
              label: const Text('Xác minh chuỗi băm SHA-256'),
            ),
            OutlinedButton.icon(
              onPressed: vm.loadAuditLogs,
              icon: const Icon(Icons.refresh, size: 18),
              label: const Text('Tải lại nhật ký'),
            ),
          ],
        ),
        const SizedBox(height: 12),
        if (vm.auditLogs.isEmpty)
          const Card(
            child: Padding(
              padding: EdgeInsets.all(24),
              child: Center(child: Text('Chưa có bản ghi kiểm toán nào.')),
            ),
          )
        else
          Column(
            children: [
              for (final a in vm.auditLogs.take(50)) _buildAuditCard(a),
            ],
          ),
      ],
    );
  }

  Widget _buildAuditCard(Map<String, dynamic> a) {
    return Card(
      margin: const EdgeInsets.only(bottom: 8),
      child: ListTile(
        leading: const Icon(Icons.history, color: QnuColors.navy),
        title: Text(
          '${a['action']} — ${a['resourceId'] ?? ''} (${a['actorRole'] ?? ''}: ${a['actorUser'] ?? ''})',
          style: const TextStyle(fontWeight: FontWeight.w600, fontSize: 13),
        ),
        subtitle: Text(
          '${a['detail'] ?? ''}\nThời gian: ${a['createdAt'] ?? ''} • Khoa: ${a['actorMaKhoa'] ?? 'QNU'}',
          style: const TextStyle(fontSize: 12),
        ),
      ),
    );
  }

  Widget _metricCard(String label, int value, Color color) {
    return SizedBox(
      width: 180,
      child: Card(
        elevation: 1.5,
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                label,
                style: const TextStyle(
                  fontSize: 12,
                  color: QnuColors.textMuted,
                  fontWeight: FontWeight.w600,
                ),
              ),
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
    );
  }
}

class _Td extends StatelessWidget {
  final String text;
  final bool bold;
  final Color? color;

  const _Td(this.text, {this.bold = false, this.color});

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 11),
      child: Text(
        text,
        textAlign: TextAlign.right,
        style: TextStyle(
          fontWeight: bold ? FontWeight.w700 : FontWeight.w500,
          color: color ?? QnuColors.text,
          fontSize: 13,
        ),
      ),
    );
  }
}
