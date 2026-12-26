import 'dart:math' as math;

import 'package:flutter/material.dart';

import '../../models/de_tai.dart';
import '../layout/qnu_theme.dart';

class QnuTemplate {
  final String maMau, filename, ext, title, description;
  final Color color;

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

class SectionBox extends StatelessWidget {
  final double maxWidth;
  final EdgeInsetsGeometry padding;
  final Widget child;

  const SectionBox({
    super.key,
    this.maxWidth = 1200,
    this.padding = const EdgeInsets.fromLTRB(16, 44, 16, 0),
    required this.child,
  });

  @override
  Widget build(BuildContext context) => Padding(
    padding: padding,
    child: Center(
      child: ConstrainedBox(
        constraints: BoxConstraints(maxWidth: maxWidth),
        child: child,
      ),
    ),
  );
}

class ResponsiveRow extends StatelessWidget {
  final bool isWide;
  final List<Widget> children;
  final double gap;
  final List<int>? flex;

  const ResponsiveRow({
    super.key,
    required this.isWide,
    required this.children,
    this.gap = 24,
    this.flex,
  });

  @override
  Widget build(BuildContext context) => isWide
      ? Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          spacing: gap,
          children: [
            for (int i = 0; i < children.length; i++)
              Expanded(flex: flex?[i] ?? 1, child: children[i]),
          ],
        )
      : Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          spacing: gap,
          children: children,
        );
}

class PageBox extends StatelessWidget {
  final double maxWidth, titleSize;
  final String? subtitle;
  final String title;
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
    final heading = Column(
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
    return SectionBox(
      maxWidth: maxWidth,
      padding: const EdgeInsets.all(20),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        spacing: 12,
        children: [
          if (trailing == null)
            heading
          else
            SizedBox(
              width: double.infinity,
              child: Wrap(
                spacing: 12,
                runSpacing: 10,
                alignment: WrapAlignment.spaceBetween,
                crossAxisAlignment: WrapCrossAlignment.center,
                children: [heading, trailing!],
              ),
            ),
          child,
        ],
      ),
    );
  }
}

class InfoCallout extends StatelessWidget {
  final String text;

  const InfoCallout(this.text, {super.key});

  @override
  Widget build(BuildContext context) => Container(
    width: double.infinity,
    margin: const EdgeInsets.only(bottom: 12),
    padding: const EdgeInsets.all(12),
    decoration: BoxDecoration(
      color: const Color(0xFFF8FBFF),
      borderRadius: BorderRadius.circular(8),
      border: const Border(left: BorderSide(color: QnuColors.navy, width: 4)),
    ),
    child: Text(text, style: QnuText.bold),
  );
}

class MessageBanner extends StatelessWidget {
  final String? error, success;
  final bool selectableSuccess;

  const MessageBanner({
    super.key,
    this.error,
    this.success,
    this.selectableSuccess = false,
  });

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
}

class DataTableBox extends StatelessWidget {
  final double minWidth, borderRadius;
  final Map<int, TableColumnWidth> columnWidths;
  final List<String> headers;
  final Set<int> rightAlignHeaders;
  final List<List<Widget>> cellRows;

  const DataTableBox({
    super.key,
    required this.minWidth,
    required this.columnWidths,
    required this.headers,
    required this.cellRows,
    this.rightAlignHeaders = const {},
    this.borderRadius = 10,
  });

  @override
  Widget build(BuildContext context) => Container(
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
                      padding: const EdgeInsets.all(12),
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
              for (final cells in cellRows)
                TableRow(
                  children: [
                    for (final cell in cells)
                      Padding(padding: const EdgeInsets.all(12), child: cell),
                  ],
                ),
            ],
          ),
        ),
      ),
    ),
  );
}

class QnuDropdown<T> extends StatelessWidget {
  final T value;
  final Map<T, String> items;
  final ValueChanged<T> onChanged;
  final String? labelText;

  const QnuDropdown({
    super.key,
    required this.value,
    required this.items,
    required this.onChanged,
    this.labelText,
  });

  @override
  Widget build(BuildContext context) {
    if (items.isEmpty) return const SizedBox.shrink();
    final selected = items.containsKey(value) ? value : items.keys.first;
    return DropdownButtonFormField<T>(
      key: ValueKey('${selected}_${items.length}'),
      initialValue: selected,
      isExpanded: true,
      decoration: InputDecoration(labelText: labelText),
      items: [
        for (final e in items.entries)
          DropdownMenuItem<T>(
            value: e.key,
            child: Text(e.value, overflow: TextOverflow.ellipsis),
          ),
      ],
      onChanged: (v) {
        if (v != null) onChanged(v);
      },
    );
  }
}

class SearchInput extends StatelessWidget {
  final TextEditingController controller;
  final String hintText, query;
  final ValueChanged<String> onChanged;
  final VoidCallback onClear;
  final ValueChanged<String>? onSubmitted;

  const SearchInput({
    super.key,
    required this.controller,
    required this.hintText,
    required this.query,
    required this.onChanged,
    required this.onClear,
    this.onSubmitted,
  });

  @override
  Widget build(BuildContext context) => TextField(
    controller: controller,
    decoration: InputDecoration(
      hintText: hintText,
      prefixIcon: const Icon(Icons.search, size: 18),
      suffixIcon: query.isNotEmpty
          ? IconButton(
              icon: const Icon(Icons.clear, size: 16),
              onPressed: () {
                controller.clear();
                onClear();
              },
            )
          : null,
    ),
    onChanged: onChanged,
    onSubmitted: onSubmitted,
  );
}

class TemplateTile extends StatelessWidget {
  final QnuTemplate template;
  final VoidCallback onDownload;
  final bool compact;

  const TemplateTile({
    super.key,
    required this.template,
    required this.onDownload,
    this.compact = false,
  });

  @override
  Widget build(BuildContext context) {
    final row = Row(
      spacing: 14,
      children: [
        Container(
          width: compact ? 44 : 48,
          height: compact ? 38 : 44,
          alignment: Alignment.center,
          decoration: BoxDecoration(
            color: template.color,
            borderRadius: BorderRadius.circular(compact ? 6 : 8),
          ),
          child: Text(
            template.ext,
            style: TextStyle(
              color: Colors.white,
              fontSize: compact ? 10.5 : 12,
              fontWeight: FontWeight.w800,
            ),
          ),
        ),
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            spacing: 2,
            children: [
              Text(
                template.title,
                style: TextStyle(
                  color: compact ? const Color(0xFF1E293B) : QnuColors.navyDark,
                  fontSize: compact ? 13.5 : 14.5,
                  fontWeight: FontWeight.w700,
                ),
              ),
              Text(template.description, style: QnuText.muted),
            ],
          ),
        ),
        if (compact)
          Container(
            padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 5),
            decoration: BoxDecoration(
              color: const Color(0xFFE0F2FE),
              borderRadius: BorderRadius.circular(4),
            ),
            child: const Text('Tải về', style: QnuText.bold),
          )
        else
          FilledButton.icon(
            onPressed: onDownload,
            icon: const Icon(Icons.download_rounded, size: 18),
            label: const Text('Tải về'),
          ),
      ],
    );

    if (compact) {
      return InkWell(
        onTap: onDownload,
        child: Container(
          margin: const EdgeInsets.only(bottom: 12),
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
          decoration: BoxDecoration(
            color: const Color(0xFFF8FAFC),
            borderRadius: BorderRadius.circular(8),
            border: Border.all(color: const Color(0xFFF1F5F9)),
          ),
          child: row,
        ),
      );
    }
    return Card(
      margin: const EdgeInsets.only(bottom: 10),
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
        child: row,
      ),
    );
  }
}

class KhoaDropdown extends StatelessWidget {
  final List<Khoa> khoaList;
  final String value;
  final ValueChanged<String> onChanged;
  final String? allLabel, labelText;

  const KhoaDropdown({
    super.key,
    required this.khoaList,
    required this.value,
    required this.onChanged,
    this.allLabel,
    this.labelText,
  });

  @override
  Widget build(BuildContext context) {
    final items = <String, String>{
      '': ?allLabel,
      for (final k in khoaList) k.maKhoa: '${k.maKhoa} — ${k.tenKhoa}',
    };
    return QnuDropdown<String>(
      value: value,
      items: items,
      labelText: labelText,
      onChanged: onChanged,
    );
  }
}

class QnuSearchDropdown extends StatelessWidget {
  final String? value;
  final Map<String, String> items;
  final String labelText;
  final ValueChanged<String> onSelected;
  final double? width;

  const QnuSearchDropdown({
    super.key,
    required this.value,
    required this.items,
    required this.labelText,
    required this.onSelected,
    this.width,
  });

  @override
  Widget build(BuildContext context) {
    final selected = items.containsKey(value) ? value : null;
    return DropdownMenu<String>(
      key: ValueKey('$selected-${items.length}'),
      width: width,
      expandedInsets: width == null ? EdgeInsets.zero : null,
      menuHeight: 320,
      enableFilter: true,
      enableSearch: true,
      requestFocusOnTap: true,
      initialSelection: selected,
      label: Text(labelText),
      inputDecorationTheme: const InputDecorationTheme(
        isDense: true,
        border: OutlineInputBorder(),
        contentPadding: EdgeInsets.symmetric(horizontal: 12, vertical: 10),
      ),
      dropdownMenuEntries: [
        for (final e in items.entries)
          DropdownMenuEntry(value: e.key, label: e.value),
      ],
      onSelected: (v) {
        if (v != null) onSelected(v);
      },
    );
  }
}

String? qnuRequired(String? v, [String msg = 'Bắt buộc nhập']) =>
    (v == null || v.trim().isEmpty) ? msg : null;
