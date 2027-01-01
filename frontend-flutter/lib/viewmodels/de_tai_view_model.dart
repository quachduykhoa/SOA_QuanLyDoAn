import 'package:flutter/foundation.dart';

import '../data/de_tai_model.dart';
import '../models/de_tai.dart';
import '../models/hoat_dong.dart';

class DeTaiViewModel extends ChangeNotifier {
  final DeTaiModel model;

  List<DeTai> deTaiList = [];
  List<DeTai> myTopics = [];
  List<SemanticSearchItem> semanticResults = [];
  List<Khoa> khoaList = [];
  List<DotNghienCuu> dotList = [];
  DotNghienCuu? activeDot;

  String searchText = '';
  String filterKhoa = '';
  String filterStatus = '';
  bool isSemanticMode = false;
  int currentPage = 0;
  int totalPages = 1;
  int totalElements = 0;

  bool isLoading = false;
  String? error;
  String? successMsg;

  DeTaiViewModel(this.model);

  Future<void> loadKhoaList() async {
    try {
      khoaList = await model.getKhoaList();
      notifyListeners();
    } catch (_) {}
  }

  Future<void> loadDots() async {
    isLoading = true;
    error = null;
    notifyListeners();
    try {
      if (khoaList.isEmpty) {
        khoaList = await model.getKhoaList();
      }
      dotList = await model.getDotList();
      activeDot = await model.getDotHienTai();
    } catch (e) {
      error = e.toString();
    } finally {
      isLoading = false;
      notifyListeners();
    }
  }

  Future<void> initCatalog() async {
    try {
      khoaList = await model.getKhoaList();
      dotList = await model.getDotList();
      activeDot = await model.getDotHienTai();
      notifyListeners();
    } catch (_) {}
    await searchDeTai(page: 0);
  }

  Future<Map<String, dynamic>> getHoSoStatus(String maDeTai) =>
      model.getHoSoStatus(maDeTai);

  Future<({List<GiangVien> giangVien, List<SinhVien> sinhVien})>
  getNhanSuKhaDung(String loaiDeTai) => model.getNhanSuKhaDung(loaiDeTai);

  Future<void> searchDeTai({int page = 0, bool preserveSuccess = false}) async {
    isLoading = true;
    error = null;
    if (!preserveSuccess) successMsg = null;
    currentPage = page;
    notifyListeners();

    try {
      if (isSemanticMode && searchText.trim().isNotEmpty) {
        semanticResults = await model.semanticSearch(searchText);
      } else {
        semanticResults = [];
        final res = await model.timKiemDeTai(
          q: searchText,
          trangThai: filterStatus,
          maKhoa: filterKhoa,
          page: page,
        );
        deTaiList = res.items;
        totalElements = res.totalElements;
        totalPages = res.totalPages > 0 ? res.totalPages : 1;
      }
    } catch (e) {
      error = e.toString();
    } finally {
      isLoading = false;
      notifyListeners();
    }
  }

  Future<bool> taoDeTai(Map<String, dynamic> payload) async {
    isLoading = true;
    error = null;
    successMsg = null;
    notifyListeners();

    try {
      final created = await model.taoDeTai(payload);
      successMsg = 'Tạo đề tài thành công (${created.maDeTai})!';
      await searchDeTai(page: 0, preserveSuccess: true);
      return true;
    } catch (e) {
      error = e.toString();
      isLoading = false;
      notifyListeners();
      return false;
    }
  }

  Future<bool> _runAction(
    Future<void> Function() action,
    String okMsg, {
    bool reloadDots = false,
  }) async {
    error = null;
    successMsg = null;
    notifyListeners();
    try {
      await action();
      successMsg = okMsg;
      if (reloadDots) {
        dotList = await model.getDotList();
        activeDot = await model.getDotHienTai();
        notifyListeners();
      } else {
        await searchDeTai(page: currentPage, preserveSuccess: true);
      }
      return true;
    } catch (e) {
      error = e.toString();
      notifyListeners();
      return false;
    }
  }

  Future<void> dangKyThamGia(String maDeTai, String maSv) => _runAction(
    () => model.dangKyThamGia(maDeTai, maSv),
    'Đã gửi yêu cầu xin tham gia đề tài $maDeTai!',
  );

  Future<bool> duyetThanhVien(String maDeTai, int dangKyId, bool chapNhan) =>
      _runAction(
        () => model.duyetThanhVien(maDeTai, dangKyId, chapNhan),
        chapNhan
            ? 'Đã đồng ý cho sinh viên vào nhóm $maDeTai'
            : 'Đã từ chối yêu cầu vào nhóm $maDeTai',
      );

  Future<bool> xetDuyetThuyetMinh(
    String maDeTai,
    bool chapNhan, {
    String? lyDo,
  }) => _runAction(
    () => model.xetDuyetThuyetMinh(maDeTai, chapNhan, lyDo: lyDo),
    chapNhan
        ? 'Đã duyệt đề tài $maDeTai triển khai!'
        : 'Đã kết luận không chấp nhận đề tài $maDeTai',
  );

  Future<bool> giaHanDeTai(String maDeTai) => _runAction(
    () => model.giaHanDeTai(maDeTai),
    'Đã gia hạn thực hiện đề tài $maDeTai',
  );

  Future<bool> nopBaoCaoNghiemThu(String maDeTai) => _runAction(
    () => model.nopBaoCaoNghiemThu(maDeTai),
    'Đã nộp báo cáo hoàn thành $maDeTai — chuyển sang Chờ nghiệm thu',
  );

  Future<bool> nghiemThuDeTai(String maDeTai) => _runAction(
    () => model.nghiemThuDeTai(maDeTai),
    'Đã xác nhận nghiệm thu hoàn thành đề tài $maDeTai!',
  );

  Future<bool> huyDeTai(String maDeTai) => _runAction(
    () => model.huyDeTai(maDeTai),
    'Đã cập nhật trạng thái hủy cho đề tài $maDeTai',
  );

  Future<bool> boHuyDeTai(String maDeTai) => _runAction(
    () => model.boHuyDeTai(maDeTai),
    'Đã khôi phục đề tài $maDeTai thành công',
  );

  Future<bool> xoaDeTai(String maDeTai) => _runAction(
    () => model.xoaDeTai(maDeTai),
    'Đã xóa vĩnh viễn đề tài $maDeTai',
  );

  Future<bool> phanCongDaiDien(String maDeTai, String maSv) => _runAction(
    () => model.phanCongDaiDien(maDeTai, maSv),
    'Đã chuyển quyền đại diện nhóm $maDeTai cho $maSv',
  );

  Future<bool> kickThanhVien(String maDeTai, int dangKyId) => _runAction(
    () => model.kickThanhVien(maDeTai, dangKyId),
    'Đã xóa thành viên khỏi nhóm $maDeTai',
  );

  Future<Map<String, String>> fetchReportDeadlines() async {
    final cycles = await model.getDotList();
    return {for (final cycle in cycles) cycle.maDot: cycle.hanNopBaoCao};
  }

  Future<List<DeTai>> fetchMyTopics({bool includePending = false}) async {
    final all = await model.getDeTaiCuaToi();
    final statuses = {
      if (includePending) 'CHO_DUYET',
      'DA_DUYET',
      'DANG_THUC_HIEN',
      'CHO_NGHIEM_THU',
    };
    return all.reversed.where((dt) => statuses.contains(dt.trangThai)).toList();
  }

  Future<List<DeTai>> loadMyTopics({bool includePending = false}) async {
    try {
      myTopics = await fetchMyTopics(includePending: includePending);
      notifyListeners();
      return myTopics;
    } catch (_) {
      return myTopics;
    }
  }

  void resetSession() {
    error = null;
    successMsg = null;
    myTopics = [];
    semanticResults = [];
    isSemanticMode = false;
    notifyListeners();
  }

  Future<bool> taoDot(Map<String, dynamic> payload) => _runAction(
    () => model.taoDot(payload),
    'Đã tạo Đợt NCKH mới (${payload['maDot']}) thành công!',
    reloadDots: true,
  );

  Future<void> toggleDotStatus(DotNghienCuu dot) => _runAction(
    () => dot.trangThai == 'DANG_MO'
        ? model.dongDot(dot.maDot)
        : model.moDot(dot.maDot),
    dot.trangThai == 'DANG_MO'
        ? 'Đã đóng Đợt ${dot.maDot}'
        : 'Đã mở Đợt ${dot.maDot}',
    reloadDots: true,
  );
}
