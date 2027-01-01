import '../models/de_tai.dart';
import '../models/hoat_dong.dart';
import 'api_client.dart';

class DeTaiModel {
  final ApiClient client;

  DeTaiModel(this.client);

  Future<List<Khoa>> getKhoaList() => client.getList('/khoa', Khoa.fromJson);

  Future<List<DotNghienCuu>> getDotList() =>
      client.getList('/dot-nckh', DotNghienCuu.fromJson);

  Future<DotNghienCuu?> getDotHienTai() async {
    final data = await client.get('/dot-nckh/hien-tai');
    return data is Map<String, dynamic> ? DotNghienCuu.fromJson(data) : null;
  }

  Future<({List<DeTai> items, int totalElements, int totalPages})>
  timKiemDeTai({
    String q = '',
    String trangThai = '',
    String maKhoa = '',
    int page = 0,
    int size = 20,
  }) async {
    final data = await client.get(
      '/detai/tim-kiem',
      query: {
        'page': '$page',
        'size': '$size',
        if (q.trim().isNotEmpty) 'q': q.trim(),
        if (trangThai.isNotEmpty) 'trangThai': trangThai,
        if (maKhoa.isNotEmpty) 'maKhoa': maKhoa,
      },
    ) as Map<String, dynamic>;
    return (
      items: ApiClient.parseList(data['content'], DeTai.fromJson),
      totalElements: (data['totalElements'] as num?)?.toInt() ?? 0,
      totalPages: (data['totalPages'] as num?)?.toInt() ?? 1,
    );
  }

  Future<List<DeTai>> getDeTaiCuaToi() =>
      client.getList('/detai/cua-toi', DeTai.fromJson);

  Future<List<DeTai>> getDeTaiDanhGia(Set<String> codes) async {
    if (codes.isEmpty) return [];
    final data = await client.get('/detai') as List;
    return [
      for (final topic in data.whereType<Map<String, dynamic>>())
        if (codes.contains(topic['maDeTai'])) DeTai.fromJson(topic),
    ];
  }

  Future<({List<GiangVien> giangVien, List<SinhVien> sinhVien})>
  getNhanSuKhaDung(String loaiDeTai) async {
    final data = await client.get(
      '/detai/nhan-su-kha-dung',
      query: {'loaiDeTai': loaiDeTai},
    ) as Map<String, dynamic>;
    return (
      giangVien: ApiClient.parseList(data['giangVien'], GiangVien.fromJson),
      sinhVien: ApiClient.parseList(data['sinhVien'], SinhVien.fromJson),
    );
  }

  Future<List<SemanticSearchItem>> semanticSearch(String query) async {
    final data = await client.post('/ai/semantic-search', {
      'query': query.trim(),
      'loai': 'ALL',
      'topK': 12,
    });
    return ApiClient.parseList(data, SemanticSearchItem.fromJson);
  }

  Future<DeTai> taoDeTai(Map<String, dynamic> payload) async => DeTai.fromJson(
    await client.post('/detai', payload) as Map<String, dynamic>,
  );

  Future<void> dangKyThamGia(String maDeTai, String maSv) async =>
      client.post('/detai/dang-ky', {'maDeTai': maDeTai, 'maSv': maSv});

  Future<void> duyetThanhVien(String maDeTai, int id, bool chapNhan) async =>
      client.put('/detai/$maDeTai/dang-ky/$id/duyet', {'chapNhan': chapNhan});

  Future<void> xetDuyetThuyetMinh(
    String maDeTai,
    bool chapNhan, {
    String? lyDo,
  }) async => client.post('/detai/$maDeTai/xet-duyet-thuyet-minh', {
    'chapNhan': chapNhan,
    if (lyDo != null && lyDo.trim().isNotEmpty) 'lyDo': lyDo.trim(),
  });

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
  Future<void> kickThanhVien(String maDeTai, int id) async =>
      client.delete('/detai/$maDeTai/thanh-vien/$id');

  Future<Map<String, dynamic>> getHoSoStatus(String maDeTai) async {
    final data = await client.get('/tai-lieu/trang-thai-ho-so/$maDeTai');
    return data is Map<String, dynamic> ? data : {};
  }

  Future<void> taoDot(Map<String, dynamic> payload) async =>
      client.post('/dot-nckh', payload);
  Future<void> moDot(String maDot) async => client.post('/dot-nckh/$maDot/mo');
  Future<void> dongDot(String maDot) async =>
      client.post('/dot-nckh/$maDot/dong');
}
