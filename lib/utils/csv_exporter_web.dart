import 'dart:convert';
import 'dart:js_interop';

@JS('document.createElement')
external _JSAnchor _createElement(String tag);

@JS('document.body.appendChild')
external void _appendChild(_JSAnchor node);

@JS('document.body.removeChild')
external void _removeChild(_JSAnchor node);

extension type _JSAnchor(JSObject _) implements JSObject {
  external set href(String value);
  external set download(String value);
  external void click();
}

/// Triggers a browser download of a UTF-8 BOM CSV file that opens cleanly in Excel.
Future<String> exportCsvFile({
  required String filename,
  required String csvContent,
}) async {
  final bomCsv = '\uFEFF$csvContent';
  final encoded = base64Encode(utf8.encode(bomCsv));
  final anchor = _createElement('a');
  anchor.href = 'data:text/csv;charset=utf-8;base64,$encoded';
  anchor.download = filename;
  _appendChild(anchor);
  anchor.click();
  _removeChild(anchor);
  return 'Downloaded $filename';
}
