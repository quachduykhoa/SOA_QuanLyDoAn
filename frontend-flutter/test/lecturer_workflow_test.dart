import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:qnu_nckh_flutter/data/api_client.dart';
import 'package:qnu_nckh_flutter/data/auth_model.dart';
import 'package:qnu_nckh_flutter/data/de_tai_model.dart';
import 'package:qnu_nckh_flutter/data/nghiep_vu_model.dart';
import 'package:qnu_nckh_flutter/main.dart';
import 'package:qnu_nckh_flutter/models/auth_user.dart';
import 'package:qnu_nckh_flutter/models/hoat_dong.dart';
import 'package:qnu_nckh_flutter/viewmodels/auth_view_model.dart';
import 'package:qnu_nckh_flutter/viewmodels/de_tai_view_model.dart';
import 'package:qnu_nckh_flutter/viewmodels/nghiep_vu_view_model.dart';
import 'package:qnu_nckh_flutter/views/auth/login_view.dart';
import 'package:qnu_nckh_flutter/views/cong_viec/cong_viec_view.dart';
import 'package:qnu_nckh_flutter/views/cong_viec/task_progress_card.dart';
import 'package:qnu_nckh_flutter/views/layout/qnu_theme.dart';
import 'package:qnu_nckh_flutter/views/widgets/common_widgets.dart';

const _lecturer = AuthUser(
  token: 'test',
  tenDangNhap: 'giangvien',
  hoTen: 'Trần Văn An',
  vaiTro: 'GIANG_VIEN',
  maDinhDanh: 'GV01',
);

const _student = AuthUser(
  token: 'test',
  tenDangNhap: 'sv',
  hoTen: 'Hà',
  vaiTro: 'SINH_VIEN',
  maDinhDanh: 'SV01',
);

Map<String, dynamic> _topic(String code, String name, String status) => {
  'maDeTai': code,
  'tenDeTai': name,
  'trangThai': status,
  'maGvhd': 'GV02',
};

class _Api extends ApiClient {
  bool member = true;
  final extraCouncils = <Map<String, dynamic>>[];
  Completer<void>? delayedRoom;
  Completer<void>? delayedSend;
  final calls = <String>[];
  final tasks = <Map<String, dynamic>>[];
  final updates = <Map<String, dynamic>>[];
  int progress = 60;
  String? assignedId = 'SV01';
  String? assignedName = 'Nguyễn Thị Hà';
  Completer<void>? delayedClaim;
  bool failClaim = false;
  bool failProgress = false;
  bool failDeadline = false;
  bool failDefense = false;
  final taskRequests = <String>[];

  Map<String, dynamic> _task(String code) => {
    'id': 1,
    'maDeTai': code,
    'tieuDe': 'Tổng hợp dữ liệu $code',
    'maSvPhuTrach': assignedId,
    'tenSvPhuTrach': assignedName,
    'hanHoanThanh': '2026-12-04',
    'tienDoPhanTram': progress,
    'cotTrangThai': progress == 100 ? 'HOAN_THANH' : 'DANG_LAM',
  };
  final history = <Map<String, dynamic>>[
    {'maDeTai': 'DT01', 'maGv': 'GV01', 'loaiDiem': 'DE_CUONG', 'diemSo': 0},
    {'maDeTai': 'DT02', 'maGv': 'GV02', 'loaiDiem': 'DE_CUONG', 'diemSo': 9},
    {'maDeTai': 'DT03', 'maGv': 'GV01', 'loaiDiem': 'DE_CUONG', 'diemSo': 8},
    {'maDeTai': 'DT04', 'maGv': 'GV01', 'loaiDiem': 'BAO_VE', 'diemSo': 7},
  ];

  @override
  Future<dynamic> get(String path, {Map<String, String>? query}) async {
    calls.add(path);
    switch (path) {
      case '/hoi-dong':
        return [
          ...extraCouncils,
          for (final (id, type, codes) in [
            ('HD01', 'DE_CUONG', ['DT01', 'DT02']),
            ('HD02', 'BAO_VE_CHINH_THUC', ['DT03', 'DT05']),
            ('HD03', 'DE_CUONG', ['DT06']),
          ])
            {
              'maHoiDong': id,
              'tenHoiDong': 'Hội đồng $id',
              'ngayHop': '2026-01-01',
              'maDot': 'DOT01',
              'loaiHoiDong': type,
              'thanhVienList': [
                {
                  'maGv': member && id != 'HD03' ? 'GV01' : 'GV02',
                  'vaiTro': 'UY_VIEN',
                },
              ],
              'deTaiList': [
                for (final code in codes) {'maDeTai': code},
              ],
            },
        ];
      case '/diem/cua-toi':
        return history;
      case '/diem/trung-binh/A':
      case '/diem/trung-binh/B':
        if (failDefense) throw Exception('Không tải được điểm bảo vệ');
        final code = path.split('/').last;
        final scores = history.where(
          (s) => s['maDeTai'] == code && s['loaiDiem'] == query?['loaiDiem'],
        );
        return {
          'maDeTai': code,
          'soLuongGiangVienCham': scores.length,
          'diemTrungBinh': scores.isEmpty ? 0 : scores.first['diemSo'],
        };
      case '/detai':
        return [
          _topic('DT01', 'Nhận diện ảnh', 'CHO_DUYET'),
          _topic('DT02', 'Bản đồ trường học', 'CHO_DUYET'),
          _topic('DT03', 'Du lịch Bình Định', 'DANG_THUC_HIEN'),
          _topic('DT04', 'Khảo sát vùng ven biển', 'DA_NGHIEM_THU'),
          _topic('DT05', 'Đề tài đã hủy', 'DA_HUY'),
          _topic('DT06', 'Đề tài hội đồng khác', 'CHO_DUYET'),
        ];
      case '/detai/cua-toi':
        return [
          {..._topic('B', 'Vườn thực nghiệm', 'DA_DUYET'), 'maDot': 'DOT02'},
          {
            ..._topic('A', 'Dự báo thời tiết', 'DANG_THUC_HIEN'),
            'maDot': 'DOT01',
          },
        ];
      case '/dot-nckh':
        if (failDeadline) throw Exception('Mất kết nối');
        return [
          {'maDot': 'DOT02', 'hanNopBaoCao': '2027-03-31'},
          {'maDot': 'DOT01', 'hanNopBaoCao': '2027-01-05'},
        ];
      case '/cong-viec':
        final code = query!['maDeTai']!;
        taskRequests.add(code);
        return [_task(code), ...tasks.where((t) => t['maDeTai'] == code)];
      case '/chat/A/tin-nhan':
      case '/chat/B/tin-nhan':
        if (path.contains('/A/')) await delayedRoom?.future;
        final code = path.split('/')[2];
        return {
          'messages': [
            {
              'id': 1,
              'maNguoiGui': 'SV01',
              'tenNguoiGui': 'Nguyễn Thị Hà',
              'noiDung': 'Báo cáo của nhóm $code',
              'thoiGian': '2026-10-20T10:25:30',
            },
            {
              'id': 2,
              'maNguoiGui': 'GV01',
              'tenNguoiGui': _lecturer.hoTen,
              'noiDung': 'Thầy đã nhận bản báo cáo $code',
              'thoiGian': '2026-10-20T10:30:05',
            },
          ],
        };
      case '/detai/tim-kiem':
        return {'content': []};
      case '/tai-lieu/bieu-mau':
        return [];
      default:
        throw StateError('Unexpected GET $path');
    }
  }

  @override
  Future<dynamic> put(String path, [Object? body]) async {
    if (path != '/cong-viec/1') throw StateError('Unexpected PUT $path');
    final data = body as Map<String, dynamic>;
    updates.add(data);
    if (data.containsKey('maSvPhuTrach')) {
      await delayedClaim?.future;
      if (failClaim) throw Exception('Không thể nhận nhiệm vụ');
      assignedId = data['maSvPhuTrach'] as String;
      assignedName = data['tenSvPhuTrach'] as String;
      return _task('A');
    }
    if (failProgress) throw Exception('Không lưu được tiến độ');
    progress = data['tienDoPhanTram'] as int;
    return {..._task('A'), ...data};
  }

  @override
  Future<dynamic> post(String path, [Object? body]) async {
    calls.add(path);
    if (path == '/chat/ws-ticket') return {'ticket': ''};
    final data = body as Map<String, dynamic>;
    if (path == '/diem') {
      final score = {...data, 'maGv': 'GV01'};
      history.add(score);
      return score;
    }
    if (path == '/cong-viec') {
      tasks.add({...data, 'id': tasks.length + 2});
      return data;
    }
    if (path.endsWith('/tin-nhan')) {
      await delayedSend?.future;
      return {...data, 'id': 3, 'maNguoiGui': 'GV01'};
    }
    throw StateError('Unexpected POST $path');
  }
}

Future<void> _mount(
  WidgetTester tester,
  _Api api, {
  double width = 1360,
  AuthUser user = _lecturer,
  bool board = false,
}) async {
  tester.view.devicePixelRatio = 1;
  tester.view.physicalSize = Size(width, 960);
  addTearDown(tester.view.reset);
  final vm = NghiepVuViewModel(NghiepVuModel(api));
  final topics = DeTaiViewModel(DeTaiModel(api));
  final auth = AuthViewModel(AuthModel(api))..currentUser = user;
  await tester.pumpWidget(
    board
        ? MaterialApp(
            theme: qnuTheme(),
            home: Scaffold(
              body: SingleChildScrollView(
                child: CongViecChatView(
                  viewModel: vm,
                  deTaiViewModel: topics,
                  user: user,
                ),
              ),
            ),
          )
        : QnuNckhApp(
            authViewModel: auth,
            deTaiViewModel: topics,
            nghiepVuViewModel: vm,
          ),
  );
  await tester.pumpAndSettle();
}

Future<void> _tap(WidgetTester tester, String text) async {
  expect(find.text(text), findsWidgets);
  await tester.tap(find.text(text).last);
  await tester.pumpAndSettle();
}

void main() {
  testWidgets(
    'Desktop login has no registration form and still supports validation and 2FA',
    (tester) async {
      tester.view.devicePixelRatio = 1;
      tester.view.physicalSize = const Size(1360, 900);
      addTearDown(tester.view.reset);
      final auth = AuthViewModel(AuthModel(_Api()));
      await tester.pumpWidget(
        MaterialApp(
          theme: qnuTheme(),
          home: Scaffold(
            body: LoginView(authViewModel: auth, onSuccess: () {}),
          ),
        ),
      );
      await tester.pumpAndSettle();
      expect(find.byType(TabBar), findsNothing);
      expect(find.byType(TabBarView), findsNothing);
      expect(find.text('Đăng ký SV', skipOffstage: false), findsNothing);
      expect(
        find.text('ĐĂNG KÝ TÀI KHOẢN SINH VIÊN', skipOffstage: false),
        findsNothing,
      );
      expect(find.byType(TextFormField), findsNWidgets(2));
      expect(find.text('Quên mật khẩu?'), findsOneWidget);
      await _tap(tester, 'ĐĂNG NHẬP');
      expect(find.text('Vui lòng nhập tên đăng nhập'), findsOneWidget);
      expect(find.text('Vui lòng nhập mật khẩu'), findsOneWidget);
      auth.pendingMfaToken = 'test';
      await tester.pumpWidget(
        MaterialApp(
          theme: qnuTheme(),
          home: Scaffold(
            body: LoginView(authViewModel: auth, onSuccess: () {}),
          ),
        ),
      );
      await tester.pumpAndSettle();
      expect(find.text('XÁC NHẬN MÃ 2FA'), findsOneWidget);
      await _tap(tester, '← Quay lại đăng nhập');
      expect(find.text('ĐĂNG NHẬP'), findsOneWidget);
      expect(find.byType(TabBar), findsNothing);
    },
  );

  test('Topic limit counts distinct codes per lecturer and cycle', () {
    HoiDong council(String cycle, String gv, List<String> topics) =>
        HoiDong.fromJson({
          'maDot': cycle,
          'thanhVienList': [
            {'maGv': gv},
          ],
          'deTaiList': [
            for (final code in topics) {'maDeTai': code},
          ],
        });
    final councils = [
      council('DOT01', 'GV01', ['DT01', 'DT02']),
      council('DOT01', 'GV01', ['DT02', 'DT03']),
      council('DOT01', 'GV02', ['DT05', 'DT06', 'DT07', 'DT08']),
      council('DOT02', 'GV01', ['DT09']),
    ];
    final load = CouncilWorkload(councils, 'DOT01');
    expect(load.canAssign('GV01', ['DT03', 'DT04']), isTrue);
    expect(load.canAssign('GV01', ['DT04', 'DT05']), isFalse);
    expect(load.canAssign('GV02', ['DT06']), isTrue);
    expect(load.canAssign('GV02', ['DT09']), isFalse);
    expect(
      CouncilWorkload(councils, 'DOT02').canAssign('GV02', ['DT09']),
      isTrue,
    );
  });

  testWidgets(
    'Lecturer sees only assigned councils and no statistics or council management',
    (tester) async {
      final api = _Api();
      await _mount(tester, api);
      expect(find.text('THỐNG KÊ'), findsNothing);
      expect(find.text('Báo cáo thống kê KHCN'), findsNothing);
      expect(find.text('TỔNG SỐ ĐỀ TÀI'), findsNothing);
      expect(api.calls.where((p) => p.startsWith('/thong-ke')), isEmpty);
      expect(find.text('HỘI ĐỒNG & ĐIỂM'), findsNothing);
      await _tap(tester, 'HỘI ĐỒNG');
      expect(find.text('Hội đồng HD01'), findsOneWidget);
      for (final code in ['DT01', 'DT02', 'DT03', 'DT05']) {
        expect(find.text(code), findsOneWidget);
      }
      expect(find.text('Hội đồng HD03'), findsNothing);
      expect(find.text('Quản lý Hội đồng'), findsNothing);
      expect(find.byType(SearchInput), findsNothing);
      expect(find.text('Thêm GV'), findsNothing);
    },
  );

  testWidgets(
    'Council overview shows four distinct codes per cycle across memberships',
    (tester) async {
      final api = _Api();
      api.extraCouncils.addAll([
        for (final (id, date, codes) in [
          ('HD04', '2025-05-01', ['DT04', 'DT07']),
          ('HD05', '2026-05-01', ['DT01', 'DT08']),
          ('HD06', '2024-05-01', ['DT09']),
        ])
          {
            'maHoiDong': id,
            'tenHoiDong': 'Hội đồng $id',
            'ngayHop': date,
            'maDot': id == 'HD06' ? 'DOT02' : 'DOT01',
            'loaiHoiDong': 'BAO_VE_CHINH_THUC',
            'thanhVienList': [
              {'maGv': 'GV01'},
            ],
            'deTaiList': [
              for (final code in codes) {'maDeTai': code},
            ],
          },
      ]);
      await _mount(tester, api);
      await _tap(tester, 'HỘI ĐỒNG');
      for (final code in ['DT01', 'DT08', 'DT02', 'DT03']) {
        expect(find.text(code), findsOneWidget);
      }
      for (final code in ['DT04', 'DT05', 'DT06', 'DT07']) {
        expect(find.text(code), findsNothing);
      }
      expect(find.text('Hội đồng HD04'), findsOneWidget);
      expect(find.textContaining('4 trong 7 mã đề tài'), findsOneWidget);
      expect(find.text('DT09'), findsNothing);
      await _tap(tester, 'Đợt DOT01');
      await _tap(tester, 'Đợt DOT02');
      expect(find.text('DT09'), findsOneWidget);
      expect(find.text('DT01'), findsNothing);
      expect(find.text('1/4 mã đề tài'), findsOneWidget);
      await _tap(tester, 'ĐIỂM');
      await _tap(tester, 'Tra cứu');
      expect(find.textContaining('DT04'), findsOneWidget);
    },
  );

  testWidgets('History remains available without current membership', (
    tester,
  ) async {
    await _mount(tester, _Api()..member = false);
    expect(find.text('HỘI ĐỒNG'), findsNothing);
    await _tap(tester, 'ĐIỂM');
    expect(find.text('Nhập điểm'), findsNothing);
    await _tap(tester, 'Tra cứu');
    expect(find.text('7.0 / 10'), findsOneWidget);
    expect(find.text('0.0 / 10'), findsOneWidget);
    expect(find.text('9.0 / 10'), findsNothing);
  });

  testWidgets(
    'Pending is per lecturer and stage, saving moves the grade to filterable history',
    (tester) async {
      final api = _Api();
      await _mount(tester, api);
      await _tap(tester, 'ĐIỂM');
      expect(find.text('Nhập điểm'), findsNWidgets(2));
      expect(find.textContaining('DT01'), findsNothing);
      expect(find.textContaining('DT02'), findsOneWidget);
      expect(find.textContaining('DT03'), findsOneWidget);
      expect(find.textContaining('DT05'), findsNothing);
      expect(find.textContaining('DT06'), findsNothing);
      await _tap(tester, 'Nhập điểm');
      await tester.enterText(find.byType(TextField).first, 'NaN');
      await _tap(tester, 'Lưu điểm');
      expect(find.text('Nhập điểm từ 0 đến 10.'), findsOneWidget);
      await tester.enterText(find.byType(TextField).first, '8,5');
      await tester.enterText(find.byType(TextField).last, 'Đạt yêu cầu');
      await _tap(tester, 'Lưu điểm');
      expect(api.history.last['loaiDiem'], 'BAO_VE');
      expect(find.textContaining('DT03 —'), findsNothing);
      expect(find.text('Nhập điểm'), findsOneWidget);
      await _tap(tester, 'Tra cứu');
      expect(find.text('8.5 / 10'), findsOneWidget);
      expect(find.text('Đạt yêu cầu'), findsOneWidget);
      await _tap(tester, 'Tất cả đề tài đã chấm');
      await _tap(tester, 'DT01 — Nhận diện ảnh');
      expect(find.text('0.0 / 10'), findsOneWidget);
      expect(find.text('8.5 / 10'), findsNothing);
    },
  );

  for (final user in [_student, _lecturer]) {
    testWidgets(
      'Desktop hides defense scores including zero, but keeps proposal grades for ${user.vaiTro}',
      (tester) async {
        final api = _Api();
        api.history.addAll([
          {'maDeTai': 'A', 'maGv': 'GV02', 'loaiDiem': 'BAO_VE', 'diemSo': 0},
          {'maDeTai': 'B', 'maGv': 'GV02', 'loaiDiem': 'DE_CUONG', 'diemSo': 9},
        ]);
        await _mount(tester, api, user: user, board: true);
        expect(find.text('Dự báo thời tiết'), findsNothing);
        expect(find.text('Tổng hợp dữ liệu B'), findsOneWidget);
        expect(api.taskRequests, ['B']);
        expect(api.calls, isNot(contains('/chat/A/tin-nhan')));
        await _tap(tester, 'Chat nhóm đề tài');
        expect(find.text('Dự báo thời tiết'), findsNothing);
        expect(find.text('Báo cáo của nhóm B'), findsOneWidget);
      },
    );
  }

  testWidgets(
    'Refreshing the board or chat drops graded rooms without moving drafts to a different group',
    (tester) async {
      final api = _Api();
      await _mount(tester, api, board: true);
      await _tap(tester, 'Vườn thực nghiệm');
      api.history.add({'maDeTai': 'B', 'loaiDiem': 'BAO_VE', 'diemSo': 8});
      await tester.tap(find.byTooltip('Tải lại nhiệm vụ'));
      await tester.pumpAndSettle();
      expect(find.text('Vườn thực nghiệm'), findsNothing);
      expect(find.text('Tổng hợp dữ liệu A'), findsOneWidget);
      await _tap(tester, 'Chat nhóm đề tài');
      await tester.enterText(find.byType(TextField).last, 'Nháp A');
      api.history.add({'maDeTai': 'A', 'loaiDiem': 'BAO_VE', 'diemSo': 7});
      await tester.tap(find.byTooltip('Tải lại tin nhắn'));
      await tester.pumpAndSettle();
      expect(
        find.textContaining('Không có đề tài cần theo dõi'),
        findsOneWidget,
      );
      expect(find.text('Báo cáo của nhóm A'), findsNothing);
      expect(find.text('Thêm việc'), findsNothing);
      expect(api.taskRequests, ['A', 'B', 'A']);
      api.history.removeWhere((s) => s['maDeTai'] == 'B');
      await _tap(tester, 'Tải lại đề tài');
      expect(find.text('Nháp A'), findsNothing);
      expect(find.text('Vườn thực nghiệm'), findsOneWidget);
    },
  );

  testWidgets('Unavailable defense scores show retry before opening a room', (
    tester,
  ) async {
    final api = _Api()..failDefense = true;
    await _mount(tester, api, user: _student, board: true);
    expect(api.taskRequests, isEmpty);
    expect(find.text('Thử lại'), findsOneWidget);
    api.failDefense = false;
    await _tap(tester, 'Thử lại');
    expect(find.text('Tổng hợp dữ liệu A'), findsOneWidget);
  });

  testWidgets(
    'Lecturer can select a topic, view progress and add a task without editing status',
    (tester) async {
      final api = _Api();
      await _mount(tester, api, board: true);
      expect(find.byType(QnuSearchDropdown), findsNothing);
      expect(find.byType(DropdownButton<String>), findsNothing);
      expect(tester.widget<Slider>(find.byType(Slider)).onChanged, isNull);
      expect(find.text('Đang làm'), findsOneWidget);
      expect(find.text('60%'), findsOneWidget);
      expect(find.text('Hạn nộp báo cáo 05/01/2027'), findsOneWidget);
      expect(find.text('Hạn nhiệm vụ 04/12/2026'), findsOneWidget);
      expect(find.byType(TextField), findsNothing);
      await _tap(tester, 'Vườn thực nghiệm');
      expect(find.text('Hạn nộp báo cáo 31/03/2027'), findsOneWidget);
      await _tap(tester, 'Thêm việc');
      expect(find.byType(AlertDialog), findsOneWidget);
      await _tap(tester, 'Lưu nhiệm vụ');
      expect(find.text('Vui lòng nhập tên nhiệm vụ.'), findsOneWidget);
      await tester.enterText(find.byType(TextField).first, 'Lập kế hoạch');
      await tester.enterText(
        find.byType(TextField).last,
        'Thống nhất lịch họp',
      );
      await _tap(tester, 'Lưu nhiệm vụ');
      expect(find.byType(AlertDialog), findsNothing);
      expect(api.tasks.single['maDeTai'], 'B');
      expect(api.tasks.single['moTa'], 'Thống nhất lịch họp');
      expect(api.tasks.single['cotTrangThai'], 'CAN_LAM');
      expect(find.text('Lập kế hoạch'), findsOneWidget);
    },
  );

  testWidgets(
    'Chat places own messages on the right and switches the task and message context',
    (tester) async {
      final api = _Api();
      await _mount(tester, api, board: true);
      await _tap(tester, 'Chat nhóm đề tài');
      final mine = find.text('Thầy đã nhận bản báo cáo A');
      final other = find.text('Báo cáo của nhóm A');
      expect(
        tester.getCenter(mine).dx,
        greaterThan(tester.getCenter(other).dx),
      );
      expect(
        tester.getCenter(other).dx,
        greaterThan(tester.getCenter(find.text('Nhóm đề tài')).dx),
      );
      for (final (message, color) in [
        (mine, const Color(0xFF8CC8FF)),
        (other, Colors.white),
      ]) {
        final bubble = tester.widget<Container>(
          find.ancestor(of: message, matching: find.byType(Container)).first,
        );
        expect((bubble.decoration as BoxDecoration).color, color);
        expect(tester.widget<EditableText>(message).style.color, Colors.black);
      }
      await _tap(tester, 'Vườn thực nghiệm');
      expect(mine, findsNothing);
      expect(find.text('Báo cáo của nhóm B'), findsOneWidget);
      await tester.enterText(find.byType(TextField).last, 'Cảm ơn nhóm');
      await tester.tap(find.byTooltip('Gửi'));
      await tester.pumpAndSettle();
      expect(find.text('Cảm ơn nhóm'), findsOneWidget);
      expect(api.calls.last, '/chat/B/tin-nhan');
      await _tap(tester, 'Bảng công việc');
      expect(find.text('Tổng hợp dữ liệu B'), findsOneWidget);
    },
  );

  testWidgets('Compact layout lets lecturers switch rooms', (tester) async {
    await _mount(tester, _Api(), width: 370, board: true);
    expect(find.text('Đang làm'), findsOneWidget);
    await _tap(tester, 'Chat nhóm đề tài');
    await tester.tap(find.byTooltip('Nhóm đề tài'));
    await tester.pumpAndSettle();
    await _tap(tester, 'Vườn thực nghiệm');
    expect(find.text('Báo cáo của nhóm B'), findsOneWidget);
  });

  for (final role in ['QUAN_LY', 'ADMIN']) {
    testWidgets('Desktop hides progress and chat for $role', (tester) async {
      final user = AuthUser(
        token: 'test',
        tenDangNhap: 'test',
        hoTen: 'Test',
        vaiTro: role,
        maDinhDanh: 'QL01',
      );
      await _mount(tester, _Api(), user: user);
      expect(find.text('TIẾN ĐỘ & CHAT'), findsNothing);
      expect(find.text('NHÀ KHOA HỌC & SV'), findsOneWidget);
    });
  }

  testWidgets('Student saves exact progress and cannot drag a completed card', (
    tester,
  ) async {
    final api = _Api();
    await _mount(tester, api, user: _student, board: true, width: 1024);
    final slider = find.byType(Slider);
    expect(tester.widget<Slider>(slider).onChanged, isNotNull);
    await tester.tap(slider);
    await tester.pumpAndSettle();
    expect(api.updates.single, {
      'tienDoPhanTram': 50,
      'cotTrangThai': 'DANG_LAM',
    });
    expect(find.text('50%'), findsOneWidget);
    await tester.sendKeyEvent(LogicalKeyboardKey.arrowRight);
    await tester.pumpAndSettle();
    expect(find.text('51%'), findsOneWidget);
    final drag = await tester.startGesture(tester.getCenter(slider));
    await drag.moveBy(const Offset(700, 0));
    await tester.pump();
    expect(api.updates, hasLength(2));
    await drag.up();
    await tester.pumpAndSettle();
    expect(api.updates.last, {
      'tienDoPhanTram': 100,
      'cotTrangThai': 'HOAN_THANH',
    });
    expect(find.text('100%'), findsOneWidget);
    expect(find.byIcon(Icons.lock_outline), findsOneWidget);
    expect(tester.widget<Slider>(slider).onChanged, isNull);
    final faded = find.descendant(
      of: find.byType(TaskProgressCard),
      matching: find.byType(AnimatedOpacity),
    );
    expect(tester.widget<AnimatedOpacity>(faded.first).opacity, lessThan(1));
    await tester.tap(slider, warnIfMissed: false);
    await tester.pumpAndSettle();
    expect(api.updates, hasLength(3));
    await tester.tap(find.byTooltip('Tải lại nhiệm vụ'));
    await tester.pumpAndSettle();
    expect(tester.widget<Slider>(slider).onChanged, isNull);
  });

  testWidgets(
    'A student claims an open task once, keeps its progress and owns it after reload',
    (tester) async {
      final api = _Api()
        ..assignedId = null
        ..assignedName = null
        ..delayedClaim = Completer<void>();
      await _mount(tester, api, user: _student, board: true, width: 960);
      final slider = find.byType(Slider);
      expect(tester.widget<Slider>(slider).onChanged, isNull);
      await tester.tap(find.text('Nhận nhiệm vụ'));
      await tester.pump();
      expect(find.text('Đang nhận…'), findsOneWidget);
      await tester.tap(find.text('Đang nhận…'));
      api.delayedClaim!.complete();
      await tester.pumpAndSettle();
      expect(api.updates.single, {
        'maSvPhuTrach': 'SV01',
        'tenSvPhuTrach': 'Hà',
      });
      expect(find.text('Hà (Bạn)'), findsOneWidget);
      expect(find.text('60%'), findsOneWidget);
      expect(find.text('Nhận nhiệm vụ'), findsNothing);
      await tester.tap(find.byTooltip('Tải lại nhiệm vụ'));
      await tester.pumpAndSettle();
      expect(tester.widget<Slider>(slider).onChanged, isNotNull);
      await tester.tap(slider);
      await tester.pumpAndSettle();
      expect(api.progress, 50);
    },
  );

  testWidgets(
    'Failed claim can retry but a task taken by another student cannot be reassigned',
    (tester) async {
      final api = _Api()
        ..assignedId = null
        ..assignedName = null
        ..failClaim = true;
      await _mount(tester, api, user: _student, board: true);
      await _tap(tester, 'Nhận nhiệm vụ');
      expect(find.textContaining('Không thể nhận nhiệm vụ'), findsOneWidget);
      api.failClaim = false;
      api.assignedId = 'SV02';
      api.assignedName = 'Trần Minh';
      await _tap(tester, 'Nhận nhiệm vụ');
      expect(api.updates, hasLength(1));
      expect(find.text('Trần Minh'), findsOneWidget);
      expect(find.text('Nhận nhiệm vụ'), findsNothing);
      expect(tester.widget<Slider>(find.byType(Slider)).onChanged, isNull);
    },
  );

  testWidgets(
    'Completed tasks cannot be claimed and lecturers cannot claim any task',
    (tester) async {
      final api = _Api()
        ..assignedId = null
        ..assignedName = null
        ..progress = 100;
      await _mount(tester, api, user: _student, board: true);
      expect(find.text('Nhận nhiệm vụ'), findsNothing);
      expect(tester.widget<Slider>(find.byType(Slider)).onChanged, isNull);
      await tester.pumpWidget(const SizedBox.shrink());
      api.progress = 0;
      await _mount(tester, api, board: true);
      expect(find.text('Chưa phân công'), findsOneWidget);
      expect(find.text('Nhận nhiệm vụ'), findsNothing);
      expect(api.updates, isEmpty);
    },
  );

  testWidgets(
    'Failed saves roll back and a teammate finishing a task prevents stale edits',
    (tester) async {
      final api = _Api()..failProgress = true;
      await _mount(tester, api, user: _student, board: true);
      await tester.tap(find.byType(Slider));
      await tester.pumpAndSettle();
      expect(find.text('60%'), findsOneWidget);
      expect(find.textContaining('Không lưu được tiến độ'), findsOneWidget);
      api.failProgress = false;
      api.progress = 100;
      await tester.tap(find.byType(Slider));
      await tester.pumpAndSettle();
      expect(api.updates, hasLength(1));
      expect(find.text('100%'), findsOneWidget);
      expect(tester.widget<Slider>(find.byType(Slider)).onChanged, isNull);
    },
  );

  testWidgets('Missing deadlines do not block tasks and can be reloaded', (
    tester,
  ) async {
    final api = _Api()..failDeadline = true;
    await _mount(tester, api, board: true);
    expect(find.text('Không tải được hạn nộp báo cáo.'), findsOneWidget);
    expect(find.text('Tổng hợp dữ liệu A'), findsOneWidget);
    api.failDeadline = false;
    await tester.tap(find.byTooltip('Tải lại nhiệm vụ'));
    await tester.pumpAndSettle();
    expect(find.text('Hạn nộp báo cáo 05/01/2027'), findsOneWidget);
  });

  testWidgets('Task cards scroll independently of deadline and topic list', (
    tester,
  ) async {
    final api = _Api();
    for (var i = 2; i <= 24; i++) {
      api.tasks.add({'id': i, 'maDeTai': 'A', 'tieuDe': 'Nhiệm vụ $i'});
    }
    await _mount(tester, api, board: true, width: 960);
    final date = find.text('Hạn nộp báo cáo 05/01/2027');
    final datePosition = tester.getTopLeft(date);
    final groupsPosition = tester.getTopLeft(find.text('Nhóm đề tài'));
    final taskList = find.byKey(const ValueKey('A'));
    await tester.drag(taskList, const Offset(0, -920));
    await tester.pumpAndSettle();
    expect(tester.getTopLeft(date), datePosition);
    expect(tester.getTopLeft(find.text('Nhóm đề tài')), groupsPosition);
    expect(find.text('Tổng hợp dữ liệu A').hitTestable(), findsNothing);
    expect(find.byType(TaskProgressCard).hitTestable(), findsWidgets);
  });

  testWidgets('Compact student layout retains the original controls', (
    tester,
  ) async {
    await _mount(tester, _Api(), user: _student, board: true, width: 768);
    expect(find.byType(QnuSearchDropdown), findsOneWidget);
    expect(find.byType(Slider), findsNothing);
    expect(
      tester
          .widget<DropdownButton<String>>(find.byType(DropdownButton<String>))
          .onChanged,
      isNotNull,
    );
  });

  test('A late history or send response cannot replace messages in the newly selected group', () async {
    final api = _Api()..delayedRoom = Completer<void>();
    final vm = NghiepVuViewModel(NghiepVuModel(api));
    final first = vm.loadCongViecVaChat('A');
    await vm.loadCongViecVaChat('B');
    api.delayedRoom!.complete();
    await first;
    expect(vm.chatMessages.first.noiDung, endsWith('B'));
    expect(vm.congViecList.single.maDeTai, 'B');
    api.delayedSend = Completer<void>();
    final sending = vm.guiTinNhan('B', 'Bản nháp nhóm B');
    await vm.loadCongViecVaChat('A');
    api.delayedSend!.complete();
    await sending;
    expect(vm.chatMessages, hasLength(2));
    expect(vm.chatMessages.last.noiDung, endsWith('A'));
  });
}
