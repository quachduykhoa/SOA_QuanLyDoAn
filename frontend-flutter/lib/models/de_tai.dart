class Khoa {
  final String maKhoa;
  final String tenKhoa;

  const Khoa({required this.maKhoa, required this.tenKhoa});

  factory Khoa.fromJson(Map<String, dynamic> json) => Khoa(
    maKhoa: (json['maKhoa'] ?? '').toString(),
    tenKhoa: (json['tenKhoa'] ?? '').toString(),
  );
}

class DotNghienCuu {
  final String maDot;
  final String tenDot;
  final String moTa;
  final String ngayMoDangKy;
  final String hanDangKy;
  final String hanNopThuyetMinh;
  final String tuNgayChamDeCuong;
  final String hanChamDeCuong;
  final String hanNopBaoCao;
  final String tuNgayChamNghiemThu;
  final String hanChamNghiemThu;
  final String trangThai;
  final String? maKhoa;
  final String tenGiaiDoanHienTai;
  final bool choPhepDangKy;

  const DotNghienCuu({
    required this.maDot,
    required this.tenDot,
    required this.moTa,
    required this.ngayMoDangKy,
    required this.hanDangKy,
    required this.hanNopThuyetMinh,
    required this.tuNgayChamDeCuong,
    required this.hanChamDeCuong,
    required this.hanNopBaoCao,
    required this.tuNgayChamNghiemThu,
    required this.hanChamNghiemThu,
    required this.trangThai,
    this.maKhoa,
    required this.tenGiaiDoanHienTai,
    required this.choPhepDangKy,
  });

  factory DotNghienCuu.fromJson(Map<String, dynamic> json) => DotNghienCuu(
    maDot: (json['maDot'] ?? '').toString(),
    tenDot: (json['tenDot'] ?? '').toString(),
    moTa: (json['moTa'] ?? '').toString(),
    ngayMoDangKy: (json['ngayMoDangKy'] ?? '').toString(),
    hanDangKy: (json['hanDangKy'] ?? '').toString(),
    hanNopThuyetMinh: (json['hanNopThuyetMinh'] ?? '').toString(),
    tuNgayChamDeCuong: (json['tuNgayChamDeCuong'] ?? '').toString(),
    hanChamDeCuong: (json['hanChamDeCuong'] ?? '').toString(),
    hanNopBaoCao: (json['hanNopBaoCao'] ?? '').toString(),
    tuNgayChamNghiemThu: (json['tuNgayChamNghiemThu'] ?? '').toString(),
    hanChamNghiemThu: (json['hanChamNghiemThu'] ?? '').toString(),
    trangThai: (json['trangThai'] ?? '').toString(),
    maKhoa: json['maKhoa']?.toString(),
    tenGiaiDoanHienTai: (json['tenGiaiDoanHienTai'] ?? '').toString(),
    choPhepDangKy: json['choPhepDangKy'] == true,
  );
}

class ThanhVienDeTai {
  final int id;
  final String maSv;
  final String hoTen;
  final String? lop;
  final String? khoa;
  final String? email;
  final String vaiTroThanhVien;
  final String trangThai;

  const ThanhVienDeTai({
    required this.id,
    required this.maSv,
    required this.hoTen,
    this.lop,
    this.khoa,
    this.email,
    required this.vaiTroThanhVien,
    required this.trangThai,
  });

  factory ThanhVienDeTai.fromJson(Map<String, dynamic> json) => ThanhVienDeTai(
    id: (json['id'] as num?)?.toInt() ?? 0,
    maSv: (json['maSv'] ?? '').toString(),
    hoTen: (json['hoTen'] ?? '').toString(),
    lop: json['lop']?.toString(),
    khoa: json['khoa']?.toString(),
    email: json['email']?.toString(),
    vaiTroThanhVien: (json['vaiTroThanhVien'] ?? 'THANH_VIEN').toString(),
    trangThai: (json['trangThai'] ?? '').toString(),
  );
}

class DeTai {
  final String maDeTai;
  final String tenDeTai;
  final String moTa;
  final String linhVuc;
  final String maKhoa;
  final String loaiDeTai;
  final double kinhPhiDuKien;
  final String? maSvChuNhiem;
  final String maGvhd;
  final String tenGvhd;
  final String? khoaGvhd;
  final String? maDot;
  final int soLuongHienTai;
  final int soLuongToiDa;
  final String trangThai;
  final String? lyDoTuChoi;
  final List<ThanhVienDeTai> thanhVienList;
  final List<ThanhVienDeTai> dangKyChoDuyetList;

  const DeTai({
    required this.maDeTai,
    required this.tenDeTai,
    required this.moTa,
    required this.linhVuc,
    required this.maKhoa,
    required this.loaiDeTai,
    required this.kinhPhiDuKien,
    this.maSvChuNhiem,
    required this.maGvhd,
    required this.tenGvhd,
    this.khoaGvhd,
    this.maDot,
    required this.soLuongHienTai,
    required this.soLuongToiDa,
    required this.trangThai,
    this.lyDoTuChoi,
    this.thanhVienList = const [],
    this.dangKyChoDuyetList = const [],
  });

  factory DeTai.fromJson(Map<String, dynamic> json) {
    List<ThanhVienDeTai> parseMembers(dynamic raw) {
      if (raw is! List) return const [];
      return raw
          .whereType<Map<String, dynamic>>()
          .map(ThanhVienDeTai.fromJson)
          .toList();
    }

    return DeTai(
      maDeTai: (json['maDeTai'] ?? '').toString(),
      tenDeTai: (json['tenDeTai'] ?? '').toString(),
      moTa: (json['moTa'] ?? '').toString(),
      linhVuc: (json['linhVuc'] ?? '').toString(),
      maKhoa: (json['maKhoa'] ?? 'CNTT').toString(),
      loaiDeTai: (json['loaiDeTai'] ?? 'SINH_VIEN').toString(),
      kinhPhiDuKien: (json['kinhPhiDuKien'] as num?)?.toDouble() ?? 0,
      maSvChuNhiem: json['maSvChuNhiem']?.toString(),
      maGvhd: (json['maGvhd'] ?? '').toString(),
      tenGvhd: (json['tenGvhd'] ?? '').toString(),
      khoaGvhd: json['khoaGvhd']?.toString(),
      maDot: json['maDot']?.toString(),
      soLuongHienTai: (json['soLuongHienTai'] as num?)?.toInt() ?? 0,
      soLuongToiDa: (json['soLuongToiDa'] as num?)?.toInt() ?? 5,
      trangThai: (json['trangThai'] ?? '').toString(),
      lyDoTuChoi: json['lyDoTuChoi']?.toString(),
      thanhVienList: parseMembers(json['thanhVienList']),
      dangKyChoDuyetList: parseMembers(json['dangKyChoDuyetList']),
    );
  }
}

class SemanticSearchItem {
  final String loaiDoiTuong;
  final String maDeTai;
  final String tieuDe;
  final String moTaNgan;
  final double similarityScore;

  const SemanticSearchItem({
    required this.loaiDoiTuong,
    required this.maDeTai,
    required this.tieuDe,
    required this.moTaNgan,
    required this.similarityScore,
  });

  factory SemanticSearchItem.fromJson(Map<String, dynamic> json) =>
      SemanticSearchItem(
        loaiDoiTuong: (json['loaiDoiTuong'] ?? 'DETAI').toString(),
        maDeTai: (json['maDeTai'] ?? '').toString(),
        tieuDe: (json['tieuDe'] ?? '').toString(),
        moTaNgan: (json['moTaNgan'] ?? '').toString(),
        similarityScore: (json['similarityScore'] as num?)?.toDouble() ?? 0,
      );
}
