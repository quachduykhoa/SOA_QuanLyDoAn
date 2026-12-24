import 'package:flutter/material.dart';

import '../../models/de_tai.dart';
import '../../models/hoat_dong.dart';
import '../../viewmodels/de_tai_view_model.dart';
import '../../viewmodels/nghiep_vu_view_model.dart';
import '../layout/qnu_theme.dart';
import '../widgets/common_widgets.dart';

class HomeView extends StatefulWidget {
  final NghiepVuViewModel viewModel;
  final DeTaiViewModel? deTaiViewModel;
  final void Function(String query) onSearchTopics;
  final void Function(String tab)? onNavigateTab;

  const HomeView({
    super.key,
    required this.viewModel,
    this.deTaiViewModel,
    required this.onSearchTopics,
    this.onNavigateTab,
  });

  @override
  State<HomeView> createState() => _HomeViewState();
}

class _HomeViewState extends State<HomeView> {
  final _searchCtrl = TextEditingController();

  @override
  void initState() {
    super.initState();
    widget.viewModel.loadThongKe();
    if (widget.deTaiViewModel != null &&
        widget.deTaiViewModel!.deTaiList.isEmpty) {
      widget.deTaiViewModel!.searchDeTai(page: 0);
    }
  }

  @override
  void dispose() {
    _searchCtrl.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final isWide = MediaQuery.of(context).size.width >= 960;
    return ListenableBuilder(
      listenable: Listenable.merge([
        widget.viewModel,
        if (widget.deTaiViewModel != null) widget.deTaiViewModel!,
      ]),
      builder: (context, _) {
        final tk = widget.viewModel.thongKe;
        final recent = (widget.deTaiViewModel?.deTaiList ?? <DeTai>[])
            .take(6)
            .toList();
        return Column(
          children: [
            _buildHero(tk),
            _buildWorkflowSection(isWide),
            _buildNewsAndDocsSection(isWide),
            if (recent.isNotEmpty) _buildRecentTopicsTable(recent),
            _buildQnuOverview(isWide),
          ],
        );
      },
    );
  }

  Widget _buildHero(ThongKeTrangThai? tk) {
    return Container(
      width: double.infinity,
      decoration: const BoxDecoration(
        image: DecorationImage(
          image: AssetImage('assets/images/qnu-campus.jpg'),
          fit: BoxFit.cover,
        ),
      ),
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 54),
        decoration: const BoxDecoration(
          gradient: LinearGradient(
            begin: Alignment.topLeft,
            end: Alignment.bottomRight,
            colors: [Color(0xF00C326F), Color(0xF512264C)],
          ),
        ),
        child: Center(
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: 1200),
            child: Column(
              children: [
                _buildHeroHeading(),
                const SizedBox(height: 28),
                Wrap(
                  spacing: 20,
                  runSpacing: 12,
                  alignment: WrapAlignment.center,
                  children: [
                    _statPill('${tk?.tongSoDeTai ?? "..."}', 'TỔNG SỐ ĐỀ TÀI'),
                    _statPill(
                      '${tk?.dangThucHien ?? "..."}',
                      'ĐANG TRIỂN KHAI',
                    ),
                    _statPill('${tk?.daNghiemThu ?? "..."}', 'ĐÃ NGHIỆM THU'),
                  ],
                ),
                const SizedBox(height: 30),
                _buildHeroSearchBar(),
              ],
            ),
          ),
        ),
      ),
    );
  }

  Widget _buildHeroHeading() {
    return Column(
      children: [
        Container(
          padding: const EdgeInsets.symmetric(horizontal: 18, vertical: 6),
          decoration: BoxDecoration(
            color: Colors.white.withValues(alpha: 0.12),
            borderRadius: BorderRadius.circular(30),
            border: Border.all(color: Colors.white.withValues(alpha: 0.25)),
          ),
          child: const Text(
            'CỔNG THÔNG TIN NGHIÊN CỨU KHOA HỌC & CÔNG NGHỆ',
            style: TextStyle(
              color: Color(0xFFE2E8F0),
              fontSize: 11,
              fontWeight: FontWeight.w700,
              letterSpacing: 1.8,
            ),
          ),
        ),
        const SizedBox(height: 14),
        const Text(
          'CƠ SỞ DỮ LIỆU',
          style: TextStyle(
            color: Color(0xFFE2E8F0),
            fontSize: 22,
            fontWeight: FontWeight.w700,
            letterSpacing: 3,
          ),
        ),
        const SizedBox(height: 4),
        RichText(
          textAlign: TextAlign.center,
          text: const TextSpan(
            style: TextStyle(
              fontSize: 38,
              fontWeight: FontWeight.w800,
              letterSpacing: 1,
              color: Colors.white,
            ),
            children: [
              TextSpan(
                text: 'KHOA HỌC',
                style: TextStyle(color: QnuColors.crimson),
              ),
              TextSpan(text: ' VÀ CÔNG NGHỆ'),
            ],
          ),
        ),
        const SizedBox(height: 10),
        const Text(
          'Hệ thống Quản lý và Số hóa toàn diện quy trình Nghiên cứu Khoa học — Trường Đại học Quy Nhơn',
          textAlign: TextAlign.center,
          style: TextStyle(color: Color(0xFF94A3B8), fontSize: 15, height: 1.6),
        ),
      ],
    );
  }

  Widget _buildHeroSearchBar() {
    return ConstrainedBox(
      constraints: const BoxConstraints(maxWidth: 680),
      child: Container(
        padding: const EdgeInsets.fromLTRB(18, 6, 8, 6),
        decoration: BoxDecoration(
          color: Colors.white,
          borderRadius: BorderRadius.circular(50),
          boxShadow: const [
            BoxShadow(
              color: Color(0x59000000),
              blurRadius: 35,
              offset: Offset(0, 12),
            ),
          ],
        ),
        child: Row(
          children: [
            const Icon(Icons.search, color: Color(0xFF94A3B8), size: 20),
            const SizedBox(width: 10),
            Expanded(
              child: TextField(
                controller: _searchCtrl,
                decoration: const InputDecoration(
                  hintText: 'Nhập mã đề tài, tên đề tài, lĩnh vực hoặc giảng viên hướng dẫn...',
                  border: InputBorder.none,
                  isDense: true,
                ),
                onSubmitted: widget.onSearchTopics,
              ),
            ),
            FilledButton(
              onPressed: () => widget.onSearchTopics(_searchCtrl.text),
              style: FilledButton.styleFrom(
                backgroundColor: QnuColors.crimson,
                shape: RoundedRectangleBorder(
                  borderRadius: BorderRadius.circular(40),
                ),
                padding: const EdgeInsets.symmetric(
                  horizontal: 26,
                  vertical: 12,
                ),
              ),
              child: const Text(
                'Tìm kiếm',
                style: TextStyle(fontWeight: FontWeight.w700),
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _statPill(String numText, String label) {
    return Container(
      constraints: const BoxConstraints(minWidth: 160),
      padding: const EdgeInsets.symmetric(horizontal: 28, vertical: 12),
      decoration: BoxDecoration(
        color: Colors.white.withValues(alpha: 0.08),
        borderRadius: BorderRadius.circular(10),
        border: Border.all(color: Colors.white.withValues(alpha: 0.18)),
      ),
      child: Column(
        children: [
          Text(
            numText,
            style: const TextStyle(
              color: QnuColors.orange,
              fontSize: 26,
              fontWeight: FontWeight.w800,
            ),
          ),
          const SizedBox(height: 2),
          Text(
            label,
            style: const TextStyle(
              color: Color(0xFFCBD5E1),
              fontSize: 11.5,
              fontWeight: FontWeight.w600,
              letterSpacing: 0.8,
            ),
          ),
        ],
      ),
    );
  }

  Widget _sectionHeader(String sub, String title) {
    return Column(
      children: [
        Text(
          sub,
          style: const TextStyle(
            color: QnuColors.academicRed,
            fontSize: 12,
            fontWeight: FontWeight.w700,
            letterSpacing: 1.5,
          ),
        ),
        const SizedBox(height: 6),
        Text(
          title,
          textAlign: TextAlign.center,
          style: const TextStyle(
            color: QnuColors.navyDark,
            fontSize: 25,
            fontWeight: FontWeight.w800,
          ),
        ),
        const SizedBox(height: 10),
        Container(
          width: 60,
          height: 3.5,
          decoration: BoxDecoration(
            color: QnuColors.academicRed,
            borderRadius: BorderRadius.circular(2),
          ),
        ),
      ],
    );
  }

  Widget _buildWorkflowSection(bool isWide) {
    const steps = [
      (
        '01',
        Icons.description_outlined,
        'Đăng ký đề cương',
        'SV / GV lập thuyết minh, xác định mục tiêu, kinh phí và nộp trực tuyến.',
      ),
      (
        '02',
        Icons.account_balance_outlined,
        'Thẩm định hội đồng',
        'Hội đồng khoa học cấp Khoa/Trường họp thẩm định đề cương và phê duyệt.',
      ),
      (
        '03',
        Icons.build_outlined,
        'Triển khai nghiên cứu',
        'Nhóm đề tài thực hiện nghiên cứu, cập nhật Kanban và báo cáo tiến độ.',
      ),
      (
        '04',
        Icons.fact_check_outlined,
        'Chấm điểm & Bảo vệ',
        'Bảo vệ trước hội đồng chấm điểm độc lập, tự động tính điểm trung bình.',
      ),
      (
        '05',
        Icons.workspace_premium_outlined,
        'Nghiệm thu & Lưu trữ',
        'Cấp chứng nhận kết quả NCKH và lưu trữ số hóa vào kho dữ liệu trường.',
      ),
    ];

    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 48, 16, 0),
      child: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 1200),
          child: Column(
            children: [
              _sectionHeader(
                'HƯỚNG DẪN QUY CHẾ NGHIÊN CỨU KHOA HỌC',
                'QUY TRÌNH THỰC HIỆN ĐỀ TÀI NCKH',
              ),
              const SizedBox(height: 28),
              Container(
                width: double.infinity,
                padding: const EdgeInsets.symmetric(
                  horizontal: 24,
                  vertical: 30,
                ),
                decoration: BoxDecoration(
                  color: Colors.white,
                  borderRadius: BorderRadius.circular(12),
                  border: Border.all(color: const Color(0xFFE2E8F0)),
                ),
                child: isWide
                    ? Row(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          for (int i = 0; i < steps.length; i++) ...[
                            Expanded(
                              child: Padding(
                                padding: const EdgeInsets.symmetric(
                                  horizontal: 6,
                                ),
                                child: _buildStepItem(steps[i]),
                              ),
                            ),
                            if (i < steps.length - 1)
                              const Padding(
                                padding: EdgeInsets.only(top: 40),
                                child: Icon(
                                  Icons.chevron_right,
                                  color: Color(0xFFCBD5E1),
                                  size: 22,
                                ),
                              ),
                          ],
                        ],
                      )
                    : Column(
                        children: [
                          for (final s in steps)
                            Padding(
                              padding: const EdgeInsets.only(bottom: 20),
                              child: _buildStepItem(s),
                            ),
                        ],
                      ),
              ),
            ],
          ),
        ),
      ),
    );
  }

  Widget _buildStepItem((String, IconData, String, String) s) {
    return Column(
      children: [
        Container(
          padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 2),
          decoration: BoxDecoration(
            color: const Color(0xFFE0F2FE),
            borderRadius: BorderRadius.circular(20),
          ),
          child: Text(
            s.$1,
            style: const TextStyle(
              color: QnuColors.navyDark,
              fontSize: 11,
              fontWeight: FontWeight.w800,
            ),
          ),
        ),
        const SizedBox(height: 10),
        Container(
          width: 52,
          height: 52,
          decoration: const BoxDecoration(
            shape: BoxShape.circle,
            gradient: LinearGradient(
              colors: [QnuColors.navyDark, QnuColors.navy],
            ),
            boxShadow: [
              BoxShadow(
                color: Color(0x330C326F),
                blurRadius: 14,
                offset: Offset(0, 6),
              ),
            ],
          ),
          child: Icon(s.$2, color: Colors.white, size: 24),
        ),
        const SizedBox(height: 14),
        Text(
          s.$3,
          textAlign: TextAlign.center,
          style: const TextStyle(
            color: QnuColors.navyDark,
            fontSize: 15,
            fontWeight: FontWeight.w700,
          ),
        ),
        const SizedBox(height: 6),
        Text(
          s.$4,
          textAlign: TextAlign.center,
          style: const TextStyle(
            color: QnuColors.textMuted,
            fontSize: 12.5,
            height: 1.5,
          ),
        ),
      ],
    );
  }

  Widget _buildNewsAndDocsSection(bool isWide) {
    final newsPanel = _buildNewsPanel();
    final docsPanel = _buildDocsPanel();
    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 48, 16, 0),
      child: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 1200),
          child: isWide
              ? Row(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Expanded(child: newsPanel),
                    const SizedBox(width: 28),
                    Expanded(child: docsPanel),
                  ],
                )
              : Column(
                  children: [newsPanel, const SizedBox(height: 20), docsPanel],
                ),
        ),
      ),
    );
  }

  Widget _buildNewsPanel() {
    return Container(
      padding: const EdgeInsets.all(24),
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(12),
        border: Border.all(color: const Color(0xFFE2E8F0)),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              const Row(
                children: [
                  Icon(
                    Icons.notifications_none,
                    color: QnuColors.navyDark,
                    size: 22,
                  ),
                  SizedBox(width: 8),
                  Text(
                    'THÔNG BÁO & KẾ HOẠCH NCKH',
                    style: TextStyle(
                      color: QnuColors.navyDark,
                      fontSize: 15,
                      fontWeight: FontWeight.w800,
                    ),
                  ),
                ],
              ),
              Container(
                padding: const EdgeInsets.symmetric(
                  horizontal: 10,
                  vertical: 3,
                ),
                decoration: BoxDecoration(
                  color: const Color(0xFFF1F5F9),
                  borderRadius: BorderRadius.circular(4),
                ),
                child: const Text(
                  'Năm học 2026 - 2027',
                  style: TextStyle(
                    color: QnuColors.textMuted,
                    fontSize: 11.5,
                    fontWeight: FontWeight.w600,
                  ),
                ),
              ),
            ],
          ),
          const Divider(height: 28, thickness: 2, color: Color(0xFFF1F5F9)),
          _newsItem(
            '28',
            'TH 11',
            'Thông báo nộp thuyết minh đề tài NCKH sinh viên cấp Trường Đợt 1',
            'Ban Quản lý Khoa học • Áp dụng cho toàn thể Sinh viên hệ chính quy',
          ),
          _newsItem(
            '15',
            'TH 11',
            'Kế hoạch thành lập Hội đồng nghiệm thu đề tài NCKH Giảng viên năm 2026',
            'Hội đồng KH&ĐT • Phòng Khoa học Công nghệ & Hợp tác Quốc tế',
          ),
          _newsItem(
            '02',
            'TH 11',
            'Hướng dẫn đăng ký tài khoản và phân quyền cán bộ hướng dẫn trên Cổng NCKH',
            'Trung tâm CNTT & Thư viện • Quản trị hệ thống SOA',
            last: true,
          ),
        ],
      ),
    );
  }

  Widget _buildDocsPanel() {
    return Container(
      padding: const EdgeInsets.all(24),
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(12),
        border: Border.all(color: const Color(0xFFE2E8F0)),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              const Row(
                children: [
                  Icon(
                    Icons.description_outlined,
                    color: QnuColors.navyDark,
                    size: 22,
                  ),
                  SizedBox(width: 8),
                  Text(
                    'VĂN BẢN QUY PHẠM & BIỂU MẪU',
                    style: TextStyle(
                      color: QnuColors.navyDark,
                      fontSize: 15,
                      fontWeight: FontWeight.w800,
                    ),
                  ),
                ],
              ),
              InkWell(
                onTap: () => widget.onNavigateTab?.call('TAILIEU'),
                child: const Text(
                  'Xem tất cả →',
                  style: TextStyle(
                    color: QnuColors.academicRed,
                    fontSize: 12.5,
                    fontWeight: FontWeight.w700,
                  ),
                ),
              ),
            ],
          ),
          const Divider(height: 28, thickness: 2, color: Color(0xFFF1F5F9)),
          MessageBanner(
            error: widget.viewModel.error,
            success: widget.viewModel.successMsg,
          ),
          for (final t in qnuTemplates.take(4)) _docItem(t),
        ],
      ),
    );
  }

  Widget _newsItem(
    String day,
    String month,
    String title,
    String meta, {
    bool last = false,
  }) {
    return Container(
      padding: EdgeInsets.only(bottom: last ? 0 : 14),
      margin: EdgeInsets.only(bottom: last ? 0 : 14),
      decoration: last
          ? null
          : const BoxDecoration(
              border: Border(bottom: BorderSide(color: Color(0xFFF1F5F9))),
            ),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Container(
            width: 58,
            padding: const EdgeInsets.symmetric(vertical: 6),
            decoration: BoxDecoration(
              color: const Color(0xFFF8FAFC),
              borderRadius: BorderRadius.circular(8),
              border: Border.all(color: const Color(0xFFE2E8F0)),
            ),
            child: Column(
              children: [
                Text(
                  day,
                  style: const TextStyle(
                    color: QnuColors.navyDark,
                    fontSize: 18,
                    fontWeight: FontWeight.w800,
                  ),
                ),
                Text(
                  month,
                  style: const TextStyle(
                    color: Color(0xFF94A3B8),
                    fontSize: 10,
                    fontWeight: FontWeight.w700,
                  ),
                ),
              ],
            ),
          ),
          const SizedBox(width: 14),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  title,
                  style: const TextStyle(
                    color: Color(0xFF1E293B),
                    fontSize: 14,
                    fontWeight: FontWeight.w700,
                    height: 1.4,
                  ),
                ),
                const SizedBox(height: 4),
                Text(
                  meta,
                  style: const TextStyle(
                    color: QnuColors.textMuted,
                    fontSize: 12,
                  ),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }

  Widget _docItem(QnuTemplate t) {
    return InkWell(
      onTap: () => widget.viewModel.downloadBieuMauQnu(t.maMau, t.filename),
      child: Container(
        margin: const EdgeInsets.only(bottom: 12),
        padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
        decoration: BoxDecoration(
          color: const Color(0xFFF8FAFC),
          borderRadius: BorderRadius.circular(8),
          border: Border.all(color: const Color(0xFFF1F5F9)),
        ),
        child: Row(
          children: [
            Container(
              width: 44,
              height: 38,
              alignment: Alignment.center,
              decoration: BoxDecoration(
                color: t.color,
                borderRadius: BorderRadius.circular(6),
              ),
              child: Text(
                t.ext,
                style: const TextStyle(
                  color: Colors.white,
                  fontSize: 10.5,
                  fontWeight: FontWeight.w800,
                ),
              ),
            ),
            const SizedBox(width: 14),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    t.title,
                    style: const TextStyle(
                      color: Color(0xFF1E293B),
                      fontSize: 13.5,
                      fontWeight: FontWeight.w700,
                    ),
                  ),
                  const SizedBox(height: 2),
                  Text(
                    t.description,
                    style: const TextStyle(
                      color: QnuColors.textMuted,
                      fontSize: 11.5,
                    ),
                  ),
                ],
              ),
            ),
            Container(
              padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 5),
              decoration: BoxDecoration(
                color: const Color(0xFFE0F2FE),
                borderRadius: BorderRadius.circular(4),
              ),
              child: const Text(
                'Tải về',
                style: TextStyle(
                  color: QnuColors.navyDark,
                  fontSize: 12,
                  fontWeight: FontWeight.w700,
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildRecentTopicsTable(List<DeTai> recent) {
    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 48, 16, 0),
      child: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 1200),
          child: Column(
            children: [
              _sectionHeader(
                'HỆ THỐNG DỮ LIỆU THỜI GIAN THỰC',
                'DANH MỤC ĐỀ TÀI NCKH ĐANG QUẢN LÝ',
              ),
              const SizedBox(height: 24),
              DataTableBox(
                minWidth: 1020,
                borderRadius: 12,
                columnWidths: const {
                  0: FixedColumnWidth(100),
                  1: FlexColumnWidth(3.2),
                  2: FlexColumnWidth(1.4),
                  3: FlexColumnWidth(1.5),
                  4: FixedColumnWidth(155),
                },
                headers: const [
                  'Mã Đề Tài',
                  'Tên Đề Tài Nghiên Cứu',
                  'Lĩnh Vực',
                  'Giảng Viên Hướng Dẫn',
                  'Trạng Thái',
                ],
                rows: [for (final dt in recent) _buildRecentRow(dt)],
              ),
            ],
          ),
        ),
      ),
    );
  }

  TableRow _buildRecentRow(DeTai dt) {
    return TableRow(
      children: [
        Padding(
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
          child: Text(
            dt.maDeTai,
            style: const TextStyle(
              color: QnuColors.navyDark,
              fontWeight: FontWeight.w700,
              fontSize: 13,
            ),
          ),
        ),
        Padding(
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                dt.tenDeTai,
                style: const TextStyle(
                  color: Color(0xFF1E293B),
                  fontWeight: FontWeight.w700,
                  fontSize: 13.5,
                ),
              ),
              const SizedBox(height: 2),
              Text(
                dt.moTa,
                maxLines: 2,
                overflow: TextOverflow.ellipsis,
                style: const TextStyle(
                  color: QnuColors.textMuted,
                  fontSize: 12,
                ),
              ),
            ],
          ),
        ),
        Padding(
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
          child: Container(
            padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
            decoration: BoxDecoration(
              color: const Color(0xFFF1F5F9),
              borderRadius: BorderRadius.circular(4),
            ),
            child: Text(
              dt.linhVuc,
              style: const TextStyle(color: Color(0xFF334155), fontSize: 12),
            ),
          ),
        ),
        Padding(
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
          child: Text(
            dt.tenGvhd,
            style: const TextStyle(
              color: Color(0xFF334155),
              fontWeight: FontWeight.w600,
              fontSize: 13,
            ),
          ),
        ),
        Padding(
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
          child: Center(child: statusBadge(dt.trangThai)),
        ),
      ],
    );
  }

  Widget _buildQnuOverview(bool isWide) {
    final pillars = [
      _pillar(
        '1. Sứ mệnh',
        'Đào tạo, phát triển nguồn nhân lực chất lượng cao; bồi dưỡng nhân tài; nghiên cứu khoa học, truyền bá tri thức và chuyển giao công nghệ; phục vụ hiệu quả sự phát triển bền vững của đất nước.',
      ),
      _pillar(
        '2. Tầm nhìn 2030',
        'Trở thành trường đại học đa ngành, đa lĩnh vực định hướng ứng dụng có uy tín cao, đạt tiêu chuẩn chất lượng khu vực Đông Nam Á (AUN-QA); có vị thế quan trọng trong hợp tác đào tạo và NCKH quốc tế.',
      ),
      _pillar(
        '3. Giá trị cốt lõi',
        'Trách nhiệm — Chuyên nghiệp — Chất lượng — Sáng tạo — Nhân văn',
        red: true,
      ),
    ];

    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 48, 16, 20),
      child: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 1200),
          child: Container(
            padding: const EdgeInsets.all(32),
            decoration: BoxDecoration(
              color: Colors.white,
              borderRadius: BorderRadius.circular(12),
              border: Border.all(color: const Color(0xFFE2E8F0)),
            ),
            child: Column(
              children: [
                Row(
                  children: [
                    Image.asset('assets/images/logo_qnu.png', height: 58),
                    const SizedBox(width: 18),
                    const Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            'TRƯỜNG ĐẠI HỌC QUY NHƠN — QUY NHON UNIVERSITY',
                            style: TextStyle(
                              color: QnuColors.navyDark,
                              fontSize: 18,
                              fontWeight: FontWeight.w800,
                            ),
                          ),
                          SizedBox(height: 4),
                          Text(
                            'Cơ sở giáo dục đại học trọng điểm khu vực Nam Trung Bộ & Tây Nguyên',
                            style: TextStyle(
                              color: QnuColors.textMuted,
                              fontSize: 13.5,
                            ),
                          ),
                        ],
                      ),
                    ),
                  ],
                ),
                const Divider(height: 40, color: Color(0xFFE2E8F0)),
                isWide
                    ? Row(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Expanded(child: pillars[0]),
                          const SizedBox(width: 24),
                          Expanded(child: pillars[1]),
                          const SizedBox(width: 24),
                          Expanded(child: pillars[2]),
                        ],
                      )
                    : Column(
                        children: [
                          pillars[0],
                          const SizedBox(height: 16),
                          pillars[1],
                          const SizedBox(height: 16),
                          pillars[2],
                        ],
                      ),
              ],
            ),
          ),
        ),
      ),
    );
  }

  Widget _pillar(String title, String body, {bool red = false}) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(
          title,
          style: const TextStyle(
            color: QnuColors.navyDark,
            fontSize: 15,
            fontWeight: FontWeight.w700,
          ),
        ),
        const SizedBox(height: 8),
        Text(
          body,
          style: TextStyle(
            color: red ? QnuColors.academicRed : const Color(0xFF475569),
            fontWeight: red ? FontWeight.w700 : FontWeight.normal,
            fontSize: 13,
            height: 1.65,
          ),
        ),
      ],
    );
  }
}
