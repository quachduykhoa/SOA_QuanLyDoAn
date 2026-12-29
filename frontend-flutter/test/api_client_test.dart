import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:qnu_nckh_flutter/data/api_client.dart';

void main() {
  test('ApiClient auto-refreshes token on 401 and retries request', () async {
    int protectedCalls = 0;
    int refreshCalls = 0;

    final mockHttp = MockClient((req) async {
      if (req.url.path.endsWith('/auth/refresh')) {
        refreshCalls++;
        return http.Response(
          jsonEncode({
            'success': true,
            'data': {'accessToken': 'new-access-token'},
          }),
          200,
          headers: {'content-type': 'application/json'},
        );
      }
      protectedCalls++;
      if (req.headers['Authorization'] == 'Bearer expired-token') {
        return http.Response(
          jsonEncode({'success': false, 'message': 'Token đã hết hạn'}),
          401,
          headers: {'content-type': 'application/json'},
        );
      }
      expect(req.headers['Authorization'], 'Bearer new-access-token');
      return http.Response(
        jsonEncode({
          'success': true,
          'data': {'ok': true},
        }),
        200,
        headers: {'content-type': 'application/json'},
      );
    });

    final client = ApiClient(httpClient: mockHttp);
    client.accessToken = 'expired-token';
    var unauthorizedFired = false;
    client.onUnauthorized = (_) => unauthorizedFired = true;

    final data = await client.get('/detai/cua-toi') as Map<String, dynamic>;

    expect(data['ok'], true);
    expect(client.accessToken, 'new-access-token');
    expect(refreshCalls, 1);
    expect(protectedCalls, 2);
    expect(unauthorizedFired, false);
  });

  test('ApiClient triggers onUnauthorized when refresh also fails', () async {
    final mockHttp = MockClient((req) async {
      return http.Response(
        jsonEncode({'success': false, 'message': 'Phiên đã hết hạn'}),
        401,
        headers: {'content-type': 'application/json'},
      );
    });

    final client = ApiClient(httpClient: mockHttp);
    client.accessToken = 'expired-token';
    String? reason;
    client.onUnauthorized = (msg) => reason = msg;

    await expectLater(
      client.get('/detai/cua-toi'),
      throwsA(isA<ApiException>()),
    );
    expect(reason, 'Phiên đã hết hạn');
  });
}
