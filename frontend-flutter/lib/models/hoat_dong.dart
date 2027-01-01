class GiangVien {
  final String maGv;
  final String hoTen;
  final String email;
  final String hocVi;
  final String khoa;
  final String boMon;
  final String huongNghienCuu;

  const GiangVien({
    required this.maGv,
    required this.hoTen,
    required this.email,
    required this.hocVi,
    required this.khoa,
    required this.boMon,
    required this.huongNghienCuu,
  });

  factory GiangVien.fromJson(Map<String, dynamic> json) => GiangVien(
    maGv: (json['maGv'] ?? '').toString(),
    hoTen: (json['hoTen'] ?? '').toString(),
    email: (json['email'] ?? '').toString(),
    hocVi: (json['hocVi'] ?? '').toString(),
    khoa: (json['khoa'] ?? '').toString(),
    boMon: (json['boMon'] ?? '').toString(),
    huongNghienCuu: (json['huongNghienCuu'] ?? '').toString(),
  );
}

class SinhVien {
  final String maSv;
  final String hoTen;
  final String email;
  final String khoa;
  final String lop;
  final String trangThai;

  const SinhVien({
    required this.maSv,
    required this.hoTen,
    required this.email,
    required this.khoa,
    required this.lop,
    required this.trangThai,
  });

  factory SinhVien.fromJson(Map<String, dynamic> json) => SinhVien(
    maSv: (json['maSv'] ?? '').toString(),
    hoTen: (json['hoTen'] ?? '').toString(),
    email: (json['email'] ?? '').toString(),
    khoa: (json['khoa'] ?? '').toString(),
    lop: (json['lop'] ?? '').toString(),
    trangThai: (json['trangThai'] ?? '').toString(),
  );
}

class HoiDong {
  final String maHoiDong;
  final String tenHoiDong;
  final String loaiHoiDong;
  final String? maDot;
  final String? maKhoa;
  final String ngayHop;
  final String diaDiem;
  final String trangThai;
  final List<Map<String, dynamic>> thanhVien;
  final List<Map<String, dynamic>> deTai;

  const HoiDong({
    required this.maHoiDong,
    required this.tenHoiDong,
    required this.loaiHoiDong,
    this.maDot,
    this.maKhoa,
    required this.ngayHop,
    required this.diaDiem,
    required this.trangThai,
    this.thanhVien = const [],
    this.deTai = const [],
  });

  bool hasLecturer(String code) =>
      code.isNotEmpty && thanhVien.any((member) => member['maGv'] == code);

  String get cycleCode => (maDot ?? '').trim().toUpperCase();

  factory HoiDong.fromJson(Map<String, dynamic> json) {
    List<Map<String, dynamic>> asList(dynamic v) =>
        v is List ? v.whereType<Map<String, dynamic>>().toList() : const [];
    return HoiDong(
      maHoiDong: (json['maHoiDong'] ?? '').toString(),
      tenHoiDong: (json['tenHoiDong'] ?? '').toString(),
      loaiHoiDong: (json['loaiHoiDong'] ?? '').toString(),
      maDot: json['maDot']?.toString(),
      maKhoa: json['maKhoa']?.toString(),
      ngayHop: (json['ngayHop'] ?? '').toString(),
      diaDiem: (json['diaDiem'] ?? '').toString(),
      trangThai: (json['trangThai'] ?? '').toString(),
      thanhVien: asList(json['thanhVienList'] ?? json['thanhVien']),
      deTai: asList(json['deTaiList'] ?? json['deTaiPhanCong']),
    );
  }
}

class CouncilWorkload {
  static const maxTopics = 4;
  final _byLecturer = <String, Set<String>>{};

  CouncilWorkload(Iterable<HoiDong> councils, String cycleCode) {
    for (final council in councils) {
      if (council.cycleCode != cycleCode) continue;
      final codes = {for (final topic in council.deTai) topicCode(topic)}
        ..remove('');
      for (final member in council.thanhVien) {
        final lecturer = '${member['maGv'] ?? ''}'.trim().toUpperCase();
        (_byLecturer[lecturer] ??= {}).addAll(codes);
      }
    }
  }

  static String topicCode(Map<String, dynamic> topic) =>
      '${topic['maDeTai'] ?? ''}'.trim().toUpperCase();

  bool canAssign(String lecturer, Iterable<String> codes) {
    final current =
        _byLecturer[lecturer.trim().toUpperCase()] ?? const <String>{};
    final added = codes.map((c) => c.trim().toUpperCase()).toSet()
      ..remove('')
      ..removeAll(current);
    return added.isEmpty || current.length + added.length <= maxTopics;
  }
}

class DiemPhieu {
  final int id;
  final String maDeTai;
  final String maGv;
  final String tenGv;
  final String loaiDiem;
  final double diemSo;
  final String nhanXet;

  const DiemPhieu({
    required this.id,
    required this.maDeTai,
    required this.maGv,
    required this.tenGv,
    required this.loaiDiem,
    required this.diemSo,
    required this.nhanXet,
  });

  factory DiemPhieu.fromJson(Map<String, dynamic> json) => DiemPhieu(
    id: (json['id'] as num?)?.toInt() ?? 0,
    maDeTai: (json['maDeTai'] ?? '').toString(),
    maGv: (json['maGv'] ?? '').toString(),
    tenGv: (json['tenGv'] ?? '').toString(),
    loaiDiem: (json['loaiDiem'] ?? '').toString(),
    diemSo: (json['diemSo'] as num?)?.toDouble() ?? 0,
    nhanXet: (json['nhanXet'] ?? '').toString(),
  );
}

class BieuMau {
  final int id;
  final String maMau;
  final String tieuDe;
  final String moTa;
  final String tenFile;
  final int kichThuoc;
  final String nguoiDang;

  const BieuMau({
    required this.id,
    required this.maMau,
    required this.tieuDe,
    required this.moTa,
    required this.tenFile,
    required this.kichThuoc,
    required this.nguoiDang,
  });

  String get ext {
    final idx = tenFile.lastIndexOf('.');
    return idx >= 0 ? tenFile.substring(idx + 1).toUpperCase() : 'FILE';
  }

  factory BieuMau.fromJson(Map<String, dynamic> json) => BieuMau(
    id: (json['id'] as num?)?.toInt() ?? 0,
    maMau: (json['maMau'] ?? '').toString(),
    tieuDe: (json['tieuDe'] ?? '').toString(),
    moTa: (json['moTa'] ?? '').toString(),
    tenFile: (json['tenFile'] ?? '').toString(),
    kichThuoc: (json['kichThuoc'] as num?)?.toInt() ?? 0,
    nguoiDang: (json['nguoiDang'] ?? '').toString(),
  );
}

class TaiLieu {
  final int id;
  final String maDeTai;
  final String tenFile;
  final String loaiTaiLieu;
  final String nguoiUpload;
  final String cheDoXem;
  final int kichThuoc;
  final bool canManage;

  const TaiLieu({
    required this.id,
    required this.maDeTai,
    required this.tenFile,
    required this.loaiTaiLieu,
    required this.nguoiUpload,
    required this.cheDoXem,
    required this.kichThuoc,
    this.canManage = false,
  });

  factory TaiLieu.fromJson(Map<String, dynamic> json) => TaiLieu(
    id: (json['id'] as num?)?.toInt() ?? 0,
    maDeTai: (json['maDeTai'] ?? '').toString(),
    tenFile: (json['tenFile'] ?? '').toString(),
    loaiTaiLieu: (json['loaiTaiLieu'] ?? '').toString(),
    nguoiUpload: (json['nguoiUpload'] ?? '').toString(),
    cheDoXem: (json['cheDoXem'] ?? '').toString(),
    kichThuoc: (json['kichThuoc'] as num?)?.toInt() ?? 0,
    canManage: json['coQuyenSua'] == true || json['canManage'] == true,
  );
}

class CongViec {
  final int id;
  final String maDeTai;
  final String tieuDe;
  final String moTa;
  final String cotTrangThai;
  final String maSvPhuTrach;
  final String tenSvPhuTrach;
  final String doUuTien;
  final int tienDoPhanTram;
  final String hanHoanThanh;

  bool get completed => tienDoPhanTram >= 100 || cotTrangThai == 'HOAN_THANH';
  bool get unassigned => maSvPhuTrach.isEmpty && tenSvPhuTrach.isEmpty;
  bool assignedTo(String code) => code.isNotEmpty && maSvPhuTrach == code;

  static String statusForProgress(int percent) => switch (percent) {
    0 => 'CAN_LAM',
    100 => 'HOAN_THANH',
    >= 85 => 'CHO_DUYET',
    _ => 'DANG_LAM',
  };

  const CongViec({
    required this.id,
    required this.maDeTai,
    required this.tieuDe,
    required this.moTa,
    required this.cotTrangThai,
    this.maSvPhuTrach = '',
    required this.tenSvPhuTrach,
    required this.doUuTien,
    required this.tienDoPhanTram,
    this.hanHoanThanh = '',
  });

  factory CongViec.fromJson(Map<String, dynamic> json) => CongViec(
    id: (json['id'] as num?)?.toInt() ?? 0,
    maDeTai: (json['maDeTai'] ?? '').toString(),
    tieuDe: (json['tieuDe'] ?? '').toString(),
    moTa: (json['moTa'] ?? '').toString(),
    cotTrangThai: (json['cotTrangThai'] ?? 'CAN_LAM').toString(),
    maSvPhuTrach: (json['maSvPhuTrach'] ?? '').toString().trim(),
    tenSvPhuTrach: (json['tenSvPhuTrach'] ?? '').toString().trim(),
    doUuTien: (json['doUuTien'] ?? 'TRUNG_BINH').toString(),
    tienDoPhanTram: (json['tienDoPhanTram'] as num?)?.toInt() ?? 0,
    hanHoanThanh: (json['hanHoanThanh'] ?? '').toString(),
  );
}

class TinNhan {
  final int id;
  final String maNguoiGui;
  final String tenNguoiGui;
  final String vaiTro;
  final String noiDung;
  final String thoiGian;

  const TinNhan({
    required this.id,
    required this.maNguoiGui,
    required this.tenNguoiGui,
    required this.vaiTro,
    required this.noiDung,
    required this.thoiGian,
  });

  factory TinNhan.fromJson(Map<String, dynamic> json) => TinNhan(
    id: (json['id'] as num?)?.toInt() ?? 0,
    maNguoiGui: (json['maNguoiGui'] ?? '').toString(),
    tenNguoiGui: (json['tenNguoiGui'] ?? '').toString(),
    vaiTro: (json['vaiTro'] ?? '').toString(),
    noiDung: (json['noiDung'] ?? '').toString(),
    thoiGian: (json['thoiGian'] ?? '').toString(),
  );
}

class ThongKeTrangThai {
  final int tongSoDeTai;
  final int choDuyet;
  final int daDuyet;
  final int dangThucHien;
  final int choNghiemThu;
  final int daNghiemThu;
  final int tuChoi;
  final int daHuy;
  final int choHuy;

  const ThongKeTrangThai({
    required this.tongSoDeTai,
    required this.choDuyet,
    required this.daDuyet,
    required this.dangThucHien,
    required this.choNghiemThu,
    required this.daNghiemThu,
    this.tuChoi = 0,
    required this.daHuy,
    this.choHuy = 0,
  });

  factory ThongKeTrangThai.fromJson(Map<String, dynamic> json) {
    final map = json['phanBoTheoTrangThai'] is Map
        ? json['phanBoTheoTrangThai'] as Map
        : const <String, dynamic>{};
    return ThongKeTrangThai(
      tongSoDeTai: (json['tongSoDeTai'] as num?)?.toInt() ?? 0,
      choDuyet: (json['choDuyet'] as num?)?.toInt() ?? 0,
      daDuyet: (json['daDuyet'] as num?)?.toInt() ?? 0,
      dangThucHien: (json['dangThucHien'] as num?)?.toInt() ?? 0,
      choNghiemThu: (json['choNghiemThu'] as num?)?.toInt() ?? 0,
      daNghiemThu: (json['daNghiemThu'] as num?)?.toInt() ?? 0,
      tuChoi:
          (json['tuChoi'] as num?)?.toInt() ??
          (map['TU_CHOI'] as num?)?.toInt() ??
          0,
      daHuy: (json['daHuy'] as num?)?.toInt() ?? 0,
      choHuy:
          (json['choHuy'] as num?)?.toInt() ??
          (map['CHO_HUY'] as num?)?.toInt() ??
          0,
    );
  }
}
