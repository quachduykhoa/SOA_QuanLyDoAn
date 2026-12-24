import 'dart:typed_data';

import '../models/hoat_dong.dart';
import 'api_client.dart';

class NghiepVuModel {
  final ApiClient client;

  NghiepVuModel(this.client);

  Future<ThongKeTrangThai> getThongKeTrangThai({String khoa = ''}) async {
    final data = await client.get(
      '/thong-ke/detai',
      query: khoa.isNotEmpty ? {'khoa': khoa} : null,
    );
    return ThongKeTrangThai.fromJson(data as Map<String, dynamic>);
  }

  Future<Map<String, dynamic>> getTiLeKetQua({String khoa = ''}) async {
    final data = await client.get(
      '/thong-ke/ket-qua',
      query: khoa.isNotEmpty ? {'khoa': khoa} : null,
    );
    return data is Map<String, dynamic> ? data : <String, dynamic>{};
  }

  Future<List<Map<String, dynamic>>> getAuditLogs() async {
    final data = await client.get('/audit-log');
    return data is List ? data.whereType<Map<String, dynamic>>().toList() : [];
  }

  Future<Map<String, dynamic>> verifyAuditChain() async {
    final data = await client.get('/audit-log/verify');
    return data is Map<String, dynamic> ? data : <String, dynamic>{};
  }

  Future<List<GiangVien>> getGiangVienList() async {
    final data = await client.get('/giangvien');
    if (data is! List) return [];
    return data
        .whereType<Map<String, dynamic>>()
        .map(GiangVien.fromJson)
        .toList();
  }

  Future<List<SinhVien>> getSinhVienList() async {
    final data = await client.get('/sinhvien');
    if (data is! List) return [];
    return data
        .whereType<Map<String, dynamic>>()
        .map(SinhVien.fromJson)
        .toList();
  }

  Future<List<HoiDong>> getHoiDongList() async {
    final data = await client.get('/hoi-dong');
    if (data is! List) return [];
    return data
        .whereType<Map<String, dynamic>>()
        .map(HoiDong.fromJson)
        .toList();
  }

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

  Future<List<DiemPhieu>> getDiemByDeTai(String maDeTai) async {
    final data = await client.get('/diem', query: {'maDeTai': maDeTai});
    if (data is! List) return [];
    return data
        .whereType<Map<String, dynamic>>()
        .map(DiemPhieu.fromJson)
        .toList();
  }

  Future<void> nhapDiem({
    required String maDeTai,
    required String loaiDiem,
    required double diemSo,
    required String nhanXet,
  }) async {
    await client.post('/diem', {
      'maDeTai': maDeTai,
      'loaiDiem': loaiDiem,
      'diemSo': diemSo,
      'nhanXet': nhanXet,
    });
  }

  Future<List<Map<String, dynamic>>> getThongKeTheoKhoa({
    String khoa = '',
  }) async {
    final data = await client.get(
      '/thong-ke/theo-khoa',
      query: khoa.isNotEmpty ? {'khoa': khoa} : null,
    );
    return data is List ? data.whereType<Map<String, dynamic>>().toList() : [];
  }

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
  }) async {
    await client.uploadMultipart(
      '/tai-lieu/upload',
      fields: {
        'maDeTai': maDeTai,
        'loaiTaiLieu': loaiTaiLieu,
        'cheDoXem': cheDoXem,
      },
      filename: filename,
      bytes: bytes,
    );
  }

  Future<void> deleteTaiLieu(int id) async => client.delete('/tai-lieu/$id');

  Future<List<TaiLieu>> getTaiLieuList({
    String maDeTai = '',
    String q = '',
    String loaiTaiLieu = '',
  }) async {
    final data = await client.get(
      '/tai-lieu/tat-ca',
      query: {
        if (maDeTai.isNotEmpty) 'maDeTai': maDeTai,
        if (q.isNotEmpty) 'q': q,
        if (loaiTaiLieu.isNotEmpty) 'loaiTaiLieu': loaiTaiLieu,
      },
    );
    if (data is! List) return [];
    return data
        .whereType<Map<String, dynamic>>()
        .map(TaiLieu.fromJson)
        .toList();
  }

  Future<List<CongViec>> getCongViec(String maDeTai) async {
    final data = await client.get('/cong-viec', query: {'maDeTai': maDeTai});
    if (data is! List) return [];
    return data
        .whereType<Map<String, dynamic>>()
        .map(CongViec.fromJson)
        .toList();
  }

  Future<void> taoCongViec(String maDeTai, String tieuDe, String moTa) async {
    await client.post('/cong-viec', {
      'maDeTai': maDeTai,
      'tieuDe': tieuDe,
      'moTa': moTa,
      'cotTrangThai': 'CAN_LAM',
      'doUuTien': 'TRUNG_BINH',
    });
  }

  Future<void> diChuyenCongViec(int id, String cotMoi) async {
    await client.put('/cong-viec/$id/di-chuyen', {
      'cotTrangThai': cotMoi,
      'thuTu': 0,
    });
  }

  Future<List<TinNhan>> getLichSuChat(String maDeTai) async {
    final data =
        await client.get('/chat/$maDeTai/tin-nhan') as Map<String, dynamic>;
    final msgs = data['messages'] as List? ?? [];
    return msgs
        .whereType<Map<String, dynamic>>()
        .map(TinNhan.fromJson)
        .toList();
  }

  Future<TinNhan> guiTinNhan(String maDeTai, String noiDung) async {
    final data = await client.post('/chat/$maDeTai/tin-nhan', {
      'noiDung': noiDung,
    });
    return TinNhan.fromJson(data as Map<String, dynamic>);
  }
}
