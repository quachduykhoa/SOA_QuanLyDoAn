import 'package:flutter/foundation.dart';

import '../data/chat_ws_client.dart';
import '../data/nghiep_vu_model.dart';
import '../data/web_file_helper.dart';
import '../models/auth_user.dart';
import '../models/de_tai.dart';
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
  bool loadingRoom = false;
  final _savingTasks = <int>{};
  bool get savingTasks => _savingTasks.isNotEmpty;
  bool savingTask(int id) => _savingTasks.contains(id);
  int _roomRequest = 0;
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
    int? roomRequest,
  }) async {
    error = null;
    successMsg = null;
    if (notifyBefore) notifyListeners();
    try {
      final result = await action();
      if (roomRequest != null && roomRequest != _roomRequest) return false;
      successMsg = result;
      notifyListeners();
      return true;
    } catch (e) {
      if (roomRequest != null && roomRequest != _roomRequest) return false;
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

  Future<void> xuatBaoCaoExcel({
    String khoa = '',
    String maDot = '',
  }) => _runAction(() async {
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

  Future<List<DeTai>> topicsAwaitingDefense(List<DeTai> topics) async {
    final graded = await Future.wait(
      topics.map((topic) => model.hasDefenseGrade(topic.maDeTai)),
    );
    return [
      for (final (i, topic) in topics.indexed)
        if (!graded[i]) topic,
    ];
  }

  Future<void> loadCongViecVaChat(String maDeTai) async {
    disconnectChatWs();
    final request = _roomRequest;
    loadingRoom = true;
    error = null;
    successMsg = null;
    notifyListeners();
    try {
      await Future.wait([
        model.getCongViec(maDeTai).then((tasks) {
          if (request == _roomRequest) congViecList = tasks;
        }),
        model.getLichSuChat(maDeTai).then((messages) {
          if (request != _roomRequest) return;
          chatMessages = messages;
          _connectChatWs(maDeTai, request);
        }),
      ]);
    } catch (e) {
      if (request == _roomRequest) error = e.toString();
    } finally {
      if (request == _roomRequest) {
        loadingRoom = false;
        notifyListeners();
      }
    }
  }

  Future<void> _connectChatWs(String maDeTai, int request) async {
    try {
      final ticket = await model.getWsTicket();
      if (ticket.isEmpty || request != _roomRequest) return;
      _chatWs.connect(
        ticket: ticket,
        maDeTai: maDeTai,
        onMessage: (msg) {
          if (request != _roomRequest) return;
          if (chatMessages.any((m) => m.id == msg.id)) return;
          chatMessages = [...chatMessages, msg];
          notifyListeners();
        },
        onStatus: (connected) {
          if (request != _roomRequest || chatWsConnected == connected) return;
          chatWsConnected = connected;
          notifyListeners();
        },
      );
    } catch (_) {
      if (request == _roomRequest) chatWsConnected = false;
    }
  }

  void disconnectChatWs() {
    _roomRequest++;
    _savingTasks.clear();
    congViecList = [];
    chatMessages = [];
    loadingRoom = false;
    _chatWs.disconnect();
    chatWsConnected = false;
  }

  Future<bool> taoCongViec(String maDeTai, String tieuDe, String moTa) async {
    final request = _roomRequest;
    return _runAction(
      () async {
        await model.taoCongViec(maDeTai, tieuDe, moTa);
        final tasks = await model.getCongViec(maDeTai);
        if (request == _roomRequest) congViecList = tasks;
        return 'Đã thêm công việc mới';
      },
      notifyBefore: false,
      roomRequest: request,
    );
  }

  Future<void> nhanNhiemVu(String maDeTai, int id, AuthUser user) =>
      _updateStudentTask(maDeTai, id, user);

  Future<void> capNhatTienDo(
    String maDeTai,
    int id,
    AuthUser user,
    int percent,
  ) => _updateStudentTask(maDeTai, id, user, percent: percent);

  Future<void> _updateStudentTask(
    String maDeTai,
    int id,
    AuthUser user, {
    int? percent,
  }) async {
    if (!user.isStudent || user.maDinhDanh.isEmpty || loadingRoom) return;
    final claiming = percent == null;
    bool canUpdate(CongViec t) =>
        !t.completed &&
        (claiming ? t.unassigned : t.assignedTo(user.maDinhDanh));
    final task = congViecList
        .where((t) => t.id == id && t.maDeTai == maDeTai)
        .firstOrNull;
    if (task == null ||
        !canUpdate(task) ||
        (percent != null &&
            (percent < 0 || percent > 100 || percent == task.tienDoPhanTram)) ||
        !_savingTasks.add(id)) {
      return;
    }
    final request = _roomRequest;
    await _runAction(() async {
      try {
        // Kiểm tra lại người phụ trách và tiến độ trước khi ghi từ một bảng đã mở lâu.
        final latest = await model.getCongViec(maDeTai);
        if (request != _roomRequest) return null;
        final current = latest
            .where((t) => t.id == id && t.maDeTai == maDeTai)
            .firstOrNull;
        if (current == null) {
          congViecList = congViecList.where((t) => t.id != id).toList();
          return 'Nhiệm vụ này đã được gỡ.';
        }
        var updated = current;
        String? message;
        if (!canUpdate(current)) {
          message = current.completed
              ? 'Nhiệm vụ đã hoàn thành và được khóa.'
              : 'Người phụ trách đã thay đổi. Bảng nhiệm vụ đã được cập nhật.';
        } else if (percent == null) {
          updated = await model.nhanNhiemVu(id, user.maDinhDanh, user.hoTen);
        } else {
          updated = await model.capNhatTienDo(
            id,
            percent,
            CongViec.statusForProgress(percent),
          );
        }
        if (request != _roomRequest) return null;
        congViecList = [
          for (final item in congViecList) item.id == id ? updated : item,
        ];
        return message;
      } finally {
        if (request == _roomRequest) _savingTasks.remove(id);
      }
    }, roomRequest: request);
  }

  Future<void> diChuyenCongViec(String maDeTai, int id, String cotMoi) async {
    final request = _roomRequest;
    await _runAction(
      () async {
        await model.diChuyenCongViec(id, cotMoi);
        final tasks = await model.getCongViec(maDeTai);
        if (request == _roomRequest) congViecList = tasks;
        return null;
      },
      notifyBefore: false,
      roomRequest: request,
    );
  }

  Future<bool> guiTinNhan(String maDeTai, String noiDung) async {
    if (noiDung.trim().isEmpty) return false;
    final request = _roomRequest;
    return _runAction(
      () async {
        final msg = await model.guiTinNhan(maDeTai, noiDung.trim());
        if (request == _roomRequest &&
            !chatMessages.any((m) => m.id == msg.id)) {
          chatMessages = [...chatMessages, msg];
        }
        return null;
      },
      notifyBefore: false,
      roomRequest: request,
    );
  }

  Future<void> danhDauDaDocChat(String maDeTai) => _runAction(
    () async {
      await model.danhDauDaDocChat(maDeTai);
      return 'Đã đánh dấu đã đọc tất cả tin nhắn';
    },
    notifyBefore: false,
    roomRequest: _roomRequest,
  );

  Future<Map<String, dynamic>?> tomTatChatAi(String maDeTai) async {
    final request = _roomRequest;
    error = null;
    successMsg = null;
    notifyListeners();
    try {
      final result = await model.tomTatChatAi(maDeTai);
      return request == _roomRequest ? result : null;
    } catch (e) {
      if (request != _roomRequest) return null;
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
