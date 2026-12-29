import 'package:intl/intl.dart';
import 'attendance_models.dart';

const List<String> kDefaultClosurePhases = [
  'Planning',
  'Development',
  'Testing',
  'Deployment',
  'Training',
  'Team Support',
  'Production',
  'Meeting',
];

class ClosureMetrics {
  final int todaysClosures;
  final int totalClosures;
  final int pendingReview;
  final int approved;

  const ClosureMetrics({
    this.todaysClosures = 0,
    this.totalClosures = 0,
    this.pendingReview = 0,
    this.approved = 0,
  });

  factory ClosureMetrics.fromMap(Map<String, dynamic> map) {
    int toInt(dynamic v) => int.tryParse('${v ?? 0}') ?? 0;
    return ClosureMetrics(
      todaysClosures: toInt(map['todaysClosures'] ?? map['todays_closures']),
      totalClosures: toInt(map['totalClosures'] ?? map['total_closures']),
      pendingReview: toInt(map['pendingReview'] ?? map['pending_review']),
      approved: toInt(map['approved']),
    );
  }
}

class ClosureProjectOption {
  final String value;
  final String label;

  const ClosureProjectOption({
    required this.value,
    required this.label,
  });

  factory ClosureProjectOption.fromMap(Map<String, dynamic> map) {
    final id = map['id'] ?? map['project_id'] ?? '';
    final idStr = id.toString().trim();
    final value = RegExp(r'^\d+$').hasMatch(idStr) ? 'to:$idStr' : idStr;
    final name = (map['project_name'] ?? map['name'] ?? 'Project')
        .toString()
        .trim();
    final code = (map['project_code'] ?? '').toString().trim();
    return ClosureProjectOption(
      value: value,
      label: code.isNotEmpty ? '$name ($code)' : name,
    );
  }
}

class ClosureItemRecord {
  final dynamic itemId;
  final String projectId;
  final String projectName;
  final dynamic teamOfficeProjectId;
  final String projectPhase;
  final String taskId;
  final String taskTitle;
  final String taskDescription;
  final double hoursSpent;

  const ClosureItemRecord({
    this.itemId,
    required this.projectId,
    required this.projectName,
    this.teamOfficeProjectId,
    required this.projectPhase,
    required this.taskId,
    required this.taskTitle,
    required this.taskDescription,
    required this.hoursSpent,
  });

  String get plainDescription =>
      formatClosureTaskText(taskDescription.isNotEmpty ? taskDescription : taskTitle);

  factory ClosureItemRecord.fromMap(Map<String, dynamic> map) {
    String pid = '';
    final topId = map['teamoffice_project_id'];
    final rawPid = map['project_id'];
    if (topId != null && topId.toString().trim().isNotEmpty) {
      pid = 'to:${topId.toString().trim()}';
    } else if (rawPid != null && rawPid.toString().trim().isNotEmpty) {
      final pStr = rawPid.toString().trim();
      if (pStr.startsWith('to:') || pStr.startsWith('pms:')) {
        pid = pStr;
      } else if (RegExp(r'^\d+$').hasMatch(pStr)) {
        pid = 'to:$pStr';
      } else {
        pid = pStr;
      }
    }

    return ClosureItemRecord(
      itemId: map['item_id'] ?? map['id'],
      projectId: pid,
      projectName: (map['project_name'] ?? '').toString().trim(),
      teamOfficeProjectId: topId,
      projectPhase: (map['project_phase'] ?? '').toString().trim(),
      taskId: (map['task_id'] ?? '').toString().trim(),
      taskTitle: (map['task_title'] ?? '').toString().trim(),
      taskDescription: (map['task_description'] ?? '').toString(),
      hoursSpent: double.tryParse('${map['hours_spent'] ?? 0}') ?? 0,
    );
  }
}

class ClosureLateStatus {
  final bool isInTime;
  final bool isLate;
  final bool isWaived;
  final String label;

  const ClosureLateStatus({
    required this.isInTime,
    required this.isLate,
    required this.isWaived,
    required this.label,
  });
}

class ClosureRecord {
  final dynamic id;
  final dynamic employeeId;
  final String employeeName;
  final String closureDateIso;
  final double totalHours;
  final String remarks;
  final String status;
  final bool isLate;
  final String createdAtIso;
  final String createdAtIst;
  final List<ClosureItemRecord> items;

  const ClosureRecord({
    required this.id,
    this.employeeId,
    required this.employeeName,
    required this.closureDateIso,
    required this.totalHours,
    required this.remarks,
    required this.status,
    required this.isLate,
    required this.createdAtIso,
    required this.createdAtIst,
    required this.items,
  });

  String get submissionTimestamp =>
      createdAtIst.isNotEmpty ? createdAtIst : createdAtIso;

  String get formattedClosureDate {
    final d = DateTime.tryParse(closureDateIso);
    if (d == null) return closureDateIso.isNotEmpty ? closureDateIso : '—';
    return DateFormat('dd/MM/yyyy').format(d);
  }

  String get formattedLongDate {
    final d = DateTime.tryParse(closureDateIso);
    if (d == null) return closureDateIso.isNotEmpty ? closureDateIso : '—';
    return DateFormat('EEEE, d MMMM yyyy').format(d);
  }

  String get formattedSubmittedTime {
    final val = submissionTimestamp;
    if (val.isEmpty) return '—';
    final istMatch = RegExp(r'^\d{4}-\d{2}-\d{2}\s+(\d{2}):(\d{2})').firstMatch(val);
    if (istMatch != null) {
      final hh = int.tryParse(istMatch.group(1)!) ?? 0;
      final mm = istMatch.group(2)!;
      final ampm = hh >= 12 ? 'PM' : 'AM';
      final h12 = hh % 12 == 0 ? 12 : hh % 12;
      return '${h12.toString().padLeft(2, '0')}:$mm $ampm';
    }
    final dt = DateTime.tryParse(val);
    if (dt == null) return '—';
    // Convert UTC to IST (+05:30)
    final ist = dt.toUtc().add(const Duration(hours: 5, minutes: 30));
    return DateFormat('hh:mm a').format(ist);
  }

  String get formattedSubmittedDate {
    final val = submissionTimestamp;
    if (val.isEmpty) return '—';
    final match = RegExp(r'^(\d{4})-(\d{2})-(\d{2})').firstMatch(val);
    if (match != null && !val.contains('T')) {
      return '${match.group(3)}/${match.group(2)}/${match.group(1)}';
    }
    final dt = DateTime.tryParse(val);
    if (dt == null) return '—';
    final ist = dt.toUtc().add(const Duration(hours: 5, minutes: 30));
    return DateFormat('dd/MM/yyyy').format(ist);
  }

  String get initials {
    final parts = employeeName
        .trim()
        .split(RegExp(r'\s+'))
        .where((p) => p.isNotEmpty)
        .toList();
    if (parts.isEmpty) return 'EM';
    if (parts.length == 1) return parts[0][0].toUpperCase();
    return '${parts[0][0]}${parts[1][0]}'.toUpperCase();
  }

  String get totalHoursLabel {
    if (totalHours == totalHours.roundToDouble()) {
      return '${totalHours.toInt()} hrs';
    }
    return '${totalHours.toStringAsFixed(1)} hrs';
  }

  factory ClosureRecord.fromMap(Map<String, dynamic> map) {
    final rawItems = map['items'];
    final parsedItems = <ClosureItemRecord>[];
    if (rawItems is List) {
      for (final item in rawItems) {
        if (item is Map<String, dynamic>) {
          parsedItems.add(ClosureItemRecord.fromMap(item));
        } else if (item is Map) {
          parsedItems.add(
            ClosureItemRecord.fromMap(Map<String, dynamic>.from(item)),
          );
        }
      }
    }

    return ClosureRecord(
      id: map['closure_id'] ?? map['id'],
      employeeId: map['employee_id'],
      employeeName:
          (map['employee_name'] ?? map['full_name'] ?? 'Employee').toString().trim(),
      closureDateIso: normalizeIsoDate(map['closure_date']),
      totalHours: double.tryParse('${map['total_hours'] ?? 0}') ?? 0,
      remarks: (map['remarks'] ?? '').toString().trim(),
      status: (map['status'] ?? 'Submitted').toString().trim(),
      isLate: map['is_late'] == true || map['is_late'] == 1,
      createdAtIso: (map['created_at'] ?? '').toString().trim(),
      createdAtIst: (map['created_at_ist'] ?? '').toString().trim(),
      items: parsedItems,
    );
  }
}

/// Checks if a closure was submitted by next calendar day (D + 1) 09:00 AM IST.
bool isClosureSubmittedInTime(String closureDateIso, String submittedVal) {
  if (closureDateIso.isEmpty || submittedVal.isEmpty) return false;
  final parts = closureDateIso.split('-');
  if (parts.length != 3) return false;
  final y = int.tryParse(parts[0]);
  final m = int.tryParse(parts[1]);
  final d = int.tryParse(parts[2]);
  if (y == null || m == null || d == null) return false;

  final istMatch = RegExp(
    r'^(\d{4})-(\d{2})-(\d{2})\s+(\d{2}):(\d{2})(?::(\d{2}))?',
  ).firstMatch(submittedVal);
  if (istMatch != null) {
    final deadline = DateTime.utc(y, m, d + 1, 9, 0, 0);
    final sub = DateTime.utc(
      int.parse(istMatch.group(1)!),
      int.parse(istMatch.group(2)!),
      int.parse(istMatch.group(3)!),
      int.parse(istMatch.group(4)!),
      int.parse(istMatch.group(5)!),
      int.tryParse(istMatch.group(6) ?? '0') ?? 0,
    );
    return !sub.isAfter(deadline);
  }

  // 09:00 AM IST = 03:30:00 UTC
  final deadlineUtc = DateTime.utc(y, m, d + 1, 3, 30, 0);
  final dt = DateTime.tryParse(submittedVal);
  if (dt == null) return false;
  return !dt.toUtc().isAfter(deadlineUtc);
}

ClosureLateStatus computeClosureLateStatus(
  ClosureRecord closure,
  List<ClosureRecord> allClosures,
) {
  final val = closure.submissionTimestamp;
  if (val.isEmpty) {
    return const ClosureLateStatus(
      isInTime: false,
      isLate: false,
      isWaived: false,
      label: '—',
    );
  }

  if (isClosureSubmittedInTime(closure.closureDateIso, val)) {
    return const ClosureLateStatus(
      isInTime: true,
      isLate: false,
      isWaived: false,
      label: 'In Time',
    );
  }

  final monthKey =
      closure.closureDateIso.length >= 7 ? closure.closureDateIso.substring(0, 7) : '';
  if (monthKey.isEmpty || allClosures.isEmpty) {
    return const ClosureLateStatus(
      isInTime: false,
      isLate: true,
      isWaived: false,
      label: 'Late',
    );
  }

  final empMonthClosures = allClosures.where((c) {
    if (!c.closureDateIso.startsWith(monthKey)) return false;
    if (closure.employeeId != null && c.employeeId != null) {
      return c.employeeId == closure.employeeId;
    }
    return c.employeeName.toLowerCase() == closure.employeeName.toLowerCase();
  }).toList()
    ..sort((a, b) {
      final dc = a.closureDateIso.compareTo(b.closureDateIso);
      if (dc != 0) return dc;
      return a.createdAtIso.compareTo(b.createdAtIso);
    });

  var lateOrder = 0;
  var thisLateOrder = 0;
  for (final c in empMonthClosures) {
    if (!isClosureSubmittedInTime(c.closureDateIso, c.submissionTimestamp)) {
      lateOrder++;
      if ((c.id != null && closure.id != null && c.id == closure.id) ||
          (c.closureDateIso == closure.closureDateIso &&
              c.submissionTimestamp == val)) {
        thisLateOrder = lateOrder;
        break;
      }
    }
  }

  if (thisLateOrder > 0 && thisLateOrder <= 3) {
    return ClosureLateStatus(
      isInTime: false,
      isLate: true,
      isWaived: true,
      label: 'Late (Waived $thisLateOrder/3)',
    );
  }

  return const ClosureLateStatus(
    isInTime: false,
    isLate: true,
    isWaived: false,
    label: 'Late',
  );
}

String formatClosureTaskText(String? raw) {
  if (raw == null || raw.isEmpty) return '';
  var text = raw
      .replaceAll(RegExp(r'<br\s*/?>', caseSensitive: false), '\n')
      .replaceAll(RegExp(r'</p>', caseSensitive: false), '\n')
      .replaceAll(RegExp(r'</div>', caseSensitive: false), '\n')
      .replaceAll(RegExp(r'</li>', caseSensitive: false), '\n')
      .replaceAll(RegExp(r'<li[^>]*>', caseSensitive: false), '• ')
      .replaceAll(RegExp(r'<[^>]*>'), '')
      .replaceAll('&nbsp;', ' ')
      .replaceAll('&amp;', '&')
      .replaceAll('&lt;', '<')
      .replaceAll('&gt;', '>')
      .replaceAll('&quot;', '"');

  text = text.replaceAll('\r\n', '\n').replaceAll('\r', '\n');
  final lines = text
      .split('\n')
      .map((l) => l.trim().replaceAll(RegExp(r'[ \t]+'), ' '))
      .where((l) => l.isNotEmpty)
      .toList();
  return lines.join('\n');
}
