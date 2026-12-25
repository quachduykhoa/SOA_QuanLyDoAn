import 'dart:convert';
import 'dart:typed_data';

import 'package:http/http.dart' as http;

class ApiException implements Exception {
  final String message;
  final int statusCode;

  ApiException(this.message, [this.statusCode = 0]);

  @override
  String toString() => message;
}

class ApiClient {
  static const baseUrl = String.fromEnvironment(
    'API_BASE_URL',
    defaultValue: 'http://localhost:5001/api/v1',
  );
  static const _timeout = Duration(seconds: 15);

  String? accessToken;
  void Function(String reason)? onUnauthorized;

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
    return _decode(await http.get(uri, headers: _headers()).timeout(_timeout));
  }

  Future<List<T>> getList<T>(
    String path,
    T Function(Map<String, dynamic>) fromJson, {
    Map<String, String>? query,
  }) async => parseList(await get(path, query: query), fromJson);

  Future<dynamic> post(String path, [Object? body]) async {
    final uri = Uri.parse('$baseUrl$path');
    final res = await http
        .post(
          uri,
          headers: _headers(),
          body: body != null ? jsonEncode(body) : null,
        )
        .timeout(_timeout);
    return _decode(res);
  }

  Future<dynamic> put(String path, [Object? body]) async {
    final uri = Uri.parse('$baseUrl$path');
    final res = await http
        .put(
          uri,
          headers: _headers(),
          body: body != null ? jsonEncode(body) : null,
        )
        .timeout(_timeout);
    return _decode(res);
  }

  Future<dynamic> delete(String path) async {
    final uri = Uri.parse('$baseUrl$path');
    return _decode(
      await http.delete(uri, headers: _headers()).timeout(_timeout),
    );
  }

  Future<Uint8List> getBytes(String path, {Map<String, String>? query}) async {
    final uri = Uri.parse('$baseUrl$path').replace(queryParameters: query);
    final res = await http.get(uri, headers: _authHeader()).timeout(_timeout);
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
    final req = http.MultipartRequest('POST', Uri.parse('$baseUrl$path'))
      ..fields.addAll(fields)
      ..headers.addAll(_authHeader())
      ..files.add(
        http.MultipartFile.fromBytes('file', bytes, filename: filename),
      );
    final streamed = await req.send().timeout(const Duration(seconds: 30));
    return _decode(await http.Response.fromStream(streamed));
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

  Never _throwHttpError(int statusCode, String message) {
    if (statusCode == 401 && accessToken != null) {
      onUnauthorized?.call(message);
    }
    throw ApiException(message, statusCode);
  }

  dynamic _decode(http.Response res) {
    final json = _parseJson(res.bodyBytes);
    if (res.statusCode < 200 ||
        res.statusCode >= 300 ||
        json['success'] == false) {
      _throwHttpError(
        res.statusCode,
        json['message']?.toString() ?? 'Lỗi máy chủ (${res.statusCode})',
      );
    }
    return json['data'];
  }
}
