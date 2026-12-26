import 'dart:async';
import 'dart:convert';

import 'package:web_socket_channel/web_socket_channel.dart';

import '../models/hoat_dong.dart';
import 'api_client.dart';

/// Client STOMP 1.2 nhẹ trên WebSocket cho phòng chat realtime QNU.
class ChatWsClient {
  WebSocketChannel? _channel;
  StreamSubscription? _sub;

  static Uri buildUri(String ticket) {
    final base = Uri.parse(ApiClient.baseUrl);
    return Uri(
      scheme: base.scheme == 'https' ? 'wss' : 'ws',
      host: base.host,
      port: base.hasPort ? base.port : null,
      path: '/ws/chat',
      queryParameters: {'ticket': ticket},
    );
  }

  void connect({
    required String ticket,
    required String maDeTai,
    required void Function(TinNhan msg) onMessage,
    required void Function(bool connected) onStatus,
  }) {
    disconnect();
    final uri = buildUri(ticket);
    final channel = WebSocketChannel.connect(uri);
    _channel = channel;

    _sub = channel.stream.listen(
      (raw) => _handleFrame(raw.toString(), maDeTai, onMessage, onStatus),
      onError: (_) => onStatus(false),
      onDone: () => onStatus(false),
    );

    channel.sink.add('CONNECT\naccept-version:1.2\nhost:${uri.host}\n\n\x00');
  }

  void _handleFrame(
    String frame,
    String maDeTai,
    void Function(TinNhan) onMessage,
    void Function(bool) onStatus,
  ) {
    final text = frame.replaceAll('\r\n', '\n');
    if (text.startsWith('CONNECTED')) {
      _channel?.sink.add(
        'SUBSCRIBE\nid:sub-0\ndestination:/topic/detai/$maDeTai\n\n\x00',
      );
      onStatus(true);
      return;
    }
    if (!text.startsWith('MESSAGE')) return;
    final splitAt = text.indexOf('\n\n');
    if (splitAt < 0) return;
    final body = text.substring(splitAt + 2).replaceAll('\x00', '').trim();
    if (body.isEmpty) return;
    final decoded = jsonDecode(body);
    if (decoded is Map<String, dynamic>) {
      onMessage(TinNhan.fromJson(decoded));
    }
  }

  void disconnect() {
    _sub?.cancel();
    _sub = null;
    try {
      _channel?.sink.add('DISCONNECT\n\n\x00');
      _channel?.sink.close();
    } catch (_) {}
    _channel = null;
  }
}
