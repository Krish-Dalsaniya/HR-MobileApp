import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

enum HolidayType {
  national,
  festival,
  company,
}

extension HolidayTypeExt on HolidayType {
  String get apiValue {
    switch (this) {
      case HolidayType.national:
        return 'NATIONAL';
      case HolidayType.festival:
        return 'FESTIVAL';
      case HolidayType.company:
        return 'COMPANY';
    }
  }

  String get displayLabel {
    switch (this) {
      case HolidayType.national:
        return 'National';
      case HolidayType.festival:
        return 'Festival';
      case HolidayType.company:
        return 'Company';
    }
  }

  Color get bgColor {
    switch (this) {
      case HolidayType.national:
        return const Color(0xFFFEF2F2);
      case HolidayType.festival:
        return const Color(0xFFEEF2FF);
      case HolidayType.company:
        return const Color(0xFFFFFBEB);
    }
  }

  Color get accentColor {
    switch (this) {
      case HolidayType.national:
        return const Color(0xFFEF4444);
      case HolidayType.festival:
        return const Color(0xFF6366F1);
      case HolidayType.company:
        return const Color(0xFFF59E0B);
    }
  }
}

HolidayType parseHolidayType(String? raw) {
  final t = (raw ?? '').trim().toUpperCase();
  if (t == 'FESTIVAL') return HolidayType.festival;
  if (t == 'COMPANY') return HolidayType.company;
  return HolidayType.national;
}

class HolidayRecord {
  final dynamic id;
  final String name;
  final String dateIso;
  final HolidayType type;

  const HolidayRecord({
    required this.id,
    required this.name,
    required this.dateIso,
    required this.type,
  });

  DateTime? get date => DateTime.tryParse(dateIso);

  String get weekdayShort {
    final d = date;
    return d != null ? DateFormat('EEE').format(d) : '';
  }

  String get dayPadded {
    final d = date;
    return d != null ? d.day.toString().padLeft(2, '0') : '--';
  }

  String get monthYearUpper {
    final d = date;
    return d != null
        ? DateFormat('MMMM yyyy').format(d).toUpperCase()
        : 'HOLIDAYS';
  }

  factory HolidayRecord.fromMap(Map<String, dynamic> map) {
    final rawDate = map['date'] ?? map['holiday_date'] ?? map['date_str'];
    final dateIso = _parseHolidayDateIso(rawDate);
    final rawName =
        (map['name'] ?? map['holiday_name'] ?? map['title'] ?? 'Holiday')
            .toString()
            .trim();
    return HolidayRecord(
      id: map['holiday_id'] ?? map['id'],
      name: rawName.isNotEmpty ? rawName : 'Holiday',
      dateIso: dateIso,
      type: parseHolidayType(map['type']?.toString()),
    );
  }
}

String _parseHolidayDateIso(dynamic raw) {
  if (raw == null) return '';
  final s = raw.toString().trim();
  if (s.isEmpty) return '';
  if (s.contains('T')) {
    final parsed = DateTime.tryParse(s);
    if (parsed != null) {
      final local = parsed.isUtc ? parsed.toLocal() : parsed;
      return DateFormat('yyyy-MM-dd').format(local);
    }
  }
  if (RegExp(r'^\d{4}-\d{2}-\d{2}').hasMatch(s)) {
    return s.substring(0, 10);
  }
  final parsed = DateTime.tryParse(s);
  if (parsed != null) {
    return DateFormat('yyyy-MM-dd').format(parsed);
  }
  return s.length >= 10 ? s.substring(0, 10) : s;
}
