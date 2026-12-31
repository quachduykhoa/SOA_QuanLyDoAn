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
  List<BieuMau> bieuMauList = [];
  List<TaiLieu> taiLieuList = [];
  List<CongViec> congViecList = [];
  List<TinNhan> chatMessages = [];
  List<GiangVien> giangVienList = [];
  List<SinhVien> sinhVienList = [];

  bool isLoading = false;
  bool chatWsConnected = false;
  int _thongKeReqId = 0;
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

  Future<void> loadThongKe({String khoa = '', String maDot = ''}) async {
    final reqId = ++_thongKeReqId;
    isLoading = true;
    error = null;
    successMsg = null;
    notifyListeners();
    try {
      final results = await Future.wait([
        model.getThongKeTrangThai(khoa: khoa, maDot: maDot),
        model.getTiLeKetQua(khoa: khoa, maDot: maDot),
        model.getThongKeTheoKhoa(khoa: khoa, maDot: maDot),
      ]);
      if (reqId != _thongKeReqId) return;
      thongKe = results[0] as ThongKeTrangThai;
      tiLeKetQua = results[1] as Map<String, dynamic>;
      thongKeTheoKhoa = results[2] as List<Map<String, dynamic>>;
    } catch (e) {
      if (reqId != _thongKeReqId) return;
      error = e.toString();
    } finally {
      if (reqId == _thongKeReqId) {
        isLoading = false;
        notifyListeners();
      }
    }
  }

  Future<void> xuatBaoCaoExcel({String khoa = '', String maDot = ''}) =>
      _runAction(() async {
        final bytes = await model.xuatBaoCaoCsv(khoa: khoa, maDot: maDot);
        final suffix =
            '${maDot.isNotEmpty ? "_$maDot" : ""}${khoa.isNotEmpty ? "_$khoa" : ""}';
        final name =
            'Bao_Cao_Thong_Ke_NCKH${suffix.isNotEmpty ? suffix : "_QNU"}.csv';
        triggerBrowserDownload(bytes, name, 'text/csv;charset=utf-8');
        return 'Đã tải xuống báo cáo $name';
      });

  Future<void> loadBieuMau() => _run(() async {
    bieuMauList = await model.getBieuMauList();
  });

  Future<bool> uploadBieuMau({
    required String tieuDe,
    required String moTa,
    String maMau = '',
    required String filename,
    required Uint8List bytes,
  }) => _runAction(() async {
    await model.uploadBieuMau(
      tieuDe: tieuDe,
      moTa: moTa,
      maMau: maMau,
      filename: filename,
      bytes: bytes,
    );
    bieuMauList = await model.getBieuMauList();
    return 'Đã đăng biểu mẫu chuẩn "$tieuDe"';
  });

  Future<void> deleteBieuMau(BieuMau bm) => _runAction(() async {
    await model.deleteBieuMau(bm.id);
    bieuMauList = await model.getBieuMauList();
    return 'Đã xóa biểu mẫu "${bm.tieuDe}"';
  });

  Future<void> capNhatCheDoXemTaiLieu(
    TaiLieu tl,
    String cheDoXem, {
    String filterMaDeTai = '',
    String filterQ = '',
    String filterLoai = '',
  }) => _runAction(() async {
    await model.capNhatCheDoXemTaiLieu(tl.id, cheDoXem);
    taiLieuList = await model.getTaiLieuList(
      maDeTai: filterMaDeTai,
      q: filterQ,
      loaiTaiLieu: filterLoai,
    );
    final label = cheDoXem == 'CONG_KHAI' ? 'Công khai' : 'Nội bộ nhóm & HĐ';
    return 'Đã chuyển "${tl.tenFile}" sang chế độ $label';
  });

  Future<void> downloadBieuMauQnu(String maMau, String filename) =>
      _runAction(() async {
        final bytes = await model.downloadBieuMau(maMau);
        final lower = filename.toLowerCase();
        final mime = lower.endsWith('.pdf')
            ? 'application/pdf'
            : lower.endsWith('.docx')
            ? 'application/vnd.openxmlformats-officedocument.wordprocessingml.document'
            : lower.endsWith('.csv')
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

  Future<void> danhDauDaDocChat(String maDeTai) => _runAction(() async {
    await model.danhDauDaDocChat(maDeTai);
    return 'Đã đánh dấu đã đọc tất cả tin nhắn';
  }, notifyBefore: false);

  Future<Map<String, dynamic>?> tomTatChatAi(String maDeTai) async {
    error = null;
    successMsg = null;
    notifyListeners();
    try {
      return await model.tomTatChatAi(maDeTai);
    } catch (e) {
      error = e.toString();
      notifyListeners();
      return null;
    }
  }

  void resetSession() {
    disconnectChatWs();
    thongKe = null;
    tiLeKetQua = null;
    thongKeTheoKhoa = [];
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
