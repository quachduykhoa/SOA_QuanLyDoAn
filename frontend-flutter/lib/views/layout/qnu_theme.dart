import 'package:flutter/material.dart';

bool isDesktopLayout(BuildContext context) =>
    MediaQuery.sizeOf(context).width >= 960;

class QnuColors {
  static const navy = Color(0xFF2A579A);
  static const navyDark = Color(0xFF0C326F);
  static const slate = Color(0xFF383F5C);
  static const crimson = Color(0xFFF2184F);
  static const academicRed = Color(0xFFBA141A);
  static const orange = Color(0xFFFA7035);
  static const bg = Color(0xFFF4F4F4);
  static const border = Color(0xFFDCE4EE);
  static const text = Color(0xFF333333);
  static const textMuted = Color(0xFF64748B);
}

class QnuText {
  static const h2 = TextStyle(
    color: QnuColors.navyDark,
    fontSize: 15,
    fontWeight: FontWeight.w800,
  );
  static const bold = TextStyle(
    color: QnuColors.navyDark,
    fontSize: 13,
    fontWeight: FontWeight.w700,
  );
  static const muted = TextStyle(color: QnuColors.textMuted, fontSize: 12);
  static const small = TextStyle(color: QnuColors.text, fontSize: 12);
}

ThemeData qnuTheme() => ThemeData(
  useMaterial3: true,
  colorScheme: ColorScheme.fromSeed(seedColor: QnuColors.navy),
  scaffoldBackgroundColor: QnuColors.bg,
  inputDecorationTheme: const InputDecorationTheme(
    border: OutlineInputBorder(),
    isDense: true,
  ),
  filledButtonTheme: FilledButtonThemeData(
    style: FilledButton.styleFrom(backgroundColor: QnuColors.navy),
  ),
  tabBarTheme: const TabBarThemeData(
    labelColor: QnuColors.navy,
    indicatorColor: QnuColors.navy,
  ),
  cardTheme: CardThemeData(
    color: Colors.white,
    shape: RoundedRectangleBorder(
      borderRadius: BorderRadius.circular(10),
      side: const BorderSide(color: QnuColors.border),
    ),
  ),
);

const _statusLabels = {
  'CHO_DUYET': 'Chờ duyệt',
  'DA_DUYET': 'Đã duyệt',
  'DANG_THUC_HIEN': 'Đang thực hiện',
  'CHO_NGHIEM_THU': 'Chờ nghiệm thu',
  'DA_NGHIEM_THU': 'Đã nghiệm thu',
  'TU_CHOI': 'Từ chối',
  'CHO_HUY': 'Chờ hủy 24h',
  'DA_HUY': 'Đã hủy',
  'DANG_MO': 'Đang mở',
  'CHUAN_BI': 'Chuẩn bị',
  'DONG': 'Đã đóng',
  'DE_CUONG': 'HĐ Đề cương',
  'BAO_VE_CHINH_THUC': 'HĐ Nghiệm thu',
  'CONG_KHAI': 'Công khai',
  'CHI_MINH_TOI': 'Nội bộ',
  'CHI_DINH': 'Chỉ định',
  'THUYET_MINH': 'Thuyết minh',
  'BAO_CAO_TIEN_DO': 'BC Tiến độ',
  'BAO_CAO_NGHIEM_THU': 'BC Nghiệm thu',
  'HOAT_DONG': 'Hoạt động',
  'BI_KHOA': 'Bị khóa',
  'DANG_HOC': 'Đang học',
};

Widget statusBadge(String status) {
  final (bg, fg) = switch (status) {
    'CHO_DUYET' ||
    'CHO_HUY' ||
    'CHUAN_BI' ||
    'CHI_DINH' => (const Color(0xFFFEF3C7), const Color(0xFFB45309)),
    'DA_DUYET' ||
    'DE_CUONG' ||
    'THUYET_MINH' => (const Color(0xFFDBEAFE), const Color(0xFF1D4ED8)),
    'DANG_THUC_HIEN' ||
    'BAO_CAO_TIEN_DO' => (const Color(0xFFE0E7FF), const Color(0xFF4338CA)),
    'CHO_NGHIEM_THU' ||
    'BAO_VE_CHINH_THUC' ||
    'BAO_CAO_NGHIEM_THU' => (const Color(0xFFF3E8FF), const Color(0xFF7E22CE)),
    'DA_NGHIEM_THU' ||
    'DANG_MO' ||
    'CONG_KHAI' ||
    'HOAT_DONG' ||
    'DANG_HOC' => (const Color(0xFFDCFCE7), const Color(0xFF15803D)),
    'TU_CHOI' ||
    'DA_HUY' ||
    'DONG' ||
    'BI_KHOA' => (const Color(0xFFFEE2E2), const Color(0xFFB91C1C)),
    _ => (const Color(0xFFF1F5F9), const Color(0xFF334155)),
  };

  return Container(
    padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
    decoration: BoxDecoration(
      color: bg,
      borderRadius: BorderRadius.circular(20),
    ),
    child: Text(
      _statusLabels[status] ?? status,
      maxLines: 1,
      softWrap: false,
      overflow: TextOverflow.ellipsis,
      style: TextStyle(color: fg, fontSize: 11.5, fontWeight: FontWeight.w700),
    ),
  );
}
