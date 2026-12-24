import 'dart:convert';

import 'package:flutter/foundation.dart';
import 'package:http/http.dart' as http;

class ApiException implements Exception {
  final String message;
  final int statusCode;

  ApiException(this.message, [this.statusCode = 0]);

  @override
  String toString() => message;
}

class ApiClient {
  static String get baseUrl {
    if (!kIsWeb && defaultTargetPlatform == TargetPlatform.android) {
      return 'http://10.0.2.2:5001/api/v1';
    }
    return 'http://localhost:5001/api/v1';
  }

  String? accessToken;
  void Function(String reason)? onUnauthorized;

  static const Duration _timeout = Duration(seconds: 15);

  Map<String, String> _authHeader() =>
      (accessToken != null && accessToken!.isNotEmpty)
      ? {'Authorization': 'Bearer $accessToken'}
      : {};

  Map<String, String> _headers() => {
    'Content-Type': 'application/json',
    'Accept': 'application/json',
    ..._authHeader(),
  };

  Future<dynamic> get(String path, {Map<String, String>? query}) async {
    final uri = Uri.parse('$baseUrl$path').replace(queryParameters: query);
    final res = await http.get(uri, headers: _headers()).timeout(_timeout);
    return _decode(res);
  }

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
    final res = await http.delete(uri, headers: _headers()).timeout(_timeout);
    return _decode(res);
  }

  Future<Uint8List> getBytes(String path, {Map<String, String>? query}) async {
    final uri = Uri.parse('$baseUrl$path').replace(queryParameters: query);
    final res = await http.get(uri, headers: _authHeader()).timeout(_timeout);
    if (res.statusCode < 200 || res.statusCode >= 300) {
      final json = _parseJson(res.bodyBytes);
      final msg =
          json['message']?.toString() ??
          'Không thể tải tệp (${res.statusCode})';
      _throwHttpError(res.statusCode, msg);
    }
    return res.bodyBytes;
  }

  Future<dynamic> uploadMultipart(
    String path, {
    required Map<String, String> fields,
    required String filename,
    required Uint8List bytes,
  }) async {
    final uri = Uri.parse('$baseUrl$path');
    final req = http.MultipartRequest('POST', uri)
      ..fields.addAll(fields)
      ..headers.addAll(_authHeader())
      ..files.add(
        http.MultipartFile.fromBytes('file', bytes, filename: filename),
      );
    final streamed = await req.send().timeout(const Duration(seconds: 30));
    final res = await http.Response.fromStream(streamed);
    return _decode(res);
  }

  Map<String, dynamic> _parseJson(Uint8List bodyBytes) {
    final text = utf8.decode(bodyBytes);
    if (text.isEmpty) return {};
    try {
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
      final msg =
          json['message']?.toString() ?? 'Lỗi máy chủ (${res.statusCode})';
      _throwHttpError(res.statusCode, msg);
    }
    return json['data'];
  }
}
