import 'dart:io';
import 'package:flutter/services.dart';

/// Saves CSV to the system temporary directory and copies it to the clipboard.
Future<String> exportCsvFile({
  required String filename,
  required String csvContent,
}) async {
  const bom = '\uFEFF';
  final content = '$bom$csvContent';
  await Clipboard.setData(ClipboardData(text: csvContent));
  final file = File('${Directory.systemTemp.path}${Platform.pathSeparator}$filename');
  await file.writeAsString(content);
  return 'Exported to ${file.path} (also copied to clipboard)';
}
