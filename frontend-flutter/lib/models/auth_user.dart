class AuthUser {
  final String token;
  final String tenDangNhap;
  final String hoTen;
  final String vaiTro;
  final String maDinhDanh;
  final String? maKhoa;
  final bool mustChangePassword;

  const AuthUser({
    required this.token,
    required this.tenDangNhap,
    required this.hoTen,
    required this.vaiTro,
    required this.maDinhDanh,
    this.maKhoa,
    this.mustChangePassword = false,
  });

  bool get isAdmin => vaiTro == 'ADMIN';
  bool get isManager => vaiTro == 'QUAN_LY';
  bool get isAdminOrManager => isAdmin || isManager;
  bool get isLecturer => vaiTro == 'GIANG_VIEN';
  bool get isStudent => vaiTro == 'SINH_VIEN';

  factory AuthUser.fromJson(Map<String, dynamic> json) {
    return AuthUser(
      token: (json['accessToken'] ?? json['token'] ?? '').toString(),
      tenDangNhap: (json['tenDangNhap'] ?? '').toString(),
      hoTen: (json['hoTen'] ?? '').toString(),
      vaiTro: (json['vaiTro'] ?? '').toString(),
      maDinhDanh: (json['maDinhDanh'] ?? '').toString(),
      maKhoa: json['maKhoa']?.toString(),
      mustChangePassword: json['mustChangePassword'] == true,
    );
  }
}

class ThongBao {
  final int id;
  final String tieuDe;
  final String noiDung;
  final String loaiThongBao;
  bool daDoc;
  final String ngayGui;

  ThongBao({
    required this.id,
    required this.tieuDe,
    required this.noiDung,
    required this.loaiThongBao,
    required this.daDoc,
    required this.ngayGui,
  });

  factory ThongBao.fromJson(Map<String, dynamic> json) {
    return ThongBao(
      id: (json['id'] as num?)?.toInt() ?? 0,
      tieuDe: (json['tieuDe'] ?? '').toString(),
      noiDung: (json['noiDung'] ?? '').toString(),
      loaiThongBao: (json['loaiThongBao'] ?? 'DE_TAI').toString(),
      daDoc: json['daDoc'] == true,
      ngayGui: (json['ngayGui'] ?? '').toString(),
    );
  }
}

class AccountItem {
  final int id;
  final String tenDangNhap;
  final String hoTen;
  final String email;
  final String vaiTro;
  final String maDinhDanh;
  final String? maKhoa;
  final String trangThai;
  final bool mustChangePassword;

  const AccountItem({
    required this.id,
    required this.tenDangNhap,
    required this.hoTen,
    required this.email,
    required this.vaiTro,
    required this.maDinhDanh,
    this.maKhoa,
    required this.trangThai,
    required this.mustChangePassword,
  });

  factory AccountItem.fromJson(Map<String, dynamic> json) => AccountItem(
    id: (json['id'] as num?)?.toInt() ?? 0,
    tenDangNhap: (json['tenDangNhap'] ?? '').toString(),
    hoTen: (json['hoTen'] ?? '').toString(),
    email: (json['email'] ?? '').toString(),
    vaiTro: (json['vaiTro'] ?? '').toString(),
    maDinhDanh: (json['maDinhDanh'] ?? '').toString(),
    maKhoa: json['maKhoa']?.toString(),
    trangThai: (json['trangThai'] ?? '').toString(),
    mustChangePassword: json['mustChangePassword'] == true,
  );
}
