import 'package:flutter/foundation.dart';

import '../data/de_tai_model.dart';
import '../data/nghiep_vu_model.dart';
import '../models/de_tai.dart';
import '../models/hoat_dong.dart';

typedef GradingAssignment = ({DeTai topic, String gradeType, String council});

class LecturerEvaluationViewModel extends ChangeNotifier {
  final NghiepVuModel _model;
  final DeTaiModel _topics;
  String _lecturer = '';
  int _request = 0;

  List<HoiDong> councils = [];
  List<DiemPhieu> scores = [];
  Map<String, DeTai> topics = {};
  bool loading = false;
  String? error;

  LecturerEvaluationViewModel(this._model, this._topics);

  void setLecturer(String code) {
    if (_lecturer == code) return;
    _lecturer = code;
    _request++;
    councils = [];
    scores = [];
    topics = {};
    error = null;
    loading = false;
    if (code.isNotEmpty) {
      refresh();
    } else {
      notifyListeners();
    }
  }

  Future<void> refresh({bool includeScores = false}) async {
    if (_lecturer.isEmpty) return;
    final request = ++_request;
    loading = true;
    error = null;
    notifyListeners();
    try {
      final all = await _model.getHoiDongList();
      if (request != _request) return;
      councils = all.where((c) => c.hasLecturer(_lecturer)).toList();
      if (!includeScores) return;

      final history = await _model.getDiemCuaToi();
      if (request != _request) return;
      scores = history.where((s) => s.maGv == _lecturer).toList();
      final codes = {
        for (final score in scores) score.maDeTai,
        for (final council in councils)
          for (final item in council.deTai) '${item['maDeTai'] ?? ''}',
      }..remove('');
      final list = await _topics.getDeTaiDanhGia(codes);
      if (request != _request) return;
      topics = {for (final topic in list) topic.maDeTai: topic};
    } catch (e) {
      if (request == _request) error = e.toString();
    } finally {
      if (request == _request) {
        loading = false;
        notifyListeners();
      }
    }
  }

  // Chỉ giới hạn bản xem hội đồng. Chấm điểm và tra cứu vẫn dùng đủ phân công.
  ({
    List<String> cycles,
    String selected,
    Map<HoiDong, List<Map<String, dynamic>>> byCouncil,
    int total,
  })
  councilOverview(String? selectedCycle) {
    final ordered = [...councils]
      ..sort((a, b) {
        final date = b.ngayHop.compareTo(a.ngayHop);
        return date != 0 ? date : a.maHoiDong.compareTo(b.maHoiDong);
      });
    final cycles = ordered.map((c) => c.cycleCode).toSet().toList();
    final selected = cycles.contains(selectedCycle)
        ? selectedCycle!
        : cycles.firstOrNull ?? '';
    final seen = <String>{};
    final byCouncil = <HoiDong, List<Map<String, dynamic>>>{};
    for (final council in ordered) {
      if (council.cycleCode != selected) continue;
      final visible = byCouncil[council] = [];
      final topics = [...council.deTai]
        ..sort(
          (a, b) =>
              CouncilWorkload.topicCode(a)
                  .compareTo(CouncilWorkload.topicCode(b)),
        );
      for (final topic in topics) {
        final code = CouncilWorkload.topicCode(topic);
        if (code.isNotEmpty &&
            seen.add(code) &&
            seen.length <= CouncilWorkload.maxTopics) {
          visible.add(topic);
        }
      }
    }
    return (
      cycles: cycles,
      selected: selected,
      byCouncil: byCouncil,
      total: seen.length,
    );
  }

  List<GradingAssignment> get pending {
    // Một đề tài có hai vòng chấm độc lập, kể cả khi cùng giảng viên chấm.
    final seen = {for (final s in scores) (s.maDeTai, s.loaiDiem)};
    final result = <GradingAssignment>[];
    for (final council in councils) {
      for (final item in council.deTai) {
        final topic = topics[item['maDeTai']];
        if (topic == null || topic.maGvhd == _lecturer) continue;
        final type = switch ((council.loaiHoiDong, topic.trangThai)) {
          ('DE_CUONG', 'CHO_DUYET') => 'DE_CUONG',
          (
            'BAO_VE_CHINH_THUC',
            'DA_DUYET' || 'DANG_THUC_HIEN' || 'CHO_NGHIEM_THU',
          ) =>
            'BAO_VE',
          _ => null,
        };
        if (type == null || !seen.add((topic.maDeTai, type))) continue;
        result.add((topic: topic, gradeType: type, council: council.maHoiDong));
      }
    }
    return result;
  }

  Future<void> submit(
    GradingAssignment item,
    double score,
    String comment,
  ) async {
    final request = _request;
    final saved = await _model.nhapDiem(
      maDeTai: item.topic.maDeTai,
      loaiDiem: item.gradeType,
      diemSo: score,
      nhanXet: comment,
    );
    if (request != _request || saved.maGv != _lecturer) return;
    scores = [saved, ...scores];
    notifyListeners();
  }

  @override
  void dispose() {
    _request++;
    super.dispose();
  }
}
