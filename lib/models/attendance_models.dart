import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

enum AttendanceCode {
  present,
  late,
  halfDay,
  unknown,
  absent,
  leave,
  off,
  future,
}

class AttendanceBadgeStyle {
  final String shortCode;
  final String fullLabel;
  final Color bgColor;
  final Color textColor;

  const AttendanceBadgeStyle({
    required this.shortCode,
    required this.fullLabel,
    required this.bgColor,
    required this.textColor,
  });
}

AttendanceBadgeStyle badgeStyleFor(AttendanceCode code) {
  switch (code) {
    case AttendanceCode.present:
      return const AttendanceBadgeStyle(
        shortCode: 'P',
        fullLabel: 'PRESENT',
        bgColor: Color(0xFFDCFCE7),
        textColor: Color(0xFF15803D),
      );
    case AttendanceCode.late:
      return const AttendanceBadgeStyle(
        shortCode: 'LT',
        fullLabel: 'LATE',
        bgColor: Color(0xFFFEF3C7),
        textColor: Color(0xFFB45309),
      );
    case AttendanceCode.halfDay:
      return const AttendanceBadgeStyle(
        shortCode: 'HD',
        fullLabel: 'HALF DAY',
        bgColor: Color(0xFFEDE9FE),
        textColor: Color(0xFF6D28D9),
      );
    case AttendanceCode.unknown:
      return const AttendanceBadgeStyle(
        shortCode: '?',
        fullLabel: 'UNKNOWN',
        bgColor: Color(0xFFFFE4E6),
        textColor: Color(0xFFE11D48),
      );
    case AttendanceCode.absent:
      return const AttendanceBadgeStyle(
        shortCode: 'A',
        fullLabel: 'ABSENT',
        bgColor: Color(0xFFFEE2E2),
        textColor: Color(0xFFDC2626),
      );
    case AttendanceCode.leave:
      return const AttendanceBadgeStyle(
        shortCode: 'L',
        fullLabel: 'ON LEAVE',
        bgColor: Color(0xFFDBEAFE),
        textColor: Color(0xFF1D4ED8),
      );
    case AttendanceCode.off:
      return const AttendanceBadgeStyle(
        shortCode: 'OFF',
        fullLabel: 'WEEK OFF',
        bgColor: Color(0xFFF1F5F9),
        textColor: Color(0xFF475569),
      );
    case AttendanceCode.future:
      return const AttendanceBadgeStyle(
        shortCode: '-',
        fullLabel: 'UPCOMING',
        bgColor: Color(0xFFF8FAFC),
        textColor: Color(0xFF94A3B8),
      );
  }
}

AttendanceCode parseAttendanceCode(String? rawStatus, {bool isLateFlag = false}) {
  final s = (rawStatus ?? '').trim().toLowerCase();
  if (s.isEmpty || s == '?' || s == 'unknown' || s == 'na' || s == 'n/a') {
    return isLateFlag ? AttendanceCode.late : AttendanceCode.unknown;
  }
  if (s == 'off' ||
      s == 'wo' ||
      s == 'week off' ||
      s == 'weekoff' ||
      s == 'weekly off' ||
      s == 'holiday' ||
      s == 'h') {
    return AttendanceCode.off;
  }
  if (s.contains('half') || s == 'hd') {
    return AttendanceCode.halfDay;
  }
  if (s.contains('late') || s == 'lt' || isLateFlag) {
    return AttendanceCode.late;
  }
  if (s.contains('leave') || s == 'l' || s == 'lv' || s == 'cl' || s == 'sl' || s == 'el') {
    return AttendanceCode.leave;
  }
  if (s == 'absent' || s == 'a' || s == 'ab') {
    return AttendanceCode.absent;
  }
  if (s == 'present' || s == 'p' || s == 'pr') {
    return AttendanceCode.present;
  }
  return AttendanceCode.unknown;
}

class AttendanceEmployee {
  final String key;
  final String code;
  final String name;
  final String company;
  final String department;

  const AttendanceEmployee({
    required this.key,
    required this.code,
    required this.name,
    required this.company,
    required this.department,
  });

  String get initials {
    final parts = name
        .trim()
        .split(RegExp(r'\s+'))
        .where((p) => p.isNotEmpty)
        .toList();
    if (parts.isEmpty) return '?';
    if (parts.length == 1) {
      return parts[0].substring(0, parts[0].length >= 2 ? 2 : 1).toUpperCase();
    }
    return '${parts[0][0]}${parts[1][0]}'.toUpperCase();
  }

  factory AttendanceEmployee.fromMap(Map<String, dynamic> map) {
    final code = _firstNonEmpty([
      map['empcode'],
      map['emp_code'],
      map['employee_code'],
      map['code'],
      map['biometric_code'],
      map['employee_id'],
      map['id'],
    ]);
    final name = _firstNonEmpty([
      map['full_name'],
      map['emp_name'],
      map['employee_name'],
      map['name'],
    ], fallback: 'Employee');
    final company = _firstNonEmpty([
      map['company_name'],
      map['company'],
      map['branch_name'],
      map['branch'],
    ]);
    final department = _firstNonEmpty([
      map['department_name'],
      map['department'],
      map['dept_name'],
      map['dept'],
    ]);
    final key = code.isNotEmpty ? 'code:$code' : 'name:${name.toLowerCase()}';
    return AttendanceEmployee(
      key: key,
      code: code.isNotEmpty ? code : '-',
      name: name,
      company: company,
      department: department,
    );
  }
}

class AttendanceLogEntry {
  final String employeeKey;
  final String code;
  final String name;
  final String company;
  final String department;
  final String dateIso;
  final AttendanceCode statusCode;
  final String rawStatus;
  final String clockIn;
  final String clockOut;
  final String workHours;
  final String late;
  final String early;
  final String breakTime;
  final String ot;

  const AttendanceLogEntry({
    required this.employeeKey,
    required this.code,
    required this.name,
    required this.company,
    required this.department,
    required this.dateIso,
    required this.statusCode,
    required this.rawStatus,
    required this.clockIn,
    required this.clockOut,
    required this.workHours,
    required this.late,
    required this.early,
    required this.breakTime,
    required this.ot,
  });

  String get initials {
    final parts = name
        .trim()
        .split(RegExp(r'\s+'))
        .where((p) => p.isNotEmpty)
        .toList();
    if (parts.isEmpty) return '?';
    if (parts.length == 1) {
      return parts[0].substring(0, parts[0].length >= 2 ? 2 : 1).toUpperCase();
    }
    return '${parts[0][0]}${parts[1][0]}'.toUpperCase();
  }

  bool get hasNonZeroLate => late != '00:00' && late != '--:--' && late.isNotEmpty;

  factory AttendanceLogEntry.fromMap(Map<String, dynamic> map) {
    final emp = AttendanceEmployee.fromMap(map);
    final dateIso = normalizeIsoDate(
      map['date_str'] ?? map['att_date'] ?? map['attendance_date'] ?? map['date'],
    );
    final lateFormatted = formatDurationHHMM(
      map['late_time'] ?? map['late_in'] ?? map['late_by'] ?? map['late_minutes'] ?? map['late'],
    );
    final isLateNonZero = lateFormatted != '00:00';
    final rawStatus = _firstNonEmpty([
      map['status'],
      map['att_status'],
      map['remark'],
    ]);
    final statusCode = parseAttendanceCode(rawStatus, isLateFlag: isLateNonZero);

    return AttendanceLogEntry(
      employeeKey: emp.key,
      code: emp.code,
      name: emp.name,
      company: emp.company,
      department: emp.department,
      dateIso: dateIso,
      statusCode: statusCode,
      rawStatus: rawStatus,
      clockIn: formatClockTime(
        map['in_time'] ?? map['clock_in'] ?? map['check_in'] ?? map['first_in'] ?? map['inTime'],
      ),
      clockOut: formatClockTime(
        map['out_time'] ?? map['clock_out'] ?? map['check_out'] ?? map['last_out'] ?? map['outTime'],
      ),
      workHours: formatDurationHHMM(
        map['work_time'] ?? map['work_hours'] ?? map['working_hours'] ?? map['total_hours'],
      ),
      late: lateFormatted,
      early: formatDurationHHMM(
        map['early_time'] ?? map['early_out'] ?? map['early_by'] ?? map['early_minutes'] ?? map['early'],
      ),
      breakTime: formatDurationHHMM(
        map['break_time'] ?? map['break_hours'] ?? map['break_minutes'] ?? map['break'],
      ),
      ot: formatDurationHHMM(
        map['ot_time'] ?? map['overtime'] ?? map['ot_hours'] ?? map['ot_minutes'] ?? map['ot'],
      ),
    );
  }

  factory AttendanceLogEntry.synthetic({
    required AttendanceEmployee employee,
    required String dateIso,
    required AttendanceCode statusCode,
  }) {
    return AttendanceLogEntry(
      employeeKey: employee.key,
      code: employee.code,
      name: employee.name,
      company: employee.company,
      department: employee.department,
      dateIso: dateIso,
      statusCode: statusCode,
      rawStatus: badgeStyleFor(statusCode).fullLabel,
      clockIn: '--:--',
      clockOut: '--:--',
      workHours: '00:00',
      late: '00:00',
      early: '00:00',
      breakTime: '00:00',
      ot: '00:00',
    );
  }
}

String _firstNonEmpty(List<dynamic> values, {String fallback = ''}) {
  for (final v in values) {
    if (v != null) {
      final s = v.toString().trim();
      if (s.isNotEmpty && s.toLowerCase() != 'null') {
        return s;
      }
    }
  }
  return fallback;
}

String normalizeIsoDate(dynamic raw) {
  if (raw == null) return '';
  final s = raw.toString().trim();
  if (s.isEmpty) return '';
  if (RegExp(r'^\d{4}-\d{2}-\d{2}').hasMatch(s)) return s.substring(0, 10);
  final slashMatch = RegExp(r'^(\d{2})/(\d{2})/(\d{4})$').firstMatch(s);
  if (slashMatch != null) {
    return '${slashMatch.group(3)}-${slashMatch.group(2)}-${slashMatch.group(1)}';
  }
  final parsed = DateTime.tryParse(s);
  if (parsed != null) return DateFormat('yyyy-MM-dd').format(parsed);
  return s.length >= 10 ? s.substring(0, 10) : s;
}

String formatClockTime(dynamic raw) {
  if (raw == null) return '--:--';
  final s = raw.toString().trim();
  if (s.isEmpty || s == '-' || s == '--:--' || s == '00:00' || s == '00:00:00' || s.toLowerCase() == 'null') {
    return '--:--';
  }
  // Already formatted like "10:44 AM"
  if (RegExp(r'^\d{1,2}:\d{2}\s*(AM|PM)$', caseSensitive: false).hasMatch(s)) {
    return s.toUpperCase();
  }
  // ISO timestamp
  final dt = DateTime.tryParse(s);
  if (dt != null) {
    return DateFormat('hh:mm a').format(dt.toLocal());
  }
  // HH:mm or HH:mm:ss
  final hm = RegExp(r'^(\d{1,2}):(\d{2})(?::\d{2})?$').firstMatch(s);
  if (hm != null) {
    final h = int.tryParse(hm.group(1)!) ?? 0;
    final m = int.tryParse(hm.group(2)!) ?? 0;
    if (h >= 0 && h <= 23 && m >= 0 && m <= 59) {
      final t = DateTime(2026, 1, 1, h, m);
      return DateFormat('hh:mm a').format(t);
    }
  }
  return s;
}

String formatDurationHHMM(dynamic raw) {
  if (raw == null) return '00:00';
  if (raw is num) {
    final totalMins = raw.round();
    if (totalMins <= 0) return '00:00';
    final h = totalMins ~/ 60;
    final m = totalMins % 60;
    return '${h.toString().padLeft(2, '0')}:${m.toString().padLeft(2, '0')}';
  }
  final s = raw.toString().trim();
  if (s.isEmpty || s == '-' || s == '--:--' || s.toLowerCase() == 'null') {
    return '00:00';
  }
  final hm = RegExp(r'^(\d{1,3}):(\d{2})(?::\d{2})?$').firstMatch(s);
  if (hm != null) {
    final h = hm.group(1)!.padLeft(2, '0');
    final m = hm.group(2)!;
    return '$h:$m';
  }
  final mins = int.tryParse(s);
  if (mins != null) {
    if (mins <= 0) return '00:00';
    final h = mins ~/ 60;
    final m = mins % 60;
    return '${h.toString().padLeft(2, '0')}:${m.toString().padLeft(2, '0')}';
  }
  return s;
}

List<Map<String, dynamic>> extractMapList(dynamic res, [List<String> keys = const ['data', 'records', 'employees', 'rows', 'holidays']]) {
  if (res is List) {
    return res.whereType<Map<String, dynamic>>().toList();
  }
  if (res is Map<String, dynamic>) {
    for (final k in keys) {
      if (res[k] is List) {
        return (res[k] as List).whereType<Map<String, dynamic>>().toList();
      }
    }
  }
  return [];
}
