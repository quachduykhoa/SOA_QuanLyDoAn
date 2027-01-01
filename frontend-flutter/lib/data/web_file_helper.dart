import 'dart:typed_data';

import 'web_file_helper_stub.dart'
    if (dart.library.html) 'web_file_helper_web.dart'
    as impl;

void triggerBrowserDownload(
  Uint8List bytes,
  String filename,
  String mimeType,
) => impl.triggerBrowserDownload(bytes, filename, mimeType);

Future<({String name, Uint8List bytes})?> pickLocalFile() =>
    impl.pickLocalFile();

void openExternalUrl(String url) => impl.openExternalUrl(url);
