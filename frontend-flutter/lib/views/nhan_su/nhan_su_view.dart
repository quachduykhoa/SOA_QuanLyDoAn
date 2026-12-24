import 'package:flutter/material.dart';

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

  bool _matches(List<String> fields) =>
      _query.isEmpty ||
      fields.any((f) => f.toLowerCase().contains(_query.toLowerCase()));

  @override
  Widget build(BuildContext context) {
    final vm = widget.viewModel;
    return DefaultTabController(
      length: 2,
      child: PageBox(
        maxWidth: 1120,
        title: 'ĐỘI NGŨ NHÀ KHOA HỌC & SINH VIÊN QNU',
        trailing: SizedBox(
          width: 300,
          child: SearchInput(
            controller: _searchCtrl,
            hintText: 'Tìm theo mã, họ tên, khoa, lớp...',
            query: _query,
            onChanged: (v) => setState(() => _query = v.trim()),
            onClear: () => setState(() => _query = ''),
          ),
        ),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            const TabBar(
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
                builder: (context, _) {
                  if (vm.isLoading) {
                    return const Center(child: CircularProgressIndicator());
                  }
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
                      .where(
                        (sv) => _matches([
                          sv.maSv,
                          sv.hoTen,
                          sv.khoa,
                          sv.lop,
                          sv.email,
                        ]),
                      )
                      .toList();
                  return TabBarView(
                    children: [
                      gvs.isEmpty
                          ? const Center(
                              child: Text('Không tìm thấy giảng viên phù hợp.'),
                            )
                          : ListView.builder(
                              itemCount: gvs.length,
                              itemBuilder: (_, i) {
                                final gv = gvs[i];
                                return Card(
                                  child: ListTile(
                                    leading: const Icon(
                                      Icons.school,
                                      color: QnuColors.navy,
                                    ),
                                    title: Text(
                                      '${gv.hoTen} (${gv.maGv}) — ${gv.hocVi}',
                                      style: const TextStyle(
                                        fontWeight: FontWeight.w600,
                                      ),
                                    ),
                                    subtitle: Text(
                                      '${gv.khoa} • ${gv.boMon} • ${gv.huongNghienCuu}',
                                    ),
                                  ),
                                );
                              },
                            ),
                      svs.isEmpty
                          ? const Center(
                              child: Text('Không tìm thấy sinh viên phù hợp.'),
                            )
                          : ListView.builder(
                              itemCount: svs.length,
                              itemBuilder: (_, i) {
                                final sv = svs[i];
                                return Card(
                                  child: ListTile(
                                    leading: const Icon(
                                      Icons.person,
                                      color: QnuColors.navy,
                                    ),
                                    title: Text(
                                      '${sv.hoTen} (${sv.maSv})',
                                      style: const TextStyle(
                                        fontWeight: FontWeight.w600,
                                      ),
                                    ),
                                    subtitle: Text(
                                      'Khoa: ${sv.khoa} • Lớp: ${sv.lop} • GPA: ${sv.gpa} • ${sv.email}',
                                    ),
                                    trailing: statusBadge(sv.trangThai),
                                  ),
                                );
                              },
                            ),
                    ],
                  );
                },
              ),
            ),
          ],
        ),
      ),
    );
  }
}
