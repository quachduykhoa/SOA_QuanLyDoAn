import 'package:flutter/material.dart';

import 'data/api_client.dart';
import 'data/auth_model.dart';
import 'data/de_tai_model.dart';
import 'data/nghiep_vu_model.dart';
import 'viewmodels/auth_view_model.dart';
import 'viewmodels/de_tai_view_model.dart';
import 'viewmodels/nghiep_vu_view_model.dart';
import 'views/layout/qnu_shell.dart';
import 'views/layout/qnu_theme.dart';

void main() {
  final apiClient = ApiClient();
  final authViewModel = AuthViewModel(AuthModel(apiClient));
  apiClient.onUnauthorized = authViewModel.forceLogout;
  final deTaiViewModel = DeTaiViewModel(DeTaiModel(apiClient));
  final nghiepVuViewModel = NghiepVuViewModel(NghiepVuModel(apiClient));

  runApp(
    QnuNckhApp(
      authViewModel: authViewModel,
      deTaiViewModel: deTaiViewModel,
      nghiepVuViewModel: nghiepVuViewModel,
    ),
  );
}

class QnuNckhApp extends StatelessWidget {
  final AuthViewModel authViewModel;
  final DeTaiViewModel deTaiViewModel;
  final NghiepVuViewModel nghiepVuViewModel;

  const QnuNckhApp({
    super.key,
    required this.authViewModel,
    required this.deTaiViewModel,
    required this.nghiepVuViewModel,
  });

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Cơ sở dữ liệu KHCN — Trường Đại học Quy Nhơn',
      debugShowCheckedModeBanner: false,
      theme: ThemeData(
        useMaterial3: true,
        colorScheme: ColorScheme.fromSeed(seedColor: QnuColors.navy),
        scaffoldBackgroundColor: QnuColors.bg,
      ),
      home: QnuShell(
        authViewModel: authViewModel,
        deTaiViewModel: deTaiViewModel,
        nghiepVuViewModel: nghiepVuViewModel,
      ),
    );
  }
}
