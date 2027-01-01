import 'dart:convert';
import 'dart:typed_data';

import 'package:http/http.dart' as http;

import 'http_client_factory.dart';

class ApiException implements Exception {
  final String message;
  final int statusCode;

  ApiException(this.message, [this.statusCode = 0]);

  @override
  String toString() => message;
}

class ApiClient {
  static const _configuredUrl = String.fromEnvironment(
    'API_BASE_URL',
    defaultValue: 'http://localhost:5001/api/v1',
  );
  // Docker serves both the API and WebSocket on the Flutter site's origin.
  static final baseUrl = Uri.base.resolve(_configuredUrl).toString();
  static const _timeout = Duration(seconds: 15);
  static const _noRefreshPaths = {
    '/auth/login',
    '/auth/verify-2fa',
    '/auth/register',
    '/auth/refresh',
    '/auth/logout',
    '/auth/doi-mat-khau',
    '/auth/quen-mat-khau',
    '/auth/dat-lai-mat-khau',
  };

  final http.Client _http;
  String? accessToken;
  void Function(String reason)? onUnauthorized;
  Future<bool>? _refreshFuture;

  ApiClient({http.Client? httpClient})
    : _http = httpClient ?? createHttpClient();

  Map<String, String> _authHeader() =>
      (accessToken != null && accessToken!.isNotEmpty)
      ? {'Authorization': 'Bearer $accessToken'}
      : {};

  Map<String, String> _headers() => {
    'Content-Type': 'application/json',
    'Accept': 'application/json',
    ..._authHeader(),
  };

  static List<T> parseList<T>(
    dynamic raw,
    T Function(Map<String, dynamic>) fromJson,
  ) => raw is List
      ? raw.whereType<Map<String, dynamic>>().map(fromJson).toList()
      : [];

  Future<dynamic> get(String path, {Map<String, String>? query}) async {
    final uri = Uri.parse('$baseUrl$path').replace(queryParameters: query);
    return _decodeWithRetry(
      path,
      () => _http.get(uri, headers: _headers()).timeout(_timeout),
    );
  }

  Future<List<T>> getList<T>(
    String path,
    T Function(Map<String, dynamic>) fromJson, {
    Map<String, String>? query,
  }) async => parseList(await get(path, query: query), fromJson);

  Future<dynamic> post(String path, [Object? body]) async {
    final uri = Uri.parse('$baseUrl$path');
    final encoded = body != null ? jsonEncode(body) : null;
    return _decodeWithRetry(
      path,
      () => _http
          .post(uri, headers: _headers(), body: encoded)
          .timeout(_timeout),
    );
  }

  Future<dynamic> put(String path, [Object? body]) async {
    final uri = Uri.parse('$baseUrl$path');
    final encoded = body != null ? jsonEncode(body) : null;
    return _decodeWithRetry(
      path,
      () =>
          _http.put(uri, headers: _headers(), body: encoded).timeout(_timeout),
    );
  }

  Future<dynamic> delete(String path) async {
    final uri = Uri.parse('$baseUrl$path');
    return _decodeWithRetry(
      path,
      () => _http.delete(uri, headers: _headers()).timeout(_timeout),
    );
  }

  Future<Uint8List> getBytes(String path, {Map<String, String>? query}) async {
    final uri = Uri.parse('$baseUrl$path').replace(queryParameters: query);
    var res = await _http.get(uri, headers: _authHeader()).timeout(_timeout);
    if (res.statusCode == 401 && await _tryRefresh(path)) {
      res = await _http.get(uri, headers: _authHeader()).timeout(_timeout);
    }
    if (res.statusCode < 200 || res.statusCode >= 300) {
      final json = _parseJson(res.bodyBytes);
      _throwHttpError(
        res.statusCode,
        json['message']?.toString() ?? 'Không thể tải tệp (${res.statusCode})',
      );
    }
    return res.bodyBytes;
  }

  Future<dynamic> uploadMultipart(
    String path, {
    required Map<String, String> fields,
    required String filename,
    required Uint8List bytes,
  }) async {
    Future<http.Response> sendOnce() async {
      final req = http.MultipartRequest('POST', Uri.parse('$baseUrl$path'))
        ..fields.addAll(fields)
        ..headers.addAll(_authHeader())
        ..files.add(
          http.MultipartFile.fromBytes('file', bytes, filename: filename),
        );
      final streamed = await _http
          .send(req)
          .timeout(const Duration(seconds: 30));
      return http.Response.fromStream(streamed);
    }

    return _decodeWithRetry(path, sendOnce);
  }

  Future<dynamic> _decodeWithRetry(
    String path,
    Future<http.Response> Function() request,
  ) async {
    var res = await request();
    if (res.statusCode == 401 && await _tryRefresh(path)) {
      res = await request();
    }
    return _decode(res, path);
  }

  Future<bool> _tryRefresh(String path) async {
    if (accessToken == null ||
        accessToken!.isEmpty ||
        _noRefreshPaths.contains(path)) {
      return false;
    }
    _refreshFuture ??= _performRefresh().whenComplete(() {
      _refreshFuture = null;
    });
    return _refreshFuture!;
  }

  Future<bool> _performRefresh() async {
    try {
      final uri = Uri.parse('$baseUrl/auth/refresh');
      final res = await _http
          .post(uri, headers: const {'Accept': 'application/json'})
          .timeout(_timeout);
      if (res.statusCode < 200 || res.statusCode >= 300) return false;
      final json = _parseJson(res.bodyBytes);
      final data = json['data'];
      final newToken = data is Map<String, dynamic>
          ? data['accessToken']?.toString()
          : null;
      if (newToken == null || newToken.isEmpty) return false;
      accessToken = newToken;
      return true;
    } catch (_) {
      return false;
    }
  }

  Map<String, dynamic> _parseJson(Uint8List bodyBytes) {
    try {
      final text = utf8.decode(bodyBytes, allowMalformed: true);
      if (text.isEmpty) return {};
      final decoded = jsonDecode(text);
      return decoded is Map<String, dynamic> ? decoded : {};
    } catch (_) {
      return {};
    }
  }

  Never _throwHttpError(int statusCode, String message, [String? path]) {
    if (statusCode == 401 &&
        accessToken != null &&
        (path == null || !_noRefreshPaths.contains(path))) {
      onUnauthorized?.call(message);
    }
    throw ApiException(message, statusCode);
  }

  dynamic _decode(http.Response res, [String? path]) {
    final json = _parseJson(res.bodyBytes);
    if (res.statusCode < 200 ||
        res.statusCode >= 300 ||
        json['success'] == false) {
      _throwHttpError(
        res.statusCode,
        json['message']?.toString() ?? 'Lỗi máy chủ (${res.statusCode})',
        path,
      );
    }
    return json['data'];
  }
}
