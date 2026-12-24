import 'dart:typed_data';

import '../models/hoat_dong.dart';
import 'api_client.dart';

class NghiepVuModel {
  final ApiClient client;

  NghiepVuModel(this.client);

  Map<String, String>? _khoaQuery(String khoa) =>
      khoa.isNotEmpty ? {'khoa': khoa} : null;

  Future<ThongKeTrangThai> getThongKeTrangThai({String khoa = ''}) async =>
      ThongKeTrangThai.fromJson(
        await client.get('/thong-ke/detai', query: _khoaQuery(khoa))
            as Map<String, dynamic>,
      );

  Future<Map<String, dynamic>> getTiLeKetQua({String khoa = ''}) async {
    final data = await client.get('/thong-ke/ket-qua', query: _khoaQuery(khoa));
    return data is Map<String, dynamic> ? data : {};
  }

  Future<List<Map<String, dynamic>>> getAuditLogs() =>
      client.getList('/audit-log', (m) => m);

  Future<Map<String, dynamic>> verifyAuditChain() async {
    final data = await client.get('/audit-log/verify');
    return data is Map<String, dynamic> ? data : {};
  }

  Future<List<GiangVien>> getGiangVienList() =>
      client.getList('/giangvien', GiangVien.fromJson);

  Future<List<SinhVien>> getSinhVienList() =>
      client.getList('/sinhvien', SinhVien.fromJson);

  Future<List<HoiDong>> getHoiDongList() =>
      client.getList('/hoi-dong', HoiDong.fromJson);

  Future<void> taoHoiDong(Map<String, dynamic> payload) async =>
      client.post('/hoi-dong', payload);

  Future<void> phanCongGiangVien(
    String maHd,
    String maGv,
    String tenGv,
    String vaiTro,
  ) async => client.post('/hoi-dong/$maHd/phan-cong', {
    'maGv': maGv,
    'tenGv': tenGv,
    'vaiTro': vaiTro,
  });

  Future<void> ganDeTaiHoiDong(
    String maHd,
    String maDeTai,
    String tenDeTai,
  ) async => client.post('/hoi-dong/$maHd/gan-de-tai', {
    'maDeTai': maDeTai,
    'tenDeTai': tenDeTai,
  });

  Future<void> xoaThanhVienHoiDong(String maHd, int id) async =>
      client.delete('/hoi-dong/$maHd/thanh-vien/$id');
  Future<void> goDeTaiHoiDong(String maHd, int id) async =>
      client.delete('/hoi-dong/$maHd/de-tai/$id');

  Future<List<DiemPhieu>> getDiemByDeTai(String maDeTai) =>
      client.getList('/diem', DiemPhieu.fromJson, query: {'maDeTai': maDeTai});

  Future<void> nhapDiem({
    required String maDeTai,
    required String loaiDiem,
    required double diemSo,
    required String nhanXet,
  }) async => client.post('/diem', {
    'maDeTai': maDeTai,
    'loaiDiem': loaiDiem,
    'diemSo': diemSo,
    'nhanXet': nhanXet,
  });

  Future<List<Map<String, dynamic>>> getThongKeTheoKhoa({String khoa = ''}) =>
      client.getList('/thong-ke/theo-khoa', (m) => m, query: _khoaQuery(khoa));

  Future<Uint8List> xuatBaoCaoCsv({String khoa = ''}) => client.getBytes(
    '/thong-ke/xuat',
    query: {'dinhDang': 'excel', if (khoa.isNotEmpty) 'khoa': khoa},
  );

  Future<Uint8List> downloadBieuMau(String maMau) =>
      client.getBytes('/tai-lieu/bieu-mau/$maMau');

  Future<Uint8List> downloadTaiLieu(int id) =>
      client.getBytes('/tai-lieu/$id/tai-ve');

  Future<void> uploadTaiLieu({
    required String maDeTai,
    required String loaiTaiLieu,
    required String cheDoXem,
    required String filename,
    required Uint8List bytes,
  }) async => client.uploadMultipart(
    '/tai-lieu/upload',
    fields: {
      'maDeTai': maDeTai,
      'loaiTaiLieu': loaiTaiLieu,
      'cheDoXem': cheDoXem,
    },
    filename: filename,
    bytes: bytes,
  );

  Future<void> deleteTaiLieu(int id) async => client.delete('/tai-lieu/$id');

  Future<List<TaiLieu>> getTaiLieuList({
    String maDeTai = '',
    String q = '',
    String loaiTaiLieu = '',
  }) => client.getList(
    '/tai-lieu/tat-ca',
    TaiLieu.fromJson,
    query: {
      if (maDeTai.isNotEmpty) 'maDeTai': maDeTai,
      if (q.isNotEmpty) 'q': q,
      if (loaiTaiLieu.isNotEmpty) 'loaiTaiLieu': loaiTaiLieu,
    },
  );

  Future<List<CongViec>> getCongViec(String maDeTai) => client.getList(
    '/cong-viec',
    CongViec.fromJson,
    query: {'maDeTai': maDeTai},
  );

  Future<void> taoCongViec(String maDeTai, String tieuDe, String moTa) async =>
      client.post('/cong-viec', {
        'maDeTai': maDeTai,
        'tieuDe': tieuDe,
        'moTa': moTa,
        'cotTrangThai': 'CAN_LAM',
        'doUuTien': 'TRUNG_BINH',
      });

  Future<void> diChuyenCongViec(int id, String cotMoi) async => client.put(
    '/cong-viec/$id/di-chuyen',
    {'cotTrangThai': cotMoi, 'thuTu': 0},
  );

  Future<List<TinNhan>> getLichSuChat(String maDeTai) async {
    final data =
        await client.get('/chat/$maDeTai/tin-nhan') as Map<String, dynamic>;
    return ApiClient.parseList(data['messages'], TinNhan.fromJson);
  }

  Future<TinNhan> guiTinNhan(String maDeTai, String noiDung) async =>
      TinNhan.fromJson(
        await client.post('/chat/$maDeTai/tin-nhan', {'noiDung': noiDung})
            as Map<String, dynamic>,
      );
}
