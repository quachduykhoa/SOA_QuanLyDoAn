// ignore_for_file: avoid_web_libraries_in_flutter, deprecated_member_use
import 'dart:async';
import 'dart:html' as html;
import 'dart:typed_data';

void triggerBrowserDownload(Uint8List bytes, String filename, String mimeType) {
  final blob = html.Blob([bytes], mimeType);
  final url = html.Url.createObjectUrlFromBlob(blob);
  final anchor = html.AnchorElement(href: url)
    ..setAttribute('download', filename)
    ..style.display = 'none';
  html.document.body?.append(anchor);
  anchor.click();
  anchor.remove();
  html.Url.revokeObjectUrl(url);
}

Future<({String name, Uint8List bytes})?> pickLocalFile() {
  final completer = Completer<({String name, Uint8List bytes})?>();
  final input = html.FileUploadInputElement()
    ..accept = '.pdf,.doc,.docx,.xlsx,.txt,.zip,.rar';
  input.addEventListener('cancel', (_) {
    if (!completer.isCompleted) completer.complete(null);
  });
  input.onChange.listen((_) {
    final file = input.files?.isNotEmpty == true ? input.files!.first : null;
    if (file == null) {
      if (!completer.isCompleted) completer.complete(null);
      return;
    }
    final reader = html.FileReader();
    reader.onError.listen((_) {
      if (!completer.isCompleted) completer.complete(null);
    });
    reader.onLoadEnd.listen((_) {
      if (completer.isCompleted) return;
      final result = reader.result;
      if (result is Uint8List) {
        completer.complete((name: file.name, bytes: result));
      } else if (result is ByteBuffer) {
        completer.complete((name: file.name, bytes: result.asUint8List()));
      } else {
        completer.complete(null);
      }
    });
    reader.readAsArrayBuffer(file);
  });
  input.click();
  return completer.future;
}

void openExternalUrl(String url) {
  html.window.open(url, '_blank');
}
