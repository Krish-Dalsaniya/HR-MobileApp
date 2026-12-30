import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

enum RegularizationType {
  onDuty,
  waiver,
  regularization,
  outOfOffice,
}

extension RegularizationTypeExt on RegularizationType {
  String get apiValue {
    switch (this) {
      case RegularizationType.onDuty:
        return 'On Duty';
      case RegularizationType.waiver:
        return 'Waiver';
      case RegularizationType.regularization:
        return 'Regularization';
      case RegularizationType.outOfOffice:
        return 'Out of Office';
    }
  }

  Color get bgColor {
    switch (this) {
      case RegularizationType.onDuty:
        return const Color(0xFFDBEAFE);
      case RegularizationType.waiver:
        return const Color(0xFFEDE9FE);
      case RegularizationType.regularization:
        return const Color(0xFFE0E7FF);
      case RegularizationType.outOfOffice:
        return const Color(0xFFCCFBF1);
    }
  }

  Color get textColor {
    switch (this) {
      case RegularizationType.onDuty:
        return const Color(0xFF1D4ED8);
      case RegularizationType.waiver:
        return const Color(0xFF6D28D9);
      case RegularizationType.regularization:
        return const Color(0xFF4338CA);
      case RegularizationType.outOfOffice:
        return const Color(0xFF0F766E);
    }
  }
}

RegularizationType parseRegularizationType(String? raw) {
  final t = (raw ?? '').trim().toLowerCase();
  if (t.contains('duty')) return RegularizationType.onDuty;
  if (t.contains('waiver') || t.contains('short break')) {
    return RegularizationType.waiver;
  }
  if (t.contains('out of office') || t.contains('out_of_office')) {
    return RegularizationType.outOfOffice;
  }
  return RegularizationType.regularization;
}

class RegularizationRecord {
  final dynamic id;
  final String employeeName;
  final String employeeEmail;
  final RegularizationType type;
  final String requestDateIso;
  final String? endDateIso;
  final String timeFrom;
  final String timeTo;
  final String reason;
  final String assignedBy;
  final String status;
  final String rejectionReason;
  final String reviewedByName;
  final String submittedIso;
  final String startDestination;
  final String finalDestination;
  final String journeyStatus;
  final String journeyStartedAt;
  final String journeyEndedAt;
  final String startAddress;
  final String endAddress;
  final double? startLat;
  final double? startLng;
  final double? endLat;
  final double? endLng;
  final List<Map<String, double>> journeyBreadcrumbs;
  final double? distanceKm;
  final double? reimbursementAmount;

  const RegularizationRecord({
    required this.id,
    required this.employeeName,
    required this.employeeEmail,
    required this.type,
    required this.requestDateIso,
    this.endDateIso,
    required this.timeFrom,
    required this.timeTo,
    required this.reason,
    required this.assignedBy,
    required this.status,
    required this.rejectionReason,
    required this.reviewedByName,
    required this.submittedIso,
    this.startDestination = '',
    this.finalDestination = '',
    this.journeyStatus = 'Completed',
    this.journeyStartedAt = '',
    this.journeyEndedAt = '',
    this.startAddress = '',
    this.endAddress = '',
    this.startLat,
    this.startLng,
    this.endLat,
    this.endLng,
    this.journeyBreadcrumbs = const [],
    this.distanceKm,
    this.reimbursementAmount,
  });

  bool get hasGpsCoordinates =>
      (startLat != null && startLng != null) ||
      (endLat != null && endLng != null) ||
      journeyBreadcrumbs.isNotEmpty;

  bool get isPending => status.toLowerCase() == 'pending';
  bool get isApproved => status.toLowerCase() == 'approved';
  bool get isRejected => status.toLowerCase() == 'rejected';
  bool get isOutOfOffice => type == RegularizationType.outOfOffice;
  bool get isOnDuty => type == RegularizationType.onDuty;
  bool get isPlannedJourney =>
      isOutOfOffice && journeyStatus.toLowerCase() == 'planned';
  bool get isInProgressJourney =>
      isOutOfOffice && journeyStatus.toLowerCase() == 'in progress';

  String get initials {
    final parts = employeeName
        .trim()
        .split(RegExp(r'\s+'))
        .where((p) => p.isNotEmpty)
        .toList();
    if (parts.isEmpty) return '?';
    if (parts.length == 1) return parts[0][0].toUpperCase();
    return '${parts[0][0]}${parts[1][0]}'.toUpperCase();
  }

  String get timeRangeLabel {
    if (isOutOfOffice && timeFrom == '--:--') return 'Not Started';
    if (isOutOfOffice && timeTo == '--:--') return '$timeFrom - In Progress';
    return '$timeFrom - $timeTo';
  }

  String get totalHoursLabel {
    final fParts = timeFrom.split(':');
    final tParts = timeTo.split(':');
    if (fParts.length < 2 || tParts.length < 2) return '-';
    final fh = int.tryParse(fParts[0]);
    final fm = int.tryParse(fParts[1]);
    final th = int.tryParse(tParts[0]);
    final tm = int.tryParse(tParts[1]);
    if (fh == null || fm == null || th == null || tm == null) return '-';
    final diff = (th * 60 + tm) - (fh * 60 + fm);
    if (diff <= 0) return '-';
    final hrs = diff ~/ 60;
    final mins = diff % 60;
    return '${hrs}h ${mins}m';
  }

  String get formattedDate {
    final d1 = DateTime.tryParse(requestDateIso);
    final s1 = d1 != null ? DateFormat('d MMM yyyy').format(d1) : requestDateIso;
    if (isOnDuty && endDateIso != null && endDateIso!.isNotEmpty && endDateIso != requestDateIso) {
      final d2 = DateTime.tryParse(endDateIso!);
      final s2 = d2 != null ? DateFormat('d MMM yyyy').format(d2) : endDateIso!;
      return '$s1 - $s2';
    }
    return s1;
  }

  String get formattedSubmittedDate {
    final d = DateTime.tryParse(submittedIso);
    if (d == null) return submittedIso.isNotEmpty ? submittedIso : '-';
    return DateFormat('dd/MM/yyyy').format(d);
  }

  bool coversDate(DateTime day) {
    final s = DateTime.tryParse(requestDateIso);
    if (s == null) return false;
    final e = (endDateIso != null && endDateIso!.isNotEmpty)
        ? DateTime.tryParse(endDateIso!) ?? s
        : s;
    final target = DateTime(day.year, day.month, day.day);
    final start = DateTime(s.year, s.month, s.day);
    final end = DateTime(e.year, e.month, e.day);
    return !target.isBefore(start) && !target.isAfter(end);
  }

  factory RegularizationRecord.fromMap(Map<String, dynamic> map) {
    String cleanDate(dynamic raw) {
      if (raw == null) return '';
      final s = raw.toString().trim();
      if (s.isEmpty || s.toLowerCase() == 'null') return '';
      if (RegExp(r'^\d{4}-\d{2}-\d{2}').hasMatch(s)) return s.substring(0, 10);
      final parsed = DateTime.tryParse(s);
      if (parsed != null) return DateFormat('yyyy-MM-dd').format(parsed.toLocal());
      return '';
    }

    String cleanTime(dynamic raw) {
      if (raw == null) return '--:--';
      final s = raw.toString().trim();
      if (s.isEmpty || s.toLowerCase() == 'null') return '--:--';
      return s.length >= 5 ? s.substring(0, 5) : s;
    }

    return RegularizationRecord(
      id: map['id'],
      employeeName: (map['employee_name'] ?? map['full_name'] ?? 'Employee')
          .toString()
          .trim(),
      employeeEmail: (map['employee_email'] ?? '').toString().trim(),
      type: parseRegularizationType(map['request_type']?.toString()),
      requestDateIso: cleanDate(map['request_date'] ?? map['date']),
      endDateIso: cleanDate(map['end_date']),
      timeFrom: cleanTime(map['time_from']),
      timeTo: cleanTime(map['time_to']),
      reason: (map['reason'] ?? '-').toString().trim(),
      assignedBy: (map['assigned_by'] ?? '').toString().trim(),
      status: (map['status'] ?? 'Pending').toString().trim(),
      rejectionReason: (map['rejection_reason'] ?? '').toString().trim(),
      reviewedByName: (map['reviewed_by_name'] ?? '').toString().trim(),
      submittedIso: cleanDate(map['created_at'] ?? map['submitted_at']),
      startDestination: (map['start_destination'] ?? '').toString().trim(),
      finalDestination: (map['final_destination'] ?? '').toString().trim(),
      journeyStatus: (map['journey_status'] ?? 'Completed').toString().trim(),
      journeyStartedAt: (map['journey_started_at'] ?? '').toString().trim(),
      journeyEndedAt: (map['journey_ended_at'] ?? '').toString().trim(),
      startAddress: (map['start_address'] ?? '').toString().trim(),
      endAddress: (map['end_address'] ?? '').toString().trim(),
      startLat: map['start_lat'] != null
          ? double.tryParse(map['start_lat'].toString())
          : null,
      startLng: map['start_lng'] != null
          ? double.tryParse(map['start_lng'].toString())
          : null,
      endLat: map['end_lat'] != null
          ? double.tryParse(map['end_lat'].toString())
          : null,
      endLng: map['end_lng'] != null
          ? double.tryParse(map['end_lng'].toString())
          : null,
      journeyBreadcrumbs: (map['journey_breadcrumbs'] is List)
          ? (map['journey_breadcrumbs'] as List)
              .whereType<Map>()
              .map((p) {
                final lat = double.tryParse(p['lat']?.toString() ?? '');
                final lng = double.tryParse(p['lng']?.toString() ?? '');
                if (lat == null || lng == null) return null;
                return {'lat': lat, 'lng': lng};
              })
              .whereType<Map<String, double>>()
              .toList()
          : const [],
      distanceKm: map['distance_km'] != null
          ? double.tryParse(map['distance_km'].toString())
          : null,
      reimbursementAmount: map['reimbursement_amount'] != null
          ? double.tryParse(map['reimbursement_amount'].toString())
          : null,
    );
  }
}
