import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import 'package:provider/provider.dart';
import '../config/api_config.dart';
import '../models/attendance_models.dart';
import '../providers/auth_provider.dart';
import '../services/api_client.dart';
import '../theme/app_theme.dart';
import 'daily_log_detail_dialog.dart';

enum _EmployeeAttendanceTab { punchLog, calendar }

class EmployeeAttendanceView extends StatefulWidget {
  final ApiClient? apiClient;
  final DateTime? initialDate;

  const EmployeeAttendanceView({
    super.key,
    this.apiClient,
    this.initialDate,
  });

  @override
  State<EmployeeAttendanceView> createState() => _EmployeeAttendanceViewState();
}

class _EmployeeAttendanceViewState extends State<EmployeeAttendanceView> {
  late final ApiClient _api;
  late DateTime _now;
  late DateTime _selectedMonth;
  late DateTime _selectedDay;

  _EmployeeAttendanceTab _activeTab = _EmployeeAttendanceTab.punchLog;
  bool _isLoading = true;
  String? _error;

  Map<String, AttendanceLogEntry> _logsByDate = {};
  Set<String> _holidayDates = {};
  Map<String, String> _holidayNames = {};

  @override
  void initState() {
    super.initState();
    _api = widget.apiClient ?? ApiClient();
    _now = widget.initialDate ?? DateTime.now();
    _selectedMonth = DateTime(_now.year, _now.month, 1);
    _selectedDay = DateTime(_now.year, _now.month, _now.day);
    _loadMonthAttendance();
  }

  String _fmtIso(DateTime d) => DateFormat('yyyy-MM-dd').format(d);

  Future<void> _loadMonthAttendance() async {
    setState(() {
      _isLoading = true;
      _error = null;
    });

    final start = DateTime(_selectedMonth.year, _selectedMonth.month, 1);
    final end = DateTime(_selectedMonth.year, _selectedMonth.month + 1, 0);

    try {
      final results = await Future.wait([
        _api.get(
          ApiConfig.myTeamOfficeMonthlyAttendance,
          queryParams: {
            'start_date': _fmtIso(start),
            'end_date': _fmtIso(end),
            'include_absent': 'true',
          },
        ),
        _api.get(ApiConfig.holidays).catchError((_) => []),
      ]);

      if (!mounted) return;

      final rows = extractMapList(results[0]);
      final holidays = extractMapList(results[1]);

      final byDate = <String, AttendanceLogEntry>{};
      for (final r in rows) {
        final entry = AttendanceLogEntry.fromMap(r);
        if (entry.dateIso.isNotEmpty) {
          byDate[entry.dateIso] = entry;
        }
      }

      final holDates = <String>{};
      final holNames = <String, String>{};
      for (final h in holidays) {
        final iso = normalizeIsoDate(
          h['holiday_date'] ?? h['date'] ?? h['date_str'],
        );
        if (iso.isNotEmpty) {
          holDates.add(iso);
          holNames[iso] =
              (h['holiday_name'] ?? h['name'] ?? 'Holiday').toString();
        }
      }

      setState(() {
        _logsByDate = byDate;
        _holidayDates = holDates;
        _holidayNames = holNames;
        _isLoading = false;
      });
    } catch (e) {
      if (mounted) {
        setState(() {
          _error = e.toString();
          _isLoading = false;
        });
      }
    }
  }

  void _changeMonth(int delta) {
    setState(() {
      _selectedMonth =
          DateTime(_selectedMonth.year, _selectedMonth.month + delta, 1);
    });
    _loadMonthAttendance();
  }

  void _jumpToToday() {
    setState(() {
      _selectedMonth = DateTime(_now.year, _now.month, 1);
      _selectedDay = DateTime(_now.year, _now.month, _now.day);
    });
    _loadMonthAttendance();
  }

  AttendanceLogEntry _entryForDate(DateTime date, AuthProvider auth) {
    final iso = _fmtIso(date);
    final existing = _logsByDate[iso];
    if (existing != null) return existing;

    final todayOnly = DateTime(_now.year, _now.month, _now.day);
    final isSunday = date.weekday == DateTime.sunday;
    final isHoliday = _holidayDates.contains(iso);
    final isFuture = date.isAfter(todayOnly);

    final fallback = isHoliday || isSunday
        ? AttendanceCode.off
        : (isFuture ? AttendanceCode.future : AttendanceCode.absent);

    return AttendanceLogEntry.synthetic(
      employee: AttendanceEmployee(
        key: 'self',
        code: auth.employeeId?.toString() ?? '-',
        name: auth.userName,
        company: '',
        department: '',
      ),
      dateIso: iso,
      statusCode: fallback,
    );
  }

  List<DateTime> _punchLogDatesForMonth() {
    final daysInMonth =
        DateUtils.getDaysInMonth(_selectedMonth.year, _selectedMonth.month);
    final todayOnly = DateTime(_now.year, _now.month, _now.day);
    final list = <DateTime>[];
    for (int d = daysInMonth; d >= 1; d--) {
      final date = DateTime(_selectedMonth.year, _selectedMonth.month, d);
      if (!date.isAfter(todayOnly) || _logsByDate.containsKey(_fmtIso(date))) {
        list.add(date);
      }
    }
    return list;
  }

  @override
  Widget build(BuildContext context) {
    final auth = context.watch<AuthProvider>();
    final isCalendar = _activeTab == _EmployeeAttendanceTab.calendar;
    final dates = _punchLogDatesForMonth();

    int presentCount = 0;
    int lateCount = 0;
    int halfDayCount = 0;
    int absentCount = 0;
    for (final d in dates) {
      final entry = _entryForDate(d, auth);
      switch (entry.statusCode) {
        case AttendanceCode.present:
          presentCount++;
        case AttendanceCode.late:
          lateCount++;
        case AttendanceCode.halfDay:
          halfDayCount++;
        case AttendanceCode.absent:
          absentCount++;
        case AttendanceCode.unknown:
        case AttendanceCode.leave:
        case AttendanceCode.off:
        case AttendanceCode.future:
          break;
      }
    }

    return RefreshIndicator(
      onRefresh: _loadMonthAttendance,
      child: ListView(
        padding: const EdgeInsets.fromLTRB(16, 14, 16, 28),
        children: [
          // Header
          const Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Padding(
                padding: EdgeInsets.only(top: 2),
                child: Icon(
                  Icons.access_time_rounded,
                  size: 26,
                  color: AppTheme.textPrimary,
                ),
              ),
              SizedBox(width: 10),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      'My Attendance',
                      style: TextStyle(
                        fontSize: 21,
                        fontWeight: FontWeight.w800,
                        color: AppTheme.textPrimary,
                        letterSpacing: -0.4,
                      ),
                    ),
                    SizedBox(height: 2),
                    Text(
                      'View your daily punch-in/punch-out timings and monthly attendance calendar',
                      style: TextStyle(
                        fontSize: 12.5,
                        color: AppTheme.textSecondary,
                      ),
                    ),
                  ],
                ),
              ),
            ],
          ),
          const SizedBox(height: 14),

          // Month Navigator + Today pill
          Container(
            padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 4),
            decoration: BoxDecoration(
              color: Colors.white,
              borderRadius: BorderRadius.circular(16),
              border: Border.all(color: AppTheme.borderColor),
            ),
            child: Row(
              children: [
                IconButton(
                  onPressed: () => _changeMonth(-1),
                  icon: const Icon(Icons.chevron_left_rounded, size: 22),
                  tooltip: 'Previous Month',
                ),
                Expanded(
                  child: Row(
                    mainAxisAlignment: MainAxisAlignment.center,
                    children: [
                      const Icon(
                        Icons.calendar_today_outlined,
                        size: 15,
                        color: AppTheme.textPrimary,
                      ),
                      const SizedBox(width: 7),
                      Flexible(
                        child: Text(
                          DateFormat('MMMM yyyy').format(_selectedMonth),
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          style: const TextStyle(
                            fontSize: 14.5,
                            fontWeight: FontWeight.w700,
                            color: AppTheme.textPrimary,
                          ),
                        ),
                      ),
                    ],
                  ),
                ),
                TextButton(
                  onPressed: _jumpToToday,
                  style: TextButton.styleFrom(
                    padding: const EdgeInsets.symmetric(
                      horizontal: 10,
                      vertical: 6,
                    ),
                    minimumSize: Size.zero,
                    backgroundColor: const Color(0xFFF1F5F9),
                    shape: RoundedRectangleBorder(
                      borderRadius: BorderRadius.circular(12),
                    ),
                  ),
                  child: const Text(
                    'Today',
                    style: TextStyle(
                      fontSize: 12,
                      fontWeight: FontWeight.w700,
                      color: AppTheme.textPrimary,
                    ),
                  ),
                ),
                IconButton(
                  onPressed: () => _changeMonth(1),
                  icon: const Icon(Icons.chevron_right_rounded, size: 22),
                  tooltip: 'Next Month',
                ),
              ],
            ),
          ),
          const SizedBox(height: 12),

          // Segmented Tab Switcher (Daily Punch Log | Calendar View)
          Container(
            padding: const EdgeInsets.all(4),
            decoration: BoxDecoration(
              color: Colors.white,
              borderRadius: BorderRadius.circular(24),
              border: Border.all(color: AppTheme.borderColor),
            ),
            child: Row(
              children: [
                Expanded(
                  child: _EmpSegmentButton(
                    icon: Icons.list_alt_rounded,
                    label: 'Daily Punch Log',
                    isActive: !isCalendar,
                    onTap: () => setState(
                      () => _activeTab = _EmployeeAttendanceTab.punchLog,
                    ),
                  ),
                ),
                Expanded(
                  child: _EmpSegmentButton(
                    icon: Icons.calendar_today_outlined,
                    label: 'Calendar View',
                    isActive: isCalendar,
                    onTap: () => setState(
                      () => _activeTab = _EmployeeAttendanceTab.calendar,
                    ),
                  ),
                ),
              ],
            ),
          ),
          const SizedBox(height: 12),

          // Monthly summary pills
          Row(
            children: [
              _MiniSummaryTile(
                label: 'Present',
                count: presentCount,
                bg: const Color(0xFFECFDF5),
                fg: const Color(0xFF047857),
              ),
              const SizedBox(width: 8),
              _MiniSummaryTile(
                label: 'Late',
                count: lateCount,
                bg: const Color(0xFFFEF3C7),
                fg: const Color(0xFFB45309),
              ),
              const SizedBox(width: 8),
              _MiniSummaryTile(
                label: 'Half Day',
                count: halfDayCount,
                bg: const Color(0xFFE0F2FE),
                fg: const Color(0xFF0369A1),
              ),
              const SizedBox(width: 8),
              _MiniSummaryTile(
                label: 'Absent',
                count: absentCount,
                bg: const Color(0xFFFFE4E6),
                fg: const Color(0xFFE11D48),
              ),
            ],
          ),
          const SizedBox(height: 12),

          if (_isLoading)
            const Padding(
              padding: EdgeInsets.all(40),
              child: Center(child: CircularProgressIndicator()),
            )
          else if (_error != null)
            Card(
              child: Padding(
                padding: const EdgeInsets.all(20),
                child: Column(
                  children: [
                    Text(_error!, textAlign: TextAlign.center),
                    const SizedBox(height: 12),
                    OutlinedButton.icon(
                      onPressed: _loadMonthAttendance,
                      icon: const Icon(Icons.refresh_rounded, size: 16),
                      label: const Text('Retry'),
                    ),
                  ],
                ),
              ),
            )
          else if (!isCalendar)
            _buildPunchLogList(dates, auth)
          else
            _buildCalendarView(auth),
        ],
      ),
    );
  }

  Widget _buildPunchLogList(List<DateTime> dates, AuthProvider auth) {
    if (dates.isEmpty) {
      return const Card(
        child: Padding(
          padding: EdgeInsets.all(28),
          child: Center(
            child: Text(
              'No attendance records for this month.',
              style: TextStyle(color: AppTheme.textSecondary),
            ),
          ),
        ),
      );
    }

    return Column(
      children: dates.map((d) {
        final entry = _entryForDate(d, auth);
        final badge = _employeeBadgeStyle(entry.statusCode, isSunday: d.weekday == DateTime.sunday);
        final dateLabel = DateFormat('EEE, dd MMM, yyyy').format(d);

        return Padding(
          padding: const EdgeInsets.only(bottom: 10),
          child: Material(
            color: Colors.white,
            borderRadius: BorderRadius.circular(18),
            child: InkWell(
              onTap: () => showDailyLogDetailDialog(context, entry),
              borderRadius: BorderRadius.circular(18),
              child: Container(
                padding: const EdgeInsets.all(14),
                decoration: BoxDecoration(
                  borderRadius: BorderRadius.circular(18),
                  border: Border.all(color: AppTheme.borderColor),
                ),
                child: Column(
                  children: [
                    Row(
                      children: [
                        Expanded(
                          child: Text(
                            dateLabel,
                            style: const TextStyle(
                              fontSize: 14.5,
                              fontWeight: FontWeight.w700,
                              color: AppTheme.textPrimary,
                            ),
                          ),
                        ),
                        Container(
                          padding: const EdgeInsets.symmetric(
                            horizontal: 10,
                            vertical: 4,
                          ),
                          decoration: BoxDecoration(
                            color: badge.bgColor,
                            borderRadius: BorderRadius.circular(12),
                          ),
                          child: Text(
                            badge.fullLabel,
                            style: TextStyle(
                              fontSize: 11,
                              fontWeight: FontWeight.w800,
                              color: badge.textColor,
                            ),
                          ),
                        ),
                        const SizedBox(width: 4),
                        const Icon(
                          Icons.chevron_right_rounded,
                          size: 20,
                          color: Color(0xFF94A3B8),
                        ),
                      ],
                    ),
                    const SizedBox(height: 10),
                    Container(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 12,
                        vertical: 9,
                      ),
                      decoration: BoxDecoration(
                        color: const Color(0xFFF8FAFC),
                        borderRadius: BorderRadius.circular(12),
                      ),
                      child: Row(
                        children: [
                          _PunchStatItem(
                            icon: Icons.login_rounded,
                            iconColor: const Color(0xFF059669),
                            label: 'In',
                            value: entry.clockIn,
                          ),
                          _PunchStatItem(
                            icon: Icons.logout_rounded,
                            iconColor: const Color(0xFFDC2626),
                            label: 'Out',
                            value: entry.clockOut,
                          ),
                          _PunchStatItem(
                            icon: Icons.access_time_rounded,
                            iconColor: const Color(0xFF475569),
                            label: 'Hrs',
                            value: entry.workHours,
                          ),
                          _PunchStatItem(
                            icon: Icons.schedule_rounded,
                            iconColor: entry.hasNonZeroLate
                                ? const Color(0xFFD97706)
                                : const Color(0xFF94A3B8),
                            label: 'Late',
                            value: entry.late,
                            valueColor: entry.hasNonZeroLate
                                ? const Color(0xFFD97706)
                                : AppTheme.textSecondary,
                          ),
                        ],
                      ),
                    ),
                  ],
                ),
              ),
            ),
          ),
        );
      }).toList(),
    );
  }

  Widget _buildCalendarView(AuthProvider auth) {
    final firstOfMonth = DateTime(_selectedMonth.year, _selectedMonth.month, 1);
    final daysInMonth =
        DateUtils.getDaysInMonth(_selectedMonth.year, _selectedMonth.month);
    final leadingEmpty = firstOfMonth.weekday % 7;
    final totalCells = ((leadingEmpty + daysInMonth + 6) ~/ 7) * 7;
    final gridStart = firstOfMonth.subtract(Duration(days: leadingEmpty));

    final selectedEntry = _entryForDate(_selectedDay, auth);
    final selectedBadge = _employeeBadgeStyle(
      selectedEntry.statusCode,
      isSunday: _selectedDay.weekday == DateTime.sunday,
    );

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        // Legend Wrap
        const Wrap(
          spacing: 10,
          runSpacing: 6,
          crossAxisAlignment: WrapCrossAlignment.center,
          children: [
            _CalLegendItem(
              code: 'P',
              label: 'Present',
              bg: Color(0xFFDCFCE7),
              fg: Color(0xFF15803D),
            ),
            _CalLegendItem(
              code: 'LATE',
              label: 'Late',
              bg: Color(0xFFFEF3C7),
              fg: Color(0xFFB45309),
            ),
            _CalLegendItem(
              code: 'HD',
              label: 'Half Day',
              bg: Color(0xFFE0F2FE),
              fg: Color(0xFF0369A1),
            ),
            _CalLegendItem(
              code: 'A',
              label: 'Absent',
              bg: Color(0xFFFFE4E6),
              fg: Color(0xFFE11D48),
            ),
            _CalLegendItem(
              code: 'L',
              label: 'Leave',
              bg: Color(0xFFEDE9FE),
              fg: Color(0xFF6D28D9),
            ),
            _CalLegendItem(
              code: 'H',
              label: 'Holiday',
              bg: Color(0xFFE0E7FF),
              fg: Color(0xFF4338CA),
            ),
          ],
        ),
        const SizedBox(height: 10),

        // Month Calendar Card
        Container(
          decoration: BoxDecoration(
            color: Colors.white,
            borderRadius: BorderRadius.circular(18),
            border: Border.all(color: AppTheme.borderColor),
          ),
          clipBehavior: Clip.antiAlias,
          child: Column(
            children: [
              Container(
                padding: const EdgeInsets.symmetric(vertical: 9),
                decoration: const BoxDecoration(
                  color: Color(0xFFF8FAFC),
                  border: Border(bottom: BorderSide(color: AppTheme.borderColor)),
                ),
                child: const Row(
                  children: [
                    _CalWeekday('SUN', isSunday: true),
                    _CalWeekday('MON'),
                    _CalWeekday('TUE'),
                    _CalWeekday('WED'),
                    _CalWeekday('THU'),
                    _CalWeekday('FRI'),
                    _CalWeekday('SAT'),
                  ],
                ),
              ),
              for (int w = 0; w < totalCells ~/ 7; w++)
                IntrinsicHeight(
                  child: Row(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      for (int d = 0; d < 7; d++)
                        _buildCalCell(
                          gridStart.add(Duration(days: w * 7 + d)),
                          auth,
                        ),
                    ],
                  ),
                ),
            ],
          ),
        ),
        const SizedBox(height: 12),

        // Selected Day Quick Card
        Material(
          color: Colors.white,
          borderRadius: BorderRadius.circular(16),
          child: InkWell(
            onTap: () => showDailyLogDetailDialog(context, selectedEntry),
            borderRadius: BorderRadius.circular(16),
            child: Container(
              padding: const EdgeInsets.all(14),
              decoration: BoxDecoration(
                borderRadius: BorderRadius.circular(16),
                border: Border.all(color: AppTheme.borderColor),
              ),
              child: Row(
                children: [
                  Container(
                    padding: const EdgeInsets.all(10),
                    decoration: BoxDecoration(
                      color: selectedBadge.bgColor,
                      borderRadius: BorderRadius.circular(12),
                    ),
                    child: Text(
                      selectedBadge.shortCode,
                      style: TextStyle(
                        fontSize: 13,
                        fontWeight: FontWeight.w800,
                        color: selectedBadge.textColor,
                      ),
                    ),
                  ),
                  const SizedBox(width: 12),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          DateFormat('EEE, dd MMM yyyy').format(_selectedDay),
                          style: const TextStyle(
                            fontSize: 14,
                            fontWeight: FontWeight.w700,
                            color: AppTheme.textPrimary,
                          ),
                        ),
                        const SizedBox(height: 2),
                        Text(
                          'In: ${selectedEntry.clockIn}  •  Out: ${selectedEntry.clockOut}  •  Late: ${selectedEntry.late}',
                          style: const TextStyle(
                            fontSize: 12,
                            color: AppTheme.textSecondary,
                          ),
                        ),
                      ],
                    ),
                  ),
                  const Icon(
                    Icons.chevron_right_rounded,
                    size: 20,
                    color: Color(0xFF94A3B8),
                  ),
                ],
              ),
            ),
          ),
        ),
      ],
    );
  }

  Widget _buildCalCell(DateTime day, AuthProvider auth) {
    final inMonth = day.month == _selectedMonth.month;
    final isSunday = day.weekday == DateTime.sunday;
    final isSelected = day.year == _selectedDay.year &&
        day.month == _selectedDay.month &&
        day.day == _selectedDay.day;
    final iso = _fmtIso(day);
    final isHoliday = _holidayDates.contains(iso);
    final entry = inMonth ? _entryForDate(day, auth) : null;
    final style = entry != null
        ? _employeeBadgeStyle(entry.statusCode, isSunday: isSunday, isHoliday: isHoliday)
        : null;

    final showStatus = inMonth &&
        entry != null &&
        entry.statusCode != AttendanceCode.future &&
        !(isSunday && entry.statusCode == AttendanceCode.off);

    return Expanded(
      child: InkWell(
        onTap: () {
          setState(() => _selectedDay = day);
          if (entry != null) {
            showDailyLogDetailDialog(context, entry);
          }
        },
        child: Container(
          constraints: const BoxConstraints(minHeight: 58),
          padding: const EdgeInsets.fromLTRB(4, 4, 4, 4),
          decoration: BoxDecoration(
            color: !inMonth
                ? const Color(0xFFFAFAFA)
                : (showStatus ? style!.bgColor.withValues(alpha: 0.45) : Colors.white),
            border: Border.all(
              color: isSelected
                  ? const Color(0xFF0F172A)
                  : const Color(0xFFF1F5F9),
              width: isSelected ? 1.5 : 0.6,
            ),
          ),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Align(
                alignment: Alignment.topRight,
                child: Text(
                  '${day.day}',
                  style: TextStyle(
                    fontSize: 11.5,
                    fontWeight: FontWeight.w800,
                    color: !inMonth
                        ? const Color(0xFFCBD5E1)
                        : (isSunday
                            ? const Color(0xFFE11D48)
                            : AppTheme.textPrimary),
                  ),
                ),
              ),
              if (inMonth && isSunday && !showStatus)
                const Padding(
                  padding: EdgeInsets.only(top: 6),
                  child: Text(
                    'Sun',
                    textAlign: TextAlign.center,
                    style: TextStyle(
                      fontSize: 9.5,
                      fontWeight: FontWeight.w700,
                      color: Color(0xFFF43F5E),
                    ),
                  ),
                )
              else if (showStatus) ...[
                const SizedBox(height: 3),
                Text(
                  isHoliday
                      ? 'H'
                      : (entry.statusCode == AttendanceCode.late
                          ? 'LATE'
                          : style!.shortCode),
                  textAlign: TextAlign.center,
                  style: TextStyle(
                    fontSize: 10,
                    fontWeight: FontWeight.w800,
                    color: isHoliday
                        ? const Color(0xFF4338CA)
                        : style!.textColor,
                  ),
                ),
                if (entry.clockIn != '--:--')
                  Text(
                    entry.clockIn.replaceAll(' AM', 'a').replaceAll(' PM', 'p'),
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    textAlign: TextAlign.center,
                    style: const TextStyle(
                      fontSize: 8.5,
                      fontWeight: FontWeight.w600,
                      color: AppTheme.textSecondary,
                    ),
                  )
                else if (isHoliday && _holidayNames[iso] != null)
                  Text(
                    _holidayNames[iso]!,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    textAlign: TextAlign.center,
                    style: const TextStyle(
                      fontSize: 8,
                      color: Color(0xFF4338CA),
                    ),
                  ),
              ],
            ],
          ),
        ),
      ),
    );
  }

  AttendanceBadgeStyle _employeeBadgeStyle(
    AttendanceCode code, {
    bool isSunday = false,
    bool isHoliday = false,
  }) {
    if (isHoliday) {
      return const AttendanceBadgeStyle(
        shortCode: 'H',
        fullLabel: 'Holiday',
        bgColor: Color(0xFFE0E7FF),
        textColor: Color(0xFF4338CA),
      );
    }
    if (code == AttendanceCode.halfDay) {
      return const AttendanceBadgeStyle(
        shortCode: 'HD',
        fullLabel: 'Half Day',
        bgColor: Color(0xFFE0F2FE),
        textColor: Color(0xFF0369A1),
      );
    }
    if (code == AttendanceCode.absent) {
      return const AttendanceBadgeStyle(
        shortCode: 'A',
        fullLabel: 'Absent',
        bgColor: Color(0xFFFFE4E6),
        textColor: Color(0xFFE11D48),
      );
    }
    if (code == AttendanceCode.late) {
      return const AttendanceBadgeStyle(
        shortCode: 'LATE',
        fullLabel: 'Late',
        bgColor: Color(0xFFFEF3C7),
        textColor: Color(0xFFB45309),
      );
    }
    if (code == AttendanceCode.present) {
      return const AttendanceBadgeStyle(
        shortCode: 'P',
        fullLabel: 'Present',
        bgColor: Color(0xFFDCFCE7),
        textColor: Color(0xFF15803D),
      );
    }
    if (code == AttendanceCode.leave) {
      return const AttendanceBadgeStyle(
        shortCode: 'L',
        fullLabel: 'Leave',
        bgColor: Color(0xFFEDE9FE),
        textColor: Color(0xFF6D28D9),
      );
    }
    if (code == AttendanceCode.off) {
      return AttendanceBadgeStyle(
        shortCode: isSunday ? 'SUN' : 'OFF',
        fullLabel: isSunday ? 'Sunday' : 'Week Off',
        bgColor: const Color(0xFFF1F5F9),
        textColor: isSunday ? const Color(0xFFE11D48) : const Color(0xFF475569),
      );
    }
    return badgeStyleFor(code);
  }
}

class _EmpSegmentButton extends StatelessWidget {
  final IconData icon;
  final String label;
  final bool isActive;
  final VoidCallback onTap;

  const _EmpSegmentButton({
    required this.icon,
    required this.label,
    required this.isActive,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(20),
      child: AnimatedContainer(
        duration: const Duration(milliseconds: 180),
        padding: const EdgeInsets.symmetric(vertical: 9, horizontal: 8),
        decoration: BoxDecoration(
          color: isActive ? const Color(0xFF334155) : Colors.transparent,
          borderRadius: BorderRadius.circular(20),
        ),
        child: Row(
          mainAxisAlignment: MainAxisAlignment.center,
          children: [
            Icon(
              icon,
              size: 16,
              color: isActive ? Colors.white : const Color(0xFF334155),
            ),
            const SizedBox(width: 6),
            Flexible(
              child: Text(
                label,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: TextStyle(
                  fontSize: 12.5,
                  fontWeight: FontWeight.w700,
                  color: isActive ? Colors.white : const Color(0xFF334155),
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _MiniSummaryTile extends StatelessWidget {
  final String label;
  final int count;
  final Color bg;
  final Color fg;

  const _MiniSummaryTile({
    required this.label,
    required this.count,
    required this.bg,
    required this.fg,
  });

  @override
  Widget build(BuildContext context) {
    return Expanded(
      child: Container(
        padding: const EdgeInsets.symmetric(vertical: 9, horizontal: 6),
        decoration: BoxDecoration(
          color: bg,
          borderRadius: BorderRadius.circular(14),
        ),
        child: Column(
          children: [
            Text(
              '$count',
              style: TextStyle(
                fontSize: 16,
                fontWeight: FontWeight.w800,
                color: fg,
              ),
            ),
            const SizedBox(height: 1),
            Text(
              label,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: TextStyle(
                fontSize: 10.5,
                fontWeight: FontWeight.w700,
                color: fg,
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _PunchStatItem extends StatelessWidget {
  final IconData icon;
  final Color iconColor;
  final String label;
  final String value;
  final Color? valueColor;

  const _PunchStatItem({
    required this.icon,
    required this.iconColor,
    required this.label,
    required this.value,
    this.valueColor,
  });

  @override
  Widget build(BuildContext context) {
    return Expanded(
      child: Column(
        children: [
          Row(
            mainAxisAlignment: MainAxisAlignment.center,
            mainAxisSize: MainAxisSize.min,
            children: [
              Icon(icon, size: 12, color: iconColor),
              const SizedBox(width: 3),
              Text(
                label,
                style: const TextStyle(
                  fontSize: 10,
                  color: AppTheme.textSecondary,
                ),
              ),
            ],
          ),
          const SizedBox(height: 2),
          Text(
            value,
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
            style: TextStyle(
              fontSize: 11.5,
              fontWeight: FontWeight.w700,
              color: valueColor ?? AppTheme.textPrimary,
            ),
          ),
        ],
      ),
    );
  }
}

class _CalLegendItem extends StatelessWidget {
  final String code;
  final String label;
  final Color bg;
  final Color fg;

  const _CalLegendItem({
    required this.code,
    required this.label,
    required this.bg,
    required this.fg,
  });

  @override
  Widget build(BuildContext context) {
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        Container(
          padding: const EdgeInsets.symmetric(horizontal: 5, vertical: 2),
          decoration: BoxDecoration(
            color: bg,
            borderRadius: BorderRadius.circular(5),
          ),
          child: Text(
            code,
            style: TextStyle(
              fontSize: 10,
              fontWeight: FontWeight.w800,
              color: fg,
            ),
          ),
        ),
        const SizedBox(width: 4),
        Text(
          label,
          style: const TextStyle(
            fontSize: 11.5,
            color: AppTheme.textSecondary,
          ),
        ),
      ],
    );
  }
}

class _CalWeekday extends StatelessWidget {
  final String label;
  final bool isSunday;

  const _CalWeekday(this.label, {this.isSunday = false});

  @override
  Widget build(BuildContext context) {
    return Expanded(
      child: Text(
        label,
        textAlign: TextAlign.center,
        style: TextStyle(
          fontSize: 10.5,
          fontWeight: FontWeight.w700,
          color: isSunday ? const Color(0xFFE11D48) : AppTheme.textSecondary,
        ),
      ),
    );
  }
}
