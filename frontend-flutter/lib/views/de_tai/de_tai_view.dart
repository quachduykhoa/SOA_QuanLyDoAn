import 'package:flutter/material.dart';

import '../../models/auth_user.dart';
import '../../models/de_tai.dart';
import '../../viewmodels/auth_view_model.dart';
import '../../viewmodels/de_tai_view_model.dart';
import '../../viewmodels/nghiep_vu_view_model.dart';
import '../layout/qnu_theme.dart';
import '../widgets/common_widgets.dart';
import 'de_tai_dialogs.dart';

class DeTaiView extends StatefulWidget {
  final DeTaiViewModel viewModel;
  final AuthViewModel authViewModel;
  final NghiepVuViewModel? nghiepVuViewModel;
  final String initialQuery;
  final void Function(String tab)? onNavigateTab;

  const DeTaiView({
    super.key,
    required this.viewModel,
    required this.authViewModel,
    this.nghiepVuViewModel,
    this.initialQuery = '',
    this.onNavigateTab,
  });

  @override
  State<DeTaiView> createState() => _DeTaiViewState();
}

class _DeTaiViewState extends State<DeTaiView> {
  final _searchCtrl = TextEditingController();

  @override
  void initState() {
    super.initState();
    _searchCtrl.text = widget.initialQuery;
    widget.viewModel.searchText = widget.initialQuery;
    widget.viewModel.initCatalog();
  }

  @override
  void dispose() {
    _searchCtrl.dispose();
    super.dispose();
  }

  void _openCreateDialog() => showCreateDeTaiDialog(
    context: context,
    viewModel: widget.viewModel,
    authViewModel: widget.authViewModel,
  );

  Future<void> _openTopicControlDialog(DeTai dt) => showTopicControlDialog(
    context: context,
    dt: dt,
    viewModel: widget.viewModel,
    authViewModel: widget.authViewModel,
    nghiepVuViewModel: widget.nghiepVuViewModel,
    onNavigateTab: widget.onNavigateTab,
  );

  @override
  Widget build(BuildContext context) {
    final vm = widget.viewModel;
    final user = widget.authViewModel.currentUser;

    return ListenableBuilder(
      listenable: vm,
      builder: (context, _) => PageBox(
        maxWidth: 1180,
        subtitle: 'QUẢN LÝ ĐỀ TÀI NGHIÊN CỨU KHOA HỌC',
        title: 'DANH MỤC ĐỀ TÀI - DỰ ÁN - SÁNG KIẾN',
        trailing: (user != null && !user.isAdmin)
            ? FilledButton.icon(
                onPressed: _openCreateDialog,
                icon: const Icon(Icons.add),
                label: const Text('Đề xuất đề tài mới'),
                style: FilledButton.styleFrom(
                  backgroundColor: QnuColors.crimson,
                ),
              )
            : null,
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            if (vm.activeDot != null) _buildActiveDotBanner(vm.activeDot!),
            MessageBanner(error: vm.error, success: vm.successMsg),
            if (!vm.isSemanticMode) _buildStageChips(vm),
            _buildFilterBar(vm, user),
            const SizedBox(height: 12),
            _buildContent(vm, user),
          ],
        ),
      ),
    );
  }

  Widget _buildActiveDotBanner(DotNghienCuu dot) {
    return Container(
      width: double.infinity,
      margin: const EdgeInsets.only(bottom: 12),
      padding: const EdgeInsets.all(12),
      decoration: BoxDecoration(
        color: const Color(0xFFF8FBFF),
        borderRadius: BorderRadius.circular(8),
        border: const Border(left: BorderSide(color: QnuColors.navy, width: 4)),
      ),
      child: Text(
        '📅 ${dot.maDot} — ${dot.tenDot} (${dot.tenGiaiDoanHienTai})',
        style: const TextStyle(
          color: QnuColors.navyDark,
          fontWeight: FontWeight.w600,
          fontSize: 13,
        ),
      ),
    );
  }

  Widget _buildStageChips(DeTaiViewModel vm) {
    const stages = [
      ('', 'Tất cả giai đoạn'),
      ('CHO_DUYET', '1. Chờ duyệt ĐC'),
      ('DA_DUYET', '2. Đã duyệt'),
      ('DANG_THUC_HIEN', '3. Đang thực hiện'),
      ('CHO_NGHIEM_THU', '4. Chờ nghiệm thu'),
      ('DA_NGHIEM_THU', '5. Đã nghiệm thu'),
    ];
    return Padding(
      padding: const EdgeInsets.only(bottom: 10),
      child: Wrap(
        spacing: 8,
        runSpacing: 6,
        children: [
          for (final (code, label) in stages)
            ChoiceChip(
              label: Text(label, style: const TextStyle(fontSize: 12)),
              selected: vm.filterStatus == code,
              onSelected: (_) {
                vm.filterStatus = code;
                vm.searchDeTai(page: 0);
              },
            ),
        ],
      ),
    );
  }

  Widget _buildFilterBar(DeTaiViewModel vm, AuthUser? user) {
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(12),
        child: Wrap(
          spacing: 10,
          runSpacing: 10,
          crossAxisAlignment: WrapCrossAlignment.center,
          children: [
            ChoiceChip(
              label: const Text('Tìm mặc định'),
              selected: !vm.isSemanticMode,
              onSelected: (_) {
                vm.isSemanticMode = false;
                vm.searchText = _searchCtrl.text;
                vm.searchDeTai(page: 0);
              },
            ),
            if (user != null)
              ChoiceChip(
                label: const Text('✨ Tìm kiếm AI'),
                selected: vm.isSemanticMode,
                onSelected: (_) {
                  vm.isSemanticMode = true;
                  vm.searchText = _searchCtrl.text;
                  vm.searchDeTai(page: 0);
                },
              ),
            SizedBox(
              width: 280,
              child: TextField(
                controller: _searchCtrl,
                decoration: const InputDecoration(
                  hintText: 'Mã, tên đề tài, GVHD...',
                  border: OutlineInputBorder(),
                  isDense: true,
                ),
                onSubmitted: (v) {
                  vm.searchText = v;
                  vm.searchDeTai(page: 0);
                },
              ),
            ),
            if (!vm.isSemanticMode && vm.khoaList.isNotEmpty)
              SizedBox(
                width: 260,
                child: KhoaDropdown(
                  khoaList: vm.khoaList,
                  value: vm.filterKhoa,
                  allLabel: 'Toàn trường (12 Khoa QNU)',
                  onChanged: (v) {
                    vm.filterKhoa = v;
                    vm.searchDeTai(page: 0);
                  },
                ),
              ),
            if (!vm.isSemanticMode) _buildStatusDropdown(vm),
            FilledButton(
              onPressed: () {
                vm.searchText = _searchCtrl.text;
                vm.searchDeTai(page: 0);
              },
              style: FilledButton.styleFrom(backgroundColor: QnuColors.navy),
              child: const Text('Tìm kiếm'),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildStatusDropdown(DeTaiViewModel vm) {
    return SizedBox(
      width: 170,
      child: DropdownButtonFormField<String>(
        key: ValueKey(vm.filterStatus),
        initialValue: vm.filterStatus,
        isExpanded: true,
        decoration: const InputDecoration(
          border: OutlineInputBorder(),
          isDense: true,
        ),
        items: const [
          DropdownMenuItem(value: '', child: Text('-- Trạng thái --')),
          DropdownMenuItem(value: 'CHO_DUYET', child: Text('Chờ duyệt')),
          DropdownMenuItem(value: 'DA_DUYET', child: Text('Đã duyệt')),
          DropdownMenuItem(
            value: 'DANG_THUC_HIEN',
            child: Text('Đang thực hiện'),
          ),
          DropdownMenuItem(
            value: 'CHO_NGHIEM_THU',
            child: Text('Chờ nghiệm thu'),
          ),
          DropdownMenuItem(
            value: 'DA_NGHIEM_THU',
            child: Text('Đã nghiệm thu'),
          ),
        ],
        onChanged: (v) {
          vm.filterStatus = v ?? '';
          vm.searchDeTai(page: 0);
        },
      ),
    );
  }

  Widget _buildContent(DeTaiViewModel vm, AuthUser? user) =>
      switch ((vm.isLoading, vm.isSemanticMode, vm.deTaiList.isEmpty)) {
        (true, _, _) => const Center(
          child: Padding(
            padding: EdgeInsets.all(40),
            child: CircularProgressIndicator(),
          ),
        ),
        (false, true, _) => _buildSemanticList(vm.semanticResults),
        (false, false, true) => const Center(
          child: Padding(
            padding: EdgeInsets.all(32),
            child: Text('Không có đề tài nào phù hợp.'),
          ),
        ),
        (false, false, false) => _buildDeTaiList(vm, user),
      };

  Widget _buildSemanticList(List<SemanticSearchItem> items) {
    if (items.isEmpty) {
      return const Padding(
        padding: EdgeInsets.all(24),
        child: Text(
          'Nhập từ khóa ý tưởng rồi bấm Tìm kiếm AI để đối chiếu độ tương đồng.',
        ),
      );
    }
    return Column(
      children: [
        for (final it in items)
          Card(
            margin: const EdgeInsets.only(bottom: 8),
            child: ListTile(
              leading: Chip(label: Text(it.loaiDoiTuong)),
              title: Text(
                it.tieuDe,
                style: const TextStyle(fontWeight: FontWeight.w600),
              ),
              subtitle: Text('${it.maDeTai} • ${it.moTaNgan}'),
              trailing: Text(
                '${(it.similarityScore * 100).toStringAsFixed(1)}%',
                style: const TextStyle(
                  color: QnuColors.navy,
                  fontWeight: FontWeight.bold,
                ),
              ),
            ),
          ),
      ],
    );
  }

  Widget _buildDeTaiList(DeTaiViewModel vm, AuthUser? user) {
    return Column(
      children: [
        Align(
          alignment: Alignment.centerLeft,
          child: Text(
            'Hiển thị ${vm.deTaiList.length} / ${vm.totalElements} đề tài (Trang ${vm.currentPage + 1}/${vm.totalPages})',
            style: const TextStyle(fontSize: 12, color: QnuColors.textMuted),
          ),
        ),
        const SizedBox(height: 8),
        DataTableBox(
          minWidth: 1140,
          borderRadius: 8,
          columnWidths: const {
            0: FixedColumnWidth(100),
            1: FlexColumnWidth(2.8),
            2: FlexColumnWidth(1.5),
            3: FlexColumnWidth(2.1),
            4: FixedColumnWidth(150),
            5: FixedColumnWidth(165),
          },
          headers: const [
            'Mã',
            'Tên Đề Tài',
            'GVHD',
            'Thành Viên Thực Hiện',
            'Trạng Thái',
            'Thao Tác',
          ],
          rows: [for (final dt in vm.deTaiList) _buildRow(dt, vm, user)],
        ),
        const SizedBox(height: 12),
        _buildPagination(vm),
      ],
    );
  }

  TableRow _buildRow(DeTai dt, DeTaiViewModel vm, AuthUser? user) {
    return TableRow(
      children: [
        Padding(
          padding: const EdgeInsets.all(12),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                dt.maDeTai,
                style: const TextStyle(
                  fontWeight: FontWeight.w800,
                  color: QnuColors.navyDark,
                  fontSize: 13,
                ),
              ),
              const SizedBox(height: 2),
              Text(
                dt.maKhoa,
                style: const TextStyle(
                  fontSize: 10.5,
                  fontWeight: FontWeight.w700,
                  color: QnuColors.navy,
                ),
              ),
              if (dt.maDot != null)
                Text(
                  dt.maDot!,
                  style: const TextStyle(
                    fontSize: 10,
                    color: QnuColors.textMuted,
                  ),
                ),
            ],
          ),
        ),
        Padding(
          padding: const EdgeInsets.all(12),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                dt.tenDeTai,
                style: const TextStyle(
                  fontWeight: FontWeight.w700,
                  fontSize: 13.5,
                  color: QnuColors.text,
                ),
              ),
              const SizedBox(height: 2),
              Text(
                '${dt.linhVuc} • ${dt.moTa}',
                maxLines: 2,
                overflow: TextOverflow.ellipsis,
                style: const TextStyle(
                  fontSize: 12,
                  color: QnuColors.textMuted,
                ),
              ),
            ],
          ),
        ),
        Padding(
          padding: const EdgeInsets.all(12),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                dt.tenGvhd,
                style: const TextStyle(
                  fontSize: 13,
                  fontWeight: FontWeight.w600,
                ),
              ),
              Text(
                '${dt.maGvhd}${dt.khoaGvhd != null ? " • ${dt.khoaGvhd}" : ""}',
                style: const TextStyle(
                  fontSize: 11,
                  color: QnuColors.textMuted,
                ),
              ),
            ],
          ),
        ),
        Padding(
          padding: const EdgeInsets.all(12),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                'Sĩ số: ${dt.soLuongHienTai}/${dt.soLuongToiDa}',
                style: const TextStyle(
                  fontSize: 11.5,
                  color: QnuColors.textMuted,
                ),
              ),
              const SizedBox(height: 4),
              for (final tv in dt.thanhVienList)
                Padding(
                  padding: const EdgeInsets.only(bottom: 3),
                  child: Text(
                    '• ${tv.hoTen} (${tv.maSv}${tv.lop != null ? " · ${tv.lop}" : ""}${tv.khoa != null ? " · ${tv.khoa}" : ""})',
                    style: const TextStyle(
                      fontSize: 11.5,
                      color: Color(0xFF334155),
                    ),
                  ),
                ),
            ],
          ),
        ),
        Padding(
          padding: const EdgeInsets.all(12),
          child: statusBadge(dt.trangThai),
        ),
        _buildRowActions(dt, vm, user),
      ],
    );
  }

  Widget _buildRowActions(DeTai dt, DeTaiViewModel vm, AuthUser? user) {
    final canJoin =
        user != null &&
        user.isStudent &&
        dt.soLuongHienTai < dt.soLuongToiDa &&
        dt.trangThai == 'CHO_DUYET';
    return Padding(
      padding: const EdgeInsets.all(12),
      child: Wrap(
        spacing: 6,
        runSpacing: 6,
        children: [
          if (user != null && !user.isAdmin)
            FilledButton(
              style: FilledButton.styleFrom(
                backgroundColor: QnuColors.navy,
                padding: const EdgeInsets.symmetric(
                  horizontal: 10,
                  vertical: 6,
                ),
                minimumSize: Size.zero,
              ),
              onPressed: () => _openTopicControlDialog(dt),
              child: Text(
                dt.dangKyChoDuyetList.isNotEmpty
                    ? 'Điều hành (${dt.dangKyChoDuyetList.length})'
                    : 'Điều hành',
                style: const TextStyle(fontSize: 12),
              ),
            ),
          if (canJoin)
            OutlinedButton(
              style: OutlinedButton.styleFrom(
                padding: const EdgeInsets.symmetric(
                  horizontal: 10,
                  vertical: 6,
                ),
                minimumSize: Size.zero,
              ),
              onPressed: () => vm.dangKyThamGia(dt.maDeTai, user.maDinhDanh),
              child: const Text('Đăng ký', style: TextStyle(fontSize: 12)),
            ),
        ],
      ),
    );
  }

  Widget _buildPagination(DeTaiViewModel vm) {
    return Row(
      mainAxisAlignment: MainAxisAlignment.end,
      children: [
        OutlinedButton(
          onPressed: vm.currentPage > 0
              ? () => vm.searchDeTai(page: vm.currentPage - 1)
              : null,
          child: const Text('← Trang trước'),
        ),
        Padding(
          padding: const EdgeInsets.symmetric(horizontal: 14),
          child: Text('Trang ${vm.currentPage + 1} / ${vm.totalPages}'),
        ),
        OutlinedButton(
          onPressed: vm.currentPage + 1 < vm.totalPages
              ? () => vm.searchDeTai(page: vm.currentPage + 1)
              : null,
          child: const Text('Trang sau →'),
        ),
      ],
    );
  }
}
