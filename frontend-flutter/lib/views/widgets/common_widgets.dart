import 'dart:math' as math;

import 'package:flutter/material.dart';

import '../../models/de_tai.dart';
import '../layout/qnu_theme.dart';

class QnuTemplate {
  final String maMau;
  final String filename;
  final String ext;
  final Color color;
  final String title;
  final String description;

  const QnuTemplate({
    required this.maMau,
    required this.filename,
    required this.ext,
    required this.color,
    required this.title,
    required this.description,
  });
}

const List<QnuTemplate> qnuTemplates = [
  QnuTemplate(
    maMau: 'quy-che-nckh',
    filename: 'Quy_Che_Quan_Ly_NCKH_QNU_845.pdf',
    ext: 'PDF',
    color: Color(0xFFDC2626),
    title: 'Quy chế Quản lý hoạt động Khoa học và Công nghệ Trường Đại học Quy Nhơn',
    description: 'Ban hành theo QĐ số 845/QĐ-ĐHQN • Tài liệu gốc từ Phòng KHCN & ĐMST (506 KB)',
  ),
  QnuTemplate(
    maMau: 'mau-01-thuyet-minh',
    filename: 'Mau_T03a_Thuyet_Minh_De_Tai_NCKH_QNU.docx',
    ext: 'DOCX',
    color: Color(0xFF2563EB),
    title: 'Mẫu T.03a — Bản Thuyết minh đề tài NCKH cấp trường',
    description: 'Dùng cho Sinh viên / Giảng viên lập hồ sơ đăng ký xét duyệt đề cương (40 KB)',
  ),
  QnuTemplate(
    maMau: 'mau-02-phieu-de-xuat',
    filename: 'Mau_T01_Phieu_De_Xuat_De_Tai_NCKH_QNU.docx',
    ext: 'DOCX',
    color: Color(0xFF0284C7),
    title: 'Mẫu T.01 — Phiếu đề xuất đề tài NCKH cấp trường',
    description: 'Dùng để đề xuất danh mục đề tài nghiên cứu khoa học mới theo năm học (33 KB)',
  ),
  QnuTemplate(
    maMau: 'mau-03-bao-cao-tong-ket',
    filename: 'Mau_T12_Huong_Dan_Bao_Cao_Tong_Ket_NCKH_QNU.docx',
    ext: 'DOCX',
    color: Color(0xFF15803D),
    title: 'Mẫu T.12 — Hướng dẫn viết Báo cáo tổng kết & Nghiệm thu đề tài',
    description: 'Quy chuẩn trình bày Báo cáo hoàn thành nộp Hội đồng nghiệm thu QNU (38 KB)',
  ),
  QnuTemplate(
    maMau: 'mau-04-phieu-danh-gia',
    filename: 'Mau_T05_Phieu_Danh_Gia_Thuyet_Minh_NCKH_QNU.docx',
    ext: 'DOCX',
    color: Color(0xFF7C3AED),
    title: 'Mẫu T.05 — Phiếu đánh giá thuyết minh đề tài NCKH',
    description: 'Dùng cho Hội đồng khoa học thẩm định và chấm điểm đề cương nghiên cứu (33 KB)',
  ),
];

class PageHeader extends StatelessWidget {
  final String? subtitle;
  final String title;
  final double titleSize;
  final Widget? trailing;

  const PageHeader({
    super.key,
    this.subtitle,
    required this.title,
    this.titleSize = 20,
    this.trailing,
  });

  @override
  Widget build(BuildContext context) {
    final titleBlock = Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        if (subtitle != null)
          Text(
            subtitle!,
            style: const TextStyle(
              color: QnuColors.crimson,
              fontSize: 12,
              fontWeight: FontWeight.w700,
            ),
          ),
        Text(
          title,
          style: TextStyle(
            color: QnuColors.navyDark,
            fontSize: titleSize,
            fontWeight: FontWeight.w800,
          ),
        ),
      ],
    );

    if (trailing == null) return titleBlock;

    return SizedBox(
      width: double.infinity,
      child: Wrap(
        spacing: 12,
        runSpacing: 10,
        alignment: WrapAlignment.spaceBetween,
        crossAxisAlignment: WrapCrossAlignment.center,
        children: [titleBlock, trailing!],
      ),
    );
  }
}

class PageBox extends StatelessWidget {
  final double maxWidth;
  final String? subtitle;
  final String title;
  final double titleSize;
  final Widget? trailing;
  final Widget child;

  const PageBox({
    super.key,
    this.maxWidth = 1180,
    this.subtitle,
    required this.title,
    this.titleSize = 20,
    this.trailing,
    required this.child,
  });

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.all(20),
      child: Center(
        child: ConstrainedBox(
          constraints: BoxConstraints(maxWidth: maxWidth),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              PageHeader(
                subtitle: subtitle,
                title: title,
                titleSize: titleSize,
                trailing: trailing,
              ),
              const SizedBox(height: 12),
              child,
            ],
          ),
        ),
      ),
    );
  }
}

class MessageBanner extends StatelessWidget {
  final String? error;
  final String? success;
  final bool selectableSuccess;

  const MessageBanner({
    super.key,
    this.error,
    this.success,
    this.selectableSuccess = false,
  });

  @override
  Widget build(BuildContext context) {
    final hasErr = error != null && error!.isNotEmpty;
    final hasOk = success != null && success!.isNotEmpty;
    if (!hasErr && !hasOk) return const SizedBox.shrink();

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        if (hasErr) _box(error!, const Color(0xFFFEF2F2), QnuColors.crimson),
        if (hasOk)
          _box(
            success!,
            const Color(0xFFDCFCE7),
            const Color(0xFF166534),
            selectable: selectableSuccess,
          ),
      ],
    );
  }

  Widget _box(String text, Color bg, Color fg, {bool selectable = false}) {
    final style = TextStyle(
      color: fg,
      fontSize: 13,
      fontWeight: FontWeight.w600,
    );
    return Container(
      width: double.infinity,
      margin: const EdgeInsets.only(bottom: 10),
      padding: const EdgeInsets.all(10),
      decoration: BoxDecoration(
        color: bg,
        borderRadius: BorderRadius.circular(8),
      ),
      child: selectable
          ? SelectableText(text, style: style)
          : Text(text, style: style),
    );
  }
}

class DataTableBox extends StatelessWidget {
  final double minWidth;
  final Map<int, TableColumnWidth> columnWidths;
  final List<String> headers;
  final Set<int> rightAlignHeaders;
  final List<TableRow> rows;
  final double borderRadius;

  const DataTableBox({
    super.key,
    required this.minWidth,
    required this.columnWidths,
    required this.headers,
    required this.rows,
    this.rightAlignHeaders = const {},
    this.borderRadius = 10,
  });

  @override
  Widget build(BuildContext context) {
    return Container(
      width: double.infinity,
      clipBehavior: Clip.antiAlias,
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(borderRadius),
        border: Border.all(color: QnuColors.border),
      ),
      child: LayoutBuilder(
        builder: (context, constraints) => SingleChildScrollView(
          scrollDirection: Axis.horizontal,
          child: ConstrainedBox(
            constraints: BoxConstraints(
              minWidth: math.max(constraints.maxWidth, minWidth),
            ),
            child: Table(
              columnWidths: columnWidths,
              border: const TableBorder(
                horizontalInside: BorderSide(color: Color(0xFFEDF2F7)),
              ),
              children: [
                TableRow(
                  decoration: const BoxDecoration(
                    color: Color(0xFFF8FAFC),
                    border: Border(
                      bottom: BorderSide(color: QnuColors.border, width: 2),
                    ),
                  ),
                  children: [
                    for (int i = 0; i < headers.length; i++)
                      Padding(
                        padding: const EdgeInsets.symmetric(
                          horizontal: 12,
                          vertical: 12,
                        ),
                        child: Text(
                          headers[i],
                          textAlign: rightAlignHeaders.contains(i)
                              ? TextAlign.right
                              : TextAlign.left,
                          style: const TextStyle(
                            color: QnuColors.slate,
                            fontWeight: FontWeight.w700,
                            fontSize: 12.5,
                          ),
                        ),
                      ),
                  ],
                ),
                ...rows,
              ],
            ),
          ),
        ),
      ),
    );
  }
}

class KhoaDropdown extends StatelessWidget {
  final List<Khoa> khoaList;
  final String value;
  final ValueChanged<String> onChanged;
  final String? allLabel;
  final String? labelText;
  final bool isDense;

  const KhoaDropdown({
    super.key,
    required this.khoaList,
    required this.value,
    required this.onChanged,
    this.allLabel,
    this.labelText,
    this.isDense = true,
  });

  @override
  Widget build(BuildContext context) {
    if (allLabel == null && khoaList.isEmpty) return const SizedBox.shrink();

    final items = <DropdownMenuItem<String>>[
      if (allLabel != null) DropdownMenuItem(value: '', child: Text(allLabel!)),
      ...khoaList.map(
        (k) => DropdownMenuItem(
          value: k.maKhoa,
          child: Text(
            '${k.maKhoa} — ${k.tenKhoa}',
            overflow: TextOverflow.ellipsis,
          ),
        ),
      ),
    ];
    final selected = items.any((it) => it.value == value)
        ? value
        : (items.first.value ?? '');

    return DropdownButtonFormField<String>(
      key: ValueKey('${selected}_${items.length}'),
      initialValue: selected,
      isExpanded: true,
      decoration: InputDecoration(
        labelText: labelText,
        border: const OutlineInputBorder(),
        isDense: isDense,
      ),
      items: items,
      onChanged: (v) => onChanged(v ?? selected),
    );
  }
}
