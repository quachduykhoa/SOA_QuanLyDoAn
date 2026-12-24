import 'package:flutter/material.dart';

import '../../models/hoat_dong.dart';
import '../../viewmodels/nghiep_vu_view_model.dart';
import '../layout/qnu_theme.dart';
import '../widgets/common_widgets.dart';

class NhanSuView extends StatefulWidget {
  final NghiepVuViewModel viewModel;

  const NhanSuView({super.key, required this.viewModel});

  @override
  State<NhanSuView> createState() => _NhanSuViewState();
}

class _NhanSuViewState extends State<NhanSuView> {
  final _searchCtrl = TextEditingController();
  String _query = '';

  @override
  void initState() {
    super.initState();
    widget.viewModel.loadNhanSu();
  }

  @override
  void dispose() {
    _searchCtrl.dispose();
    super.dispose();
  }

  bool _matches(List<String> fields) {
    if (_query.isEmpty) return true;
    final q = _query.toLowerCase();
    return fields.any((f) => f.toLowerCase().contains(q));
  }

  @override
  Widget build(BuildContext context) {
    final vm = widget.viewModel;
    return DefaultTabController(
      length: 2,
      child: PageBox(
        maxWidth: 1120,
        title: 'ĐỘI NGŨ NHÀ KHOA HỌC & SINH VIÊN QNU',
        trailing: _buildSearchBox(),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            const TabBar(
              labelColor: QnuColors.navy,
              indicatorColor: QnuColors.navy,
              tabs: [
                Tab(text: 'Nhà khoa học (Giảng viên)'),
                Tab(text: 'Sinh viên'),
              ],
            ),
            const SizedBox(height: 10),
            SizedBox(
              height: 540,
              child: ListenableBuilder(
                listenable: vm,
                builder: (context, _) => _buildTabContent(vm),
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildSearchBox() {
    return SizedBox(
      width: 300,
      child: TextField(
        controller: _searchCtrl,
        decoration: InputDecoration(
          hintText: 'Tìm theo mã, họ tên, khoa, lớp...',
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
        onChanged: (v) => setState(() => _query = v.trim()),
      ),
    );
  }

  Widget _buildTabContent(NghiepVuViewModel vm) {
    if (vm.isLoading) return const Center(child: CircularProgressIndicator());
    if (vm.error != null) {
      return Center(
        child: Text(
          vm.error!,
          style: const TextStyle(color: QnuColors.crimson),
        ),
      );
    }
    final gvs = vm.giangVienList
        .where(
          (gv) => _matches([
            gv.maGv,
            gv.hoTen,
            gv.khoa,
            gv.boMon,
            gv.hocVi,
            gv.huongNghienCuu,
          ]),
        )
        .toList();
    final svs = vm.sinhVienList
        .where((sv) => _matches([sv.maSv, sv.hoTen, sv.khoa, sv.lop, sv.email]))
        .toList();
    return TabBarView(
      children: [_buildLecturerList(gvs), _buildStudentList(svs)],
    );
  }

  Widget _buildLecturerList(List<GiangVien> list) {
    if (list.isEmpty) {
      return const Center(child: Text('Không tìm thấy giảng viên phù hợp.'));
    }
    return ListView.builder(
      itemCount: list.length,
      itemBuilder: (_, i) {
        final gv = list[i];
        return Card(
          child: ListTile(
            leading: const Icon(Icons.school, color: QnuColors.navy),
            title: Text(
              '${gv.hoTen} (${gv.maGv}) — ${gv.hocVi}',
              style: const TextStyle(fontWeight: FontWeight.w600),
            ),
            subtitle: Text('${gv.khoa} • ${gv.boMon} • ${gv.huongNghienCuu}'),
          ),
        );
      },
    );
  }

  Widget _buildStudentList(List<SinhVien> list) {
    if (list.isEmpty) {
      return const Center(child: Text('Không tìm thấy sinh viên phù hợp.'));
    }
    return ListView.builder(
      itemCount: list.length,
      itemBuilder: (_, i) {
        final sv = list[i];
        return Card(
          child: ListTile(
            leading: const Icon(Icons.person, color: QnuColors.navy),
            title: Text(
              '${sv.hoTen} (${sv.maSv})',
              style: const TextStyle(fontWeight: FontWeight.w600),
            ),
            subtitle: Text(
              'Khoa: ${sv.khoa} • Lớp: ${sv.lop} • GPA: ${sv.gpa} • ${sv.email}',
            ),
            trailing: statusBadge(sv.trangThai),
          ),
        );
      },
    );
  }
}
