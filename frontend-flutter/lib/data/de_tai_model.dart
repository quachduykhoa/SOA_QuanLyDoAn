import '../models/de_tai.dart';
import 'api_client.dart';

class DeTaiModel {
  final ApiClient client;

  DeTaiModel(this.client);

  Future<List<Khoa>> getKhoaList() async {
    final data = await client.get('/khoa');
    if (data is! List) return [];
    return data.whereType<Map<String, dynamic>>().map(Khoa.fromJson).toList();
  }

  Future<List<DotNghienCuu>> getDotList() async {
    final data = await client.get('/dot-nckh');
    if (data is! List) return [];
    return data
        .whereType<Map<String, dynamic>>()
        .map(DotNghienCuu.fromJson)
        .toList();
  }

  Future<DotNghienCuu?> getDotHienTai() async {
    final data = await client.get('/dot-nckh/hien-tai');
    if (data is Map<String, dynamic>) return DotNghienCuu.fromJson(data);
    return null;
  }

  Future<({List<DeTai> items, int totalElements, int totalPages})>
  timKiemDeTai({
    String q = '',
    String trangThai = '',
    String maKhoa = '',
    int page = 0,
    int size = 20,
  }) async {
    final params = <String, String>{
      'page': '$page',
      'size': '$size',
      if (q.trim().isNotEmpty) 'q': q.trim(),
      if (trangThai.isNotEmpty) 'trangThai': trangThai,
      if (maKhoa.isNotEmpty) 'maKhoa': maKhoa,
    };
    final data = await client.get(
      '/detai/tim-kiem',
      query: params,
    ) as Map<String, dynamic>;
    final rawList = data['content'] as List? ?? [];
    return (
      items: rawList
          .whereType<Map<String, dynamic>>()
          .map(DeTai.fromJson)
          .toList(),
      totalElements: (data['totalElements'] as num?)?.toInt() ?? 0,
      totalPages: (data['totalPages'] as num?)?.toInt() ?? 1,
    );
  }

  Future<List<DeTai>> getDeTaiCuaToi() async {
    final data = await client.get('/detai/cua-toi');
    if (data is! List) return [];
    return data.whereType<Map<String, dynamic>>().map(DeTai.fromJson).toList();
  }

  Future<List<SemanticSearchItem>> semanticSearch(String query) async {
    final data = await client.post('/ai/semantic-search', {
      'query': query.trim(),
      'loai': 'ALL',
      'topK': 12,
    });
    if (data is! List) return [];
    return data
        .whereType<Map<String, dynamic>>()
        .map(SemanticSearchItem.fromJson)
        .toList();
  }

  Future<DeTai> taoDeTai(Map<String, dynamic> payload) async {
    final data = await client.post('/detai', payload);
    return DeTai.fromJson(data as Map<String, dynamic>);
  }

  Future<Map<String, dynamic>> kiemTraTrung(
    String tenDeTai,
    String moTa,
  ) async {
    final data = await client.post('/detai/kiem-tra-trung', {
      'tenDeTai': tenDeTai,
      'moTa': moTa,
    });
    return (data is Map<String, dynamic>) ? data : <String, dynamic>{};
  }

  Future<void> dangKyThamGia(String maDeTai, String maSv) async {
    await client.post('/detai/dang-ky', {'maDeTai': maDeTai, 'maSv': maSv});
  }

  Future<void> duyetThanhVien(
    String maDeTai,
    int dangKyId,
    bool chapNhan,
  ) async {
    await client.put('/detai/$maDeTai/dang-ky/$dangKyId/duyet', {
      'chapNhan': chapNhan,
    });
  }

  Future<void> xetDuyetThuyetMinh(
    String maDeTai,
    bool chapNhan, {
    String? lyDo,
  }) async {
    await client.post('/detai/$maDeTai/xet-duyet-thuyet-minh', {
      'chapNhan': chapNhan,
      if (lyDo != null && lyDo.trim().isNotEmpty) 'lyDo': lyDo.trim(),
    });
  }

  Future<void> giaHanDeTai(String maDeTai) async =>
      client.post('/detai/$maDeTai/gia-han');
  Future<void> nopBaoCaoNghiemThu(String maDeTai) async =>
      client.post('/detai/$maDeTai/nop-nghiem-thu');
  Future<void> nghiemThuDeTai(String maDeTai) async =>
      client.post('/detai/$maDeTai/nghiem-thu');
  Future<void> huyDeTai(String maDeTai) async =>
      client.post('/detai/$maDeTai/huy');
  Future<void> boHuyDeTai(String maDeTai) async =>
      client.post('/detai/$maDeTai/bo-huy');
  Future<void> xoaDeTai(String maDeTai) async =>
      client.delete('/detai/$maDeTai');
  Future<void> phanCongDaiDien(String maDeTai, String maSv) async =>
      client.put('/detai/$maDeTai/phan-cong-dai-dien', {'maSv': maSv});
  Future<void> kickThanhVien(String maDeTai, int dangKyId) async =>
      client.delete('/detai/$maDeTai/thanh-vien/$dangKyId');

  Future<Map<String, dynamic>> getHoSoStatus(String maDeTai) async {
    final data = await client.get('/tai-lieu/trang-thai-ho-so/$maDeTai');
    return data is Map<String, dynamic> ? data : <String, dynamic>{};
  }

  Future<void> taoDot(Map<String, dynamic> payload) async =>
      client.post('/dot-nckh', payload);
  Future<void> moDot(String maDot) async => client.post('/dot-nckh/$maDot/mo');
  Future<void> dongDot(String maDot) async =>
      client.post('/dot-nckh/$maDot/dong');
}
