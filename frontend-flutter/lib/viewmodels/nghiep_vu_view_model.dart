import 'package:flutter/foundation.dart';

import '../data/chat_ws_client.dart';
import '../data/nghiep_vu_model.dart';
import '../data/web_file_helper.dart';
import '../models/hoat_dong.dart';

class NghiepVuViewModel extends ChangeNotifier {
  final NghiepVuModel model;

  ThongKeTrangThai? thongKe;
  Map<String, dynamic>? tiLeKetQua;
  List<Map<String, dynamic>> thongKeTheoKhoa = [];
  List<HoiDong> hoiDongList = [];
  List<DiemPhieu> diemList = [];
  List<TaiLieu> taiLieuList = [];
  List<CongViec> congViecList = [];
  List<TinNhan> chatMessages = [];
  List<GiangVien> giangVienList = [];
  List<SinhVien> sinhVienList = [];

  bool isLoading = false;
  bool chatWsConnected = false;
  String? error;
  String? successMsg;
  final _chatWs = ChatWsClient();

  NghiepVuViewModel(this.model);

  Future<void> _run(Future<void> Function() task) async {
    isLoading = true;
    error = null;
    successMsg = null;
    notifyListeners();
    try {
      await task();
    } catch (e) {
      error = e.toString();
    } finally {
      isLoading = false;
      notifyListeners();
    }
  }

  Future<bool> _runAction(
    Future<String?> Function() action, {
    bool notifyBefore = true,
  }) async {
    error = null;
    successMsg = null;
    if (notifyBefore) notifyListeners();
    try {
      successMsg = await action();
      notifyListeners();
      return true;
    } catch (e) {
      error = e.toString();
      notifyListeners();
      return false;
    }
  }

  Future<void> loadThongKe({String khoa = ''}) => _run(() async {
    thongKe = await model.getThongKeTrangThai(khoa: khoa);
    tiLeKetQua = await model.getTiLeKetQua(khoa: khoa);
    thongKeTheoKhoa = await model.getThongKeTheoKhoa(khoa: khoa);
  });

  Future<void> xuatBaoCaoExcel({String khoa = ''}) => _runAction(() async {
    final bytes = await model.xuatBaoCaoCsv(khoa: khoa);
    final name =
        'Bao_Cao_Thong_Ke_NCKH${khoa.isNotEmpty ? "_$khoa" : "_QNU"}.csv';
    triggerBrowserDownload(bytes, name, 'text/csv;charset=utf-8');
    return 'Đã tải xuống báo cáo $name';
  });

  Future<void> downloadBieuMauQnu(String maMau, String filename) =>
      _runAction(() async {
        final bytes = await model.downloadBieuMau(maMau);
        final mime = filename.endsWith('.pdf')
            ? 'application/pdf'
            : filename.endsWith('.docx')
            ? 'application/vnd.openxmlformats-officedocument.wordprocessingml.document'
            : filename.endsWith('.csv')
            ? 'text/csv;charset=utf-8'
            : 'application/octet-stream';
        triggerBrowserDownload(bytes, filename, mime);
        return 'Đã tải xuống biểu mẫu chuẩn $filename';
      });

  Future<void> downloadTaiLieu(TaiLieu tl) => _runAction(() async {
    final bytes = await model.downloadTaiLieu(tl.id);
    triggerBrowserDownload(bytes, tl.tenFile, 'application/octet-stream');
    return 'Đã tải tệp ${tl.tenFile}';
  });

  Future<bool> uploadTaiLieu({
    required String maDeTai,
    required String loaiTaiLieu,
    required String cheDoXem,
    required String filename,
    required Uint8List bytes,
    String filterMaDeTai = '',
    String filterQ = '',
    String filterLoai = '',
  }) => _runAction(() async {
    await model.uploadTaiLieu(
      maDeTai: maDeTai,
      loaiTaiLieu: loaiTaiLieu,
      cheDoXem: cheDoXem,
      filename: filename,
      bytes: bytes,
    );
    taiLieuList = await model.getTaiLieuList(
      maDeTai: filterMaDeTai,
      q: filterQ,
      loaiTaiLieu: filterLoai,
    );
    return 'Upload tài liệu "$filename" cho đề tài $maDeTai thành công!';
  });

  Future<void> deleteTaiLieu(
    TaiLieu tl, {
    String filterMaDeTai = '',
    String filterQ = '',
    String filterLoai = '',
  }) => _runAction(() async {
    await model.deleteTaiLieu(tl.id);
    taiLieuList = await model.getTaiLieuList(
      maDeTai: filterMaDeTai,
      q: filterQ,
      loaiTaiLieu: filterLoai,
    );
    return 'Đã xóa tài liệu "${tl.tenFile}"';
  });

  Future<({List<HoiDong> councils, List<DiemPhieu> scores})>
  loadTopicEvaluation(String maDeTai) async {
    final councilsFuture = model.getHoiDongList().catchError(
      (_) => <HoiDong>[],
    );
    final scoresFuture = model
        .getDiemByDeTai(maDeTai)
        .catchError((_) => <DiemPhieu>[]);
    final councils = await councilsFuture;
    final scores = await scoresFuture;
    return (councils: councils, scores: scores);
  }

  Future<void> loadHoiDong() => _run(() async {
    hoiDongList = await model.getHoiDongList();
    if (giangVienList.isEmpty) {
      try {
        giangVienList = await model.getGiangVienList();
      } catch (_) {}
    }
  });

  Future<bool> _runHoiDongAction(
    Future<void> Function() action,
    String okMsg,
  ) => _runAction(() async {
    await action();
    hoiDongList = await model.getHoiDongList();
    return okMsg;
  });

  Future<bool> taoHoiDong(Map<String, dynamic> payload) => _runHoiDongAction(
    () => model.taoHoiDong(payload),
    'Đã thành lập Hội đồng ${payload['maHoiDong']} thành công!',
  );

  Future<bool> phanCongGiangVien(
    String maHd,
    String maGv,
    String tenGv,
    String vaiTro,
  ) => _runHoiDongAction(
    () => model.phanCongGiangVien(maHd, maGv, tenGv, vaiTro),
    'Đã phân công $tenGv ($vaiTro) vào Hội đồng $maHd',
  );

  Future<bool> ganDeTaiHoiDong(String maHd, String maDeTai, String tenDeTai) =>
      _runHoiDongAction(
        () => model.ganDeTaiHoiDong(maHd, maDeTai, tenDeTai),
        'Đã gán đề tài $maDeTai vào Hội đồng $maHd',
      );

  Future<bool> xoaThanhVienHoiDong(String maHd, int id) => _runHoiDongAction(
    () => model.xoaThanhVienHoiDong(maHd, id),
    'Đã gỡ giảng viên khỏi Hội đồng $maHd',
  );

  Future<bool> goDeTaiHoiDong(String maHd, int id) => _runHoiDongAction(
    () => model.goDeTaiHoiDong(maHd, id),
    'Đã gỡ đề tài khỏi Hội đồng $maHd',
  );

  Future<void> loadDiem(String maDeTai) => _run(() async {
    diemList = await model.getDiemByDeTai(maDeTai);
  });

  Future<bool> nhapDiem({
    required String maDeTai,
    required String loaiDiem,
    required double diemSo,
    required String nhanXet,
  }) => _runAction(() async {
    await model.nhapDiem(
      maDeTai: maDeTai,
      loaiDiem: loaiDiem,
      diemSo: diemSo,
      nhanXet: nhanXet,
    );
    diemList = await model.getDiemByDeTai(maDeTai);
    return 'Nhập phiếu điểm cho $maDeTai thành công!';
  });

  Future<void> loadTaiLieu({
    String maDeTai = '',
    String q = '',
    String loaiTaiLieu = '',
  }) => _run(() async {
    taiLieuList = await model.getTaiLieuList(
      maDeTai: maDeTai,
      q: q,
      loaiTaiLieu: loaiTaiLieu,
    );
  });

  Future<void> loadCongViecVaChat(String maDeTai) async {
    await _run(() async {
      congViecList = await model.getCongViec(maDeTai);
      chatMessages = await model.getLichSuChat(maDeTai);
    });
    if (error == null) _connectChatWs(maDeTai);
  }

  Future<void> _connectChatWs(String maDeTai) async {
    disconnectChatWs();
    try {
      final ticket = await model.getWsTicket();
      if (ticket.isEmpty) return;
      _chatWs.connect(
        ticket: ticket,
        maDeTai: maDeTai,
        onMessage: (msg) {
          if (chatMessages.any((m) => m.id == msg.id)) return;
          chatMessages = [...chatMessages, msg];
          notifyListeners();
        },
        onStatus: (connected) {
          if (chatWsConnected == connected) return;
          chatWsConnected = connected;
          notifyListeners();
        },
      );
    } catch (_) {
      chatWsConnected = false;
    }
  }

  void disconnectChatWs() {
    _chatWs.disconnect();
    chatWsConnected = false;
  }

  Future<bool> taoCongViec(String maDeTai, String tieuDe, String moTa) =>
      _runAction(() async {
        await model.taoCongViec(maDeTai, tieuDe, moTa);
        congViecList = await model.getCongViec(maDeTai);
        return 'Đã thêm công việc mới';
      }, notifyBefore: false);

  Future<void> diChuyenCongViec(String maDeTai, int id, String cotMoi) =>
      _runAction(() async {
        await model.diChuyenCongViec(id, cotMoi);
        congViecList = await model.getCongViec(maDeTai);
        return null;
      }, notifyBefore: false);

  Future<bool> guiTinNhan(String maDeTai, String noiDung) async {
    if (noiDung.trim().isEmpty) return false;
    return _runAction(() async {
      final msg = await model.guiTinNhan(maDeTai, noiDung.trim());
      if (!chatMessages.any((m) => m.id == msg.id)) {
        chatMessages = [...chatMessages, msg];
      }
      return null;
    }, notifyBefore: false);
  }

  void resetSession() {
    disconnectChatWs();
    hoiDongList = [];
    diemList = [];
    taiLieuList = [];
    congViecList = [];
    chatMessages = [];
    giangVienList = [];
    sinhVienList = [];
    error = null;
    successMsg = null;
    notifyListeners();
  }

  Future<void> loadNhanSu() => _run(() async {
    giangVienList = await model.getGiangVienList();
    try {
      sinhVienList = await model.getSinhVienList();
    } catch (_) {
      sinhVienList = [];
    }
  });
}
