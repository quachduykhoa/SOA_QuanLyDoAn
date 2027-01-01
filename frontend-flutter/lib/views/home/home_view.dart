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
  final bool showStatistics;
  final void Function(String query) onSearchTopics;
  final void Function(String tab)? onNavigateTab;

  const HomeView({
    super.key,
    required this.viewModel,
    this.deTaiViewModel,
    this.showStatistics = true,
    required this.onSearchTopics,
    this.onNavigateTab,
  });

  @override
  State<HomeView> createState() => _HomeViewState();
}

class _WorkflowStep {
  final String number;
  final IconData icon;
  final String title;
  final String description;

  const _WorkflowStep(this.number, this.icon, this.title, this.description);
}

class _HomeViewState extends State<HomeView> {
  static const _steps = [
    _WorkflowStep(
      '01',
      Icons.description_outlined,
      'Đăng ký đề cương',
      'SV / GV lập thuyết minh, xác định mục tiêu, kinh phí và nộp trực tuyến.',
    ),
    _WorkflowStep(
      '02',
      Icons.account_balance_outlined,
      'Thẩm định hội đồng',
      'Hội đồng khoa học cấp Khoa/Trường họp thẩm định đề cương và phê duyệt.',
    ),
    _WorkflowStep(
      '03',
      Icons.build_outlined,
      'Triển khai nghiên cứu',
      'Nhóm đề tài thực hiện nghiên cứu, cập nhật Kanban và báo cáo tiến độ.',
    ),
    _WorkflowStep(
      '04',
      Icons.fact_check_outlined,
      'Chấm điểm & Bảo vệ',
      'Bảo vệ trước hội đồng chấm điểm độc lập, tự động tính điểm trung bình.',
    ),
    _WorkflowStep(
      '05',
      Icons.workspace_premium_outlined,
      'Nghiệm thu & Lưu trữ',
      'Cấp chứng nhận kết quả NCKH và lưu trữ số hóa vào kho dữ liệu trường.',
    ),
  ];

  static const _news = [
    (
      '28',
      'TH 11',
      'Thông báo nộp thuyết minh đề tài NCKH sinh viên cấp Trường Đợt 1',
      'Ban Quản lý Khoa học • Áp dụng cho toàn thể Sinh viên hệ chính quy',
    ),
    (
      '15',
      'TH 11',
      'Kế hoạch thành lập Hội đồng nghiệm thu đề tài NCKH Giảng viên năm 2026',
      'Hội đồng KH&ĐT • Phòng Khoa học Công nghệ & Hợp tác Quốc tế',
    ),
    (
      '02',
      'TH 11',
      'Hướng dẫn đăng ký tài khoản và phân quyền cán bộ hướng dẫn trên Cổng NCKH',
      'Trung tâm CNTT & Thư viện • Quản trị hệ thống SOA',
    ),
  ];

  static const _pillars = [
    (
      '1. Sứ mệnh',
      'Đào tạo, phát triển nguồn nhân lực chất lượng cao; bồi dưỡng nhân tài; nghiên cứu khoa học, truyền bá tri thức và chuyển giao công nghệ; phục vụ hiệu quả sự phát triển bền vững của đất nước.',
      false,
    ),
    (
      '2. Tầm nhìn 2030',
      'Trở thành trường đại học đa ngành, đa lĩnh vực định hướng ứng dụng có uy tín cao, đạt tiêu chuẩn chất lượng khu vực Đông Nam Á (AUN-QA); có vị thế quan trọng trong hợp tác đào tạo và NCKH quốc tế.',
      false,
    ),
    (
      '3. Giá trị cốt lõi',
      'Trách nhiệm — Chuyên nghiệp — Chất lượng — Sáng tạo — Nhân văn',
      true,
    ),
  ];

  final _searchCtrl = TextEditingController();

  @override
  void initState() {
    super.initState();
    Future.microtask(() {
      if (!mounted) return;
      if (widget.showStatistics) widget.viewModel.loadThongKe();
      if (widget.viewModel.bieuMauList.isEmpty) {
        widget.viewModel.loadBieuMau();
      }
      if (widget.deTaiViewModel?.deTaiList.isEmpty == true) {
        widget.deTaiViewModel!.searchDeTai(page: 0);
      }
    });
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
      listenable: Listenable.merge([widget.viewModel, ?widget.deTaiViewModel]),
      builder: (context, _) {
        final recent = (widget.deTaiViewModel?.deTaiList ?? <DeTai>[])
            .take(6)
            .toList();
        return Column(
          children: [
            _buildHero(widget.viewModel.thongKe),
            _buildWorkflow(isWide),
            _buildNewsAndDocs(isWide),
            if (recent.isNotEmpty) _buildRecentTopics(recent),
            _buildQnuOverview(isWide),
          ],
        );
      },
    );
  }

  Widget _buildHero(ThongKeTrangThai? tk) {
    final stats = [
      ('${tk?.tongSoDeTai ?? "..."}', 'TỔNG SỐ ĐỀ TÀI'),
      ('${tk?.dangThucHien ?? "..."}', 'ĐANG TRIỂN KHAI'),
      ('${tk?.daNghiemThu ?? "..."}', 'ĐÃ NGHIỆM THU'),
    ];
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
        child: SectionBox(
          padding: EdgeInsets.zero,
          child: Column(
            spacing: 14,
            children: [
              Container(
                padding: const EdgeInsets.symmetric(
                  horizontal: 18,
                  vertical: 6,
                ),
                decoration: BoxDecoration(
                  color: Colors.white.withValues(alpha: 0.12),
                  borderRadius: BorderRadius.circular(30),
                  border: Border.all(
                    color: Colors.white.withValues(alpha: 0.25),
                  ),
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
              const Text(
                'CƠ SỞ DỮ LIỆU',
                style: TextStyle(
                  color: Color(0xFFE2E8F0),
                  fontSize: 22,
                  fontWeight: FontWeight.w700,
                  letterSpacing: 3,
                ),
              ),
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
              const Text(
                'Hệ thống Quản lý và Số hóa toàn diện quy trình Nghiên cứu Khoa học — Trường Đại học Quy Nhơn',
                textAlign: TextAlign.center,
                style: TextStyle(
                  color: Color(0xFF94A3B8),
                  fontSize: 15,
                  height: 1.6,
                ),
              ),
              if (widget.showStatistics) ...[
                const SizedBox(height: 10),
                Wrap(
                  spacing: 20,
                  runSpacing: 12,
                  alignment: WrapAlignment.center,
                  children: [
                    for (final (numText, label) in stats)
                      Container(
                        constraints: const BoxConstraints(minWidth: 160),
                        padding: const EdgeInsets.symmetric(
                          horizontal: 28,
                          vertical: 12,
                        ),
                        decoration: BoxDecoration(
                          color: Colors.white.withValues(alpha: 0.08),
                          borderRadius: BorderRadius.circular(10),
                          border: Border.all(
                            color: Colors.white.withValues(alpha: 0.18),
                          ),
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
                            Text(
                              label,
                              style: const TextStyle(
                                color: Color(0xFFCBD5E1),
                                fontSize: 11.5,
                                fontWeight: FontWeight.w600,
                              ),
                            ),
                          ],
                        ),
                      ),
                  ],
                ),
              ],
              const SizedBox(height: 12),
              ConstrainedBox(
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
                    spacing: 10,
                    children: [
                      const Icon(
                        Icons.search,
                        color: Color(0xFF94A3B8),
                        size: 20,
                      ),
                      Expanded(
                        child: TextField(
                          controller: _searchCtrl,
                          decoration: const InputDecoration(
                            hintText: 'Nhập mã đề tài, tên đề tài, lĩnh vực hoặc giảng viên hướng dẫn...',
                            border: InputBorder.none,
                          ),
                          onSubmitted: widget.onSearchTopics,
                        ),
                      ),
                      FilledButton(
                        onPressed: () =>
                            widget.onSearchTopics(_searchCtrl.text),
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
              ),
            ],
          ),
        ),
      ),
    );
  }

  Widget _sectionHeader(String sub, String title) => Column(
    spacing: 8,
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
      Text(
        title,
        textAlign: TextAlign.center,
        style: const TextStyle(
          color: QnuColors.navyDark,
          fontSize: 25,
          fontWeight: FontWeight.w800,
        ),
      ),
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

  Widget _buildWorkflow(bool isWide) {
    Widget step(_WorkflowStep s) => Column(
      spacing: 10,
      children: [
        Container(
          padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 2),
          decoration: BoxDecoration(
            color: const Color(0xFFE0F2FE),
            borderRadius: BorderRadius.circular(20),
          ),
          child: Text(s.number, style: QnuText.bold),
        ),
        CircleAvatar(
          radius: 26,
          backgroundColor: QnuColors.navyDark,
          child: Icon(s.icon, color: Colors.white, size: 24),
        ),
        Text(s.title, textAlign: TextAlign.center, style: QnuText.h2),
        Text(s.description, textAlign: TextAlign.center, style: QnuText.muted),
      ],
    );

    return SectionBox(
      child: Column(
        spacing: 24,
        children: [
          _sectionHeader(
            'HƯỚNG DẪN QUY CHẾ NGHIÊN CỨU KHOA HỌC',
            'QUY TRÌNH THỰC HIỆN ĐỀ TÀI NCKH',
          ),
          Card(
            child: Padding(
              padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 28),
              child: isWide
                  ? Row(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        for (int i = 0; i < _steps.length; i++) ...[
                          Expanded(
                            child: Padding(
                              padding: const EdgeInsets.symmetric(
                                horizontal: 6,
                              ),
                              child: step(_steps[i]),
                            ),
                          ),
                          if (i < _steps.length - 1)
                            const Padding(
                              padding: EdgeInsets.only(top: 40),
                              child: Icon(
                                Icons.chevron_right,
                                color: Color(0xFFCBD5E1),
                              ),
                            ),
                        ],
                      ],
                    )
                  : Column(
                      spacing: 20,
                      children: [for (final s in _steps) step(s)],
                    ),
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildNewsAndDocs(bool isWide) {
    final newsCard = Card(
      child: Padding(
        padding: const EdgeInsets.all(24),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Wrap(
              alignment: WrapAlignment.spaceBetween,
              crossAxisAlignment: WrapCrossAlignment.center,
              runSpacing: 8,
              children: [
                const Row(
                  mainAxisSize: MainAxisSize.min,
                  spacing: 8,
                  children: [
                    Icon(Icons.notifications_none, color: QnuColors.navyDark),
                    Flexible(
                      child: Text(
                        'THÔNG BÁO & KẾ HOẠCH NCKH',
                        style: QnuText.h2,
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
                    style: QnuText.muted,
                  ),
                ),
              ],
            ),
            const Divider(height: 28, thickness: 2, color: Color(0xFFF1F5F9)),
            for (final (day, month, title, meta) in _news)
              Padding(
                padding: const EdgeInsets.only(bottom: 14),
                child: Row(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  spacing: 14,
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
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        spacing: 4,
                        children: [
                          Text(
                            title,
                            style: const TextStyle(
                              color: Color(0xFF1E293B),
                              fontSize: 14,
                              fontWeight: FontWeight.w700,
                            ),
                          ),
                          Text(meta, style: QnuText.muted),
                        ],
                      ),
                    ),
                  ],
                ),
              ),
          ],
        ),
      ),
    );

    final docsCard = Card(
      child: Padding(
        padding: const EdgeInsets.all(24),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Wrap(
              alignment: WrapAlignment.spaceBetween,
              crossAxisAlignment: WrapCrossAlignment.center,
              runSpacing: 8,
              children: [
                const Row(
                  mainAxisSize: MainAxisSize.min,
                  spacing: 8,
                  children: [
                    Icon(Icons.description_outlined, color: QnuColors.navyDark),
                    Flexible(
                      child: Text(
                        'VĂN BẢN QUY PHẠM & BIỂU MẪU',
                        style: QnuText.h2,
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
            if (widget.viewModel.bieuMauList.isEmpty)
              const Padding(
                padding: EdgeInsets.symmetric(vertical: 12),
                child: Text(
                  'Đang tải danh sách biểu mẫu chuẩn QNU...',
                  style: QnuText.muted,
                ),
              )
            else
              for (final t in widget.viewModel.bieuMauList.take(4))
                TemplateTile(
                  template: t,
                  compact: true,
                  onDownload: () =>
                      widget.viewModel.downloadBieuMauQnu(t.maMau, t.tenFile),
                ),
          ],
        ),
      ),
    );

    return SectionBox(
      child: ResponsiveRow(
        isWide: isWide,
        gap: isWide ? 28 : 20,
        children: [newsCard, docsCard],
      ),
    );
  }

  Widget _buildRecentTopics(List<DeTai> recent) => SectionBox(
    child: Column(
      spacing: 24,
      children: [
        _sectionHeader(
          'HỆ THỐNG DỮ LIỆU THỜI GIAN THỰC',
          'DANH MỤC ĐỀ TÀI NCKH ĐANG QUẢN LÝ',
        ),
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
          cellRows: [
            for (final dt in recent)
              [
                Text(dt.maDeTai, style: QnuText.bold),
                Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  spacing: 2,
                  children: [
                    Text(
                      dt.tenDeTai,
                      style: const TextStyle(
                        color: Color(0xFF1E293B),
                        fontWeight: FontWeight.w700,
                        fontSize: 13.5,
                      ),
                    ),
                    Text(
                      dt.moTa,
                      maxLines: 2,
                      overflow: TextOverflow.ellipsis,
                      style: QnuText.muted,
                    ),
                  ],
                ),
                Container(
                  padding: const EdgeInsets.symmetric(
                    horizontal: 8,
                    vertical: 3,
                  ),
                  decoration: BoxDecoration(
                    color: const Color(0xFFF1F5F9),
                    borderRadius: BorderRadius.circular(4),
                  ),
                  child: Text(dt.linhVuc, style: QnuText.small),
                ),
                Text(
                  dt.tenGvhd,
                  style: const TextStyle(
                    color: Color(0xFF334155),
                    fontWeight: FontWeight.w600,
                    fontSize: 13,
                  ),
                ),
                Center(child: statusBadge(dt.trangThai)),
              ],
          ],
        ),
      ],
    ),
  );

  Widget _buildQnuOverview(bool isWide) => SectionBox(
    padding: const EdgeInsets.fromLTRB(16, 44, 16, 20),
    child: Card(
      child: Padding(
        padding: const EdgeInsets.all(28),
        child: Column(
          children: [
            Row(
              spacing: 18,
              children: [
                Image.asset('assets/images/logo_qnu.png', height: 58),
                const Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    spacing: 4,
                    children: [
                      Text(
                        'TRƯỜNG ĐẠI HỌC QUY NHƠN — QUY NHON UNIVERSITY',
                        style: TextStyle(
                          color: QnuColors.navyDark,
                          fontSize: 18,
                          fontWeight: FontWeight.w800,
                        ),
                      ),
                      Text(
                        'Cơ sở giáo dục đại học trọng điểm khu vực Nam Trung Bộ & Tây Nguyên',
                        style: QnuText.muted,
                      ),
                    ],
                  ),
                ),
              ],
            ),
            const Divider(height: 36, color: Color(0xFFE2E8F0)),
            ResponsiveRow(
              isWide: isWide,
              gap: isWide ? 24 : 16,
              children: [
                for (final (title, body, red) in _pillars)
                  Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    spacing: 8,
                    children: [
                      Text(title, style: QnuText.h2),
                      Text(
                        body,
                        style: TextStyle(
                          color: red
                              ? QnuColors.academicRed
                              : const Color(0xFF475569),
                          fontWeight: red ? FontWeight.w700 : FontWeight.normal,
                          fontSize: 13,
                          height: 1.65,
                        ),
                      ),
                    ],
                  ),
              ],
            ),
          ],
        ),
      ),
    ),
  );
}
