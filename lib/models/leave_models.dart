import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

enum LeaveStatus {
  approved,
  pending,
  rejected,
  cancelled,
}

class LeaveStatusStyle {
  final String label;
  final Color bgColor;
  final Color textColor;
  final Color dotColor;

  const LeaveStatusStyle({
    required this.label,
    required this.bgColor,
    required this.textColor,
    required this.dotColor,
  });
}

LeaveStatus parseLeaveStatus(String? raw) {
  final s = (raw ?? '').trim().toLowerCase();
  if (s == 'approved' || s == 'approve') return LeaveStatus.approved;
  if (s == 'rejected' || s == 'reject' || s == 'declined') {
    return LeaveStatus.rejected;
  }
  if (s == 'cancelled' || s == 'canceled') return LeaveStatus.cancelled;
  return LeaveStatus.pending;
}

LeaveStatusStyle leaveStatusStyle(LeaveStatus status) {
  switch (status) {
    case LeaveStatus.approved:
      return const LeaveStatusStyle(
        label: 'APPROVED',
        bgColor: Color(0xFFDCFCE7),
        textColor: Color(0xFF15803D),
        dotColor: Color(0xFF34D399),
      );
    case LeaveStatus.pending:
      return const LeaveStatusStyle(
        label: 'PENDING',
        bgColor: Color(0xFFFEF3C7),
        textColor: Color(0xFFB45309),
        dotColor: Color(0xFFFBBF24),
      );
    case LeaveStatus.rejected:
      return const LeaveStatusStyle(
        label: 'REJECTED',
        bgColor: Color(0xFFFFE4E6),
        textColor: Color(0xFFE11D48),
        dotColor: Color(0xFFF472B6),
      );
    case LeaveStatus.cancelled:
      return const LeaveStatusStyle(
        label: 'CANCELLED',
        bgColor: Color(0xFFF1F5F9),
        textColor: Color(0xFF475569),
        dotColor: Color(0xFFCBD5E1),
      );
  }
}

class LeaveTypeMeta {
  final String code;
  final String displayName;
  final Color bgColor;
  final Color accentColor;

  const LeaveTypeMeta({
    required this.code,
    required this.displayName,
    required this.bgColor,
    required this.accentColor,
  });
}

LeaveTypeMeta metaForLeaveType(String rawType) {
  final t = rawType.trim().toLowerCase();
  if (t.contains('sick') || t == 'sl') {
    return const LeaveTypeMeta(
      code: 'SL',
      displayName: 'Sick Leave',
      bgColor: Color(0xFFFCE7F3),
      accentColor: Color(0xFFDB2777),
    );
  }
  if (t.contains('lop') || t.contains('loss of pay')) {
    return const LeaveTypeMeta(
      code: 'LOP',
      displayName: 'LOP (Loss Of Pay)',
      bgColor: Color(0xFFFEF3C7),
      accentColor: Color(0xFFD97706),
    );
  }
  if (t.contains('emerg') || t == 'eml') {
    return const LeaveTypeMeta(
      code: 'EML',
      displayName: 'Emergency Leave',
      bgColor: Color(0xFFFFEDD5),
      accentColor: Color(0xFFEA580C),
    );
  }
  if (t.contains('comp') || t == 'cl') {
    return const LeaveTypeMeta(
      code: 'CL',
      displayName: 'Compensatory Leave',
      bgColor: Color(0xFFDBEAFE),
      accentColor: Color(0xFF2563EB),
    );
  }
  if (t.contains('waiver') || t == 'wvr' || t.contains('regular')) {
    return const LeaveTypeMeta(
      code: 'WVR',
      displayName: 'Waiver',
      bgColor: Color(0xFFEDE9FE),
      accentColor: Color(0xFF7C3AED),
    );
  }
  return const LeaveTypeMeta(
    code: 'PL',
    displayName: 'Paid Leave',
    bgColor: Color(0xFFDCFCE7),
    accentColor: Color(0xFF059669),
  );
}

class LeaveRecord {
  final dynamic id;
  final String employeeKey;
  final String employeeCode;
  final String employeeName;
  final String department;
  final String leaveType;
  final String leaveTypeCode;
  final String startDateIso;
  final String endDateIso;
  final int durationDays;
  final String reason;
  final LeaveStatus status;
  final String submittedIso;
  final bool isRegularization;

  const LeaveRecord({
    required this.id,
    required this.employeeKey,
    required this.employeeCode,
    required this.employeeName,
    required this.department,
    required this.leaveType,
    required this.leaveTypeCode,
    required this.startDateIso,
    required this.endDateIso,
    required this.durationDays,
    required this.reason,
    required this.status,
    required this.submittedIso,
    this.isRegularization = false,
  });

  bool get isWaiver =>
      leaveTypeCode == 'WVR' ||
      leaveType.toLowerCase().contains('waiver') ||
      isRegularization;

  String get initials {
    final parts = employeeName
        .trim()
        .split(RegExp(r'\s+'))
        .where((p) => p.isNotEmpty)
        .toList();
    if (parts.isEmpty) return '?';
    if (parts.length == 1) {
      return parts[0][0].toUpperCase();
    }
    return '${parts[0][0]}${parts[1][0]}'.toUpperCase();
  }

  String get durationLabel =>
      durationDays == 1 ? '1 Day' : '$durationDays Days';

  String get shortCalendarName {
    final parts = employeeName
        .trim()
        .split(RegExp(r'\s+'))
        .where((p) => p.isNotEmpty)
        .toList();
    if (parts.isEmpty) return 'Emp';
    final base = parts.length == 1
        ? parts[0]
        : '${parts[0]} ${parts[1][0]}.';
    return isWaiver ? '$base (Waiver)' : base;
  }

  bool coversDate(DateTime day) {
    final start = DateTime.tryParse(startDateIso);
    final end = DateTime.tryParse(endDateIso);
    if (start == null) return false;
    final target = DateTime(day.year, day.month, day.day);
    final s = DateTime(start.year, start.month, start.day);
    final e = end != null
        ? DateTime(end.year, end.month, end.day)
        : s;
    return !target.isBefore(s) && !target.isAfter(e);
  }

  factory LeaveRecord.fromMap(
    Map<String, dynamic> map, {
    bool isRegularization = false,
  }) {
    final code = _firstText([
      map['employee_code'],
      map['empcode'],
      map['emp_code'],
      map['code'],
      map['employee_id'],
    ]);
    final name = _firstText([
      map['employee_name'],
      map['full_name'],
      map['emp_name'],
      map['name'],
    ], fallback: 'Employee');
    final dept = _firstText([
      map['department_name'],
      map['department'],
      map['dept_name'],
      map['dept'],
    ]);
    final rawType = _firstText([
      map['leave_type'],
      map['request_type'],
      map['type'],
    ], fallback: isRegularization ? 'Waiver' : 'Paid Leave');
    final meta = metaForLeaveType(rawType);
    final startIso = _toIso(
      map['start_date'] ?? map['from_date'] ?? map['attendance_date'] ?? map['date'],
    );
    final endIso = _toIso(
      map['end_date'] ?? map['to_date'] ?? map['start_date'] ?? map['attendance_date'] ?? map['date'],
    );
    final rawDays = map['days_count'] ?? map['total_days'] ?? map['duration'] ?? map['days'];
    int days = 1;
    if (rawDays is num) {
      days = rawDays.round().clamp(1, 365);
    } else if (rawDays != null && int.tryParse(rawDays.toString()) != null) {
      days = int.parse(rawDays.toString()).clamp(1, 365);
    } else {
      final s = DateTime.tryParse(startIso);
      final e = DateTime.tryParse(endIso);
      if (s != null && e != null && !e.isBefore(s)) {
        days = e.difference(s).inDays + 1;
      }
    }
    final submittedIso = _toIso(
      map['created_at'] ?? map['submitted_at'] ?? map['applied_at'] ?? startIso,
    );
    final empKey =
        code.isNotEmpty ? 'code:$code' : 'name:${name.toLowerCase()}';

    return LeaveRecord(
      id: map['id'] ?? map['leave_id'] ?? map['request_id'],
      employeeKey: empKey,
      employeeCode: code.isNotEmpty ? code : '-',
      employeeName: name,
      department: dept,
      leaveType: rawType,
      leaveTypeCode: meta.code,
      startDateIso: startIso,
      endDateIso: endIso.isNotEmpty ? endIso : startIso,
      durationDays: days,
      reason: _firstText([map['reason'], map['remarks'], map['description']],
          fallback: '-'),
      status: parseLeaveStatus(map['status']?.toString()),
      submittedIso: submittedIso.isNotEmpty ? submittedIso : startIso,
      isRegularization: isRegularization,
    );
  }
}

class LeaveBalanceRow {
  final String code;
  final String leaveType;
  final int granted;
  final int available;
  final int applied;
  final int balance;

  const LeaveBalanceRow({
    required this.code,
    required this.leaveType,
    required this.granted,
    required this.available,
    required this.applied,
    required this.balance,
  });

  factory LeaveBalanceRow.fromMap(Map<String, dynamic> map) {
    final typeName = _firstText([
      map['leave_type'],
      map['name'],
      map['type'],
    ], fallback: 'Paid Leave');
    final meta = metaForLeaveType(typeName);
    final code = _firstText([
      map['code'],
      map['leave_code'],
      map['short_code'],
    ], fallback: meta.code)
        .toUpperCase();
    final granted = _toInt(map['granted'] ?? map['total'] ?? map['allocated']);
    final applied = _toInt(map['applied'] ?? map['used'] ?? map['taken']);
    final available = _toInt(
      map['available'] ?? map['remaining'] ?? (granted - applied),
    );
    final balance = _toInt(
      map['balance'] ?? map['closing_balance'] ?? (granted - applied),
    );
    return LeaveBalanceRow(
      code: code,
      leaveType: typeName,
      granted: granted,
      available: available < 0 ? 0 : available,
      applied: applied < 0 ? 0 : applied,
      balance: balance < 0 ? 0 : balance,
    );
  }
}

String formatDisplayDate(String iso) {
  final dt = DateTime.tryParse(iso);
  if (dt == null) return iso.isNotEmpty ? iso : '-';
  return DateFormat('dd MMM yyyy').format(dt);
}

String formatDateRange(String startIso, String endIso) {
  final s = formatDisplayDate(startIso);
  final e = formatDisplayDate(endIso);
  return '$s - $e';
}

String _firstText(List<dynamic> values, {String fallback = ''}) {
  for (final v in values) {
    if (v != null) {
      final s = v.toString().trim();
      if (s.isNotEmpty && s.toLowerCase() != 'null') return s;
    }
  }
  return fallback;
}

String _toIso(dynamic raw) {
  if (raw == null) return '';
  final s = raw.toString().trim();
  if (s.isEmpty || s.toLowerCase() == 'null') return '';
  if (RegExp(r'^\d{4}-\d{2}-\d{2}').hasMatch(s)) return s.substring(0, 10);
  final parsed = DateTime.tryParse(s);
  if (parsed != null) return DateFormat('yyyy-MM-dd').format(parsed);
  return '';
}

int _toInt(dynamic raw) {
  if (raw == null) return 0;
  if (raw is num) return raw.round();
  return int.tryParse(raw.toString().trim()) ?? 0;
}
