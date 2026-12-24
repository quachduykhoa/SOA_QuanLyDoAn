import 'package:flutter_test/flutter_test.dart';
import 'package:qnu_nckh_flutter/data/api_client.dart';
import 'package:qnu_nckh_flutter/data/de_tai_model.dart';
import 'package:qnu_nckh_flutter/models/de_tai.dart';
import 'package:qnu_nckh_flutter/viewmodels/de_tai_view_model.dart';

class _FakeDeTaiModel extends DeTaiModel {
  _FakeDeTaiModel() : super(ApiClient());

  @override
  Future<({List<DeTai> items, int totalElements, int totalPages})>
  timKiemDeTai({
    String q = '',
    String trangThai = '',
    String maKhoa = '',
    int page = 0,
    int size = 20,
  }) async {
    return (
      items: const [
        DeTai(
          maDeTai: 'DT01',
          tenDeTai: 'Hệ thống quản lý NCKH QNU',
          moTa: 'Mô tả mẫu',
          linhVuc: 'CNTT',
          maKhoa: 'CNTT',
          loaiDeTai: 'SINH_VIEN',
          kinhPhiDuKien: 15000000,
          maGvhd: 'GV001',
          tenGvhd: 'TS. Nguyễn Văn Hùng',
          soLuongHienTai: 2,
          soLuongToiDa: 5,
          trangThai: 'DANG_THUC_HIEN',
        ),
      ],
      totalElements: 1,
      totalPages: 1,
    );
  }
}

void main() {
  test('DeTaiViewModel notifies listeners twice (Loading -> Loaded)', () async {
    final vm = DeTaiViewModel(_FakeDeTaiModel());
    final loadingStates = <bool>[];
    vm.addListener(() => loadingStates.add(vm.isLoading));

    await vm.searchDeTai();

    expect(loadingStates, [true, false]);
    expect(vm.deTaiList.length, 1);
    expect(vm.deTaiList.first.maDeTai, 'DT01');
    expect(vm.error, isNull);
  });
}
