import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import '../config/api_config.dart';
import '../models/attendance_models.dart';
import '../services/api_client.dart';
import '../theme/app_theme.dart';
import '../utils/csv_exporter.dart';
import 'daily_log_detail_dialog.dart';
import 'mobile_sheet_picker.dart';

enum _AttendanceViewTab { muster, dailyLogs }

class AdminAttendanceView extends StatefulWidget {
  final ApiClient? apiClient;
  final DateTime? initialDate;

  const AdminAttendanceView({
    super.key,
    this.apiClient,
    this.initialDate,
  });

  @override
  State<AdminAttendanceView> createState() => _AdminAttendanceViewState();
}

class _AdminAttendanceViewState extends State<AdminAttendanceView> {
  late final ApiClient _api;
  late DateTime _now;

  _AttendanceViewTab _activeTab = _AttendanceViewTab.muster;

  // Shared filter options
  List<String> _companies = [];
  List<String> _departments = [];
  String? _selectedCompany;
  String? _selectedDepartment;

  // Employee directory & holidays
  List<AttendanceEmployee> _employees = [];
  Set<String> _holidayDates = {};

  // Muster state
  late DateTime _musterMonth;
  bool _musterLoading = true;
  String? _musterError;
  Map<String, Map<String, AttendanceLogEntry>> _musterMatrix = {};
  final ScrollController _musterHorizontalCtrl = ScrollController();

  // Daily Logs state
  late DateTime _startDate;
  DateTime? _endDate;
  bool _logsLoading = false;
  String? _logsError;
  List<AttendanceLogEntry> _dailyLogs = [];
  String _searchQuery = '';
  final TextEditingController _searchCtrl = TextEditingController();

  @override
  void initState() {
    super.initState();
    _api = widget.apiClient ?? ApiClient();
    _now = widget.initialDate ?? DateTime.now();
    _musterMonth = DateTime(_now.year, _now.month, 1);
    _startDate = DateTime(_now.year, _now.month, _now.day);
    _loadInitialData();
  }

  @override
  void dispose() {
    _musterHorizontalCtrl.dispose();
    _searchCtrl.dispose();
    super.dispose();
  }

  String _fmtIso(DateTime d) => DateFormat('yyyy-MM-dd').format(d);

  Future<void> _loadInitialData() async {
    await Future.wait([
      _loadMetadataAndMasters(),
      _loadMusterMonth(),
      _loadDailyLogs(),
    ]);
  }

  Future<void> _loadMetadataAndMasters() async {
    try {
      final results = await Future.wait([
        _api.get(ApiConfig.hrMetadata).catchError((_) => {}),
        _api.get(ApiConfig.teamOfficeEmployees).catchError((_) => []),
        _api.get(ApiConfig.employees).catchError((_) => []),
        _api.get(ApiConfig.holidays).catchError((_) => []),
      ]);

      if (!mounted) return;

      final meta = results[0];
      final toEmps = extractMapList(results[1]);
      final hrEmps = extractMapList(results[2]);
      final holidays = extractMapList(results[3]);

      final empSource = toEmps.isNotEmpty ? toEmps : hrEmps;
      final empMap = <String, AttendanceEmployee>{};
      for (final raw in empSource) {
        final emp = AttendanceEmployee.fromMap(raw);
        empMap[emp.key] = emp;
      }

      final companySet = <String>{};
      final deptSet = <String>{};

      if (meta is Map<String, dynamic>) {
        _collectNames(meta['companies'], companySet);
        _collectNames(meta['departments'], deptSet);
      }
      for (final emp in empMap.values) {
        if (emp.company.isNotEmpty) companySet.add(emp.company);
        if (emp.department.isNotEmpty) deptSet.add(emp.department);
      }

      final holidaySet = <String>{};
      for (final h in holidays) {
        final iso = normalizeIsoDate(h['date'] ?? h['holiday_date'] ?? h['date_str']);
        if (iso.isNotEmpty) holidaySet.add(iso);
      }

      setState(() {
        _employees = empMap.values.toList()
          ..sort((a, b) => a.name.toLowerCase().compareTo(b.name.toLowerCase()));
        _companies = companySet.toList()..sort();
        _departments = deptSet.toList()..sort();
        _holidayDates = holidaySet;
      });
    } catch (_) {}
  }

  void _collectNames(dynamic rawList, Set<String> target) {
    if (rawList is! List) return;
    for (final item in rawList) {
      if (item is String && item.trim().isNotEmpty) {
        target.add(item.trim());
      } else if (item is Map<String, dynamic>) {
        final name = (item['name'] ??
                item['company_name'] ??
                item['department_name'] ??
                item['title'] ??
                '')
            .toString()
            .trim();
        if (name.isNotEmpty) target.add(name);
      }
    }
  }

  Future<void> _loadMusterMonth() async {
    setState(() {
      _musterLoading = true;
      _musterError = null;
    });

    final start = DateTime(_musterMonth.year, _musterMonth.month, 1);
    final end = DateTime(_musterMonth.year, _musterMonth.month + 1, 0);

    try {
      final res = await _api.get(
        ApiConfig.teamOfficeMonthlyAttendance,
        queryParams: {
          'start_date': _fmtIso(start),
          'end_date': _fmtIso(end),
          'include_absent': 'true',
        },
      );
      if (!mounted) return;

      final rows = extractMapList(res);
      final matrix = <String, Map<String, AttendanceLogEntry>>{};
      final discoveredEmployees = <String, AttendanceEmployee>{
        for (final e in _employees) e.key: e,
      };
      final companySet = Set<String>.from(_companies);
      final deptSet = Set<String>.from(_departments);

      for (final r in rows) {
        final entry = AttendanceLogEntry.fromMap(r);
        if (entry.dateIso.isEmpty) continue;
        matrix.putIfAbsent(entry.employeeKey, () => {})[entry.dateIso] = entry;
        discoveredEmployees.putIfAbsent(
          entry.employeeKey,
          () => AttendanceEmployee(
            key: entry.employeeKey,
            code: entry.code,
            name: entry.name,
            company: entry.company,
            department: entry.department,
          ),
        );
        if (entry.company.isNotEmpty) companySet.add(entry.company);
        if (entry.department.isNotEmpty) deptSet.add(entry.department);
      }

      setState(() {
        _musterMatrix = matrix;
        _employees = discoveredEmployees.values.toList()
          ..sort((a, b) => a.name.toLowerCase().compareTo(b.name.toLowerCase()));
        _companies = companySet.toList()..sort();
        _departments = deptSet.toList()..sort();
        _musterLoading = false;
      });

      _scrollMusterToRelevantDay();
    } catch (e) {
      if (mounted) {
        setState(() {
          _musterError = e.toString();
          _musterLoading = false;
        });
      }
    }
  }

  void _scrollMusterToRelevantDay() {
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (!mounted || !_musterHorizontalCtrl.hasClients) return;
      final isCurrentMonth =
          _musterMonth.year == _now.year && _musterMonth.month == _now.month;
      final targetDay = isCurrentMonth ? (_now.day - 6).clamp(0, 24) : 0;
      const cellWidth = 46.0;
      final maxExtent = _musterHorizontalCtrl.position.maxScrollExtent;
      final offset = (targetDay * cellWidth).clamp(0.0, maxExtent);
      _musterHorizontalCtrl.jumpTo(offset);
    });
  }

  Future<void> _loadDailyLogs() async {
    setState(() {
      _logsLoading = true;
      _logsError = null;
    });

    final effectiveEnd = _endDate ?? _startDate;

    try {
      final res = await _api.get(
        ApiConfig.teamOfficeMonthlyAttendance,
        queryParams: {
          'start_date': _fmtIso(_startDate),
          'end_date': _fmtIso(effectiveEnd),
          'include_absent': 'true',
        },
      );
      if (!mounted) return;

      final rows = extractMapList(res);
      final entries = rows.map(AttendanceLogEntry.fromMap).toList();

      // Sort by late/clock-in descending like the reference table (or keep natural order if no times)
      entries.sort((a, b) {
        final lateCmp = b.late.compareTo(a.late);
        if (lateCmp != 0) return lateCmp;
        return a.name.toLowerCase().compareTo(b.name.toLowerCase());
      });

      final companySet = Set<String>.from(_companies);
      final deptSet = Set<String>.from(_departments);
      for (final e in entries) {
        if (e.company.isNotEmpty) companySet.add(e.company);
        if (e.department.isNotEmpty) deptSet.add(e.department);
      }

      setState(() {
        _dailyLogs = entries;
        _companies = companySet.toList()..sort();
        _departments = deptSet.toList()..sort();
        _logsLoading = false;
      });
    } catch (e) {
      if (mounted) {
        setState(() {
          _logsError = e.toString();
          _logsLoading = false;
        });
      }
    }
  }

  Future<void> _refreshCurrentTab() {
    if (_activeTab == _AttendanceViewTab.muster) {
      return _loadMusterMonth();
    }
    return _loadDailyLogs();
  }

  void _changeMusterMonth(int delta) {
    setState(() {
      _musterMonth = DateTime(_musterMonth.year, _musterMonth.month + delta, 1);
    });
    _loadMusterMonth();
  }

  Future<void> _pickMusterMonth() async {
    final picked = await showDatePicker(
      context: context,
      initialDate: _musterMonth,
      firstDate: DateTime(2020),
      lastDate: DateTime(2032),
      helpText: 'Select Month',
    );
    if (picked != null) {
      setState(() {
        _musterMonth = DateTime(picked.year, picked.month, 1);
      });
      _loadMusterMonth();
    }
  }

  Future<void> _pickStartDate() async {
    final picked = await showDatePicker(
      context: context,
      initialDate: _startDate,
      firstDate: DateTime(2020),
      lastDate: DateTime(2032),
    );
    if (picked != null) {
      setState(() {
        _startDate = picked;
        if (_endDate != null && _endDate!.isBefore(_startDate)) {
          _endDate = _startDate;
        }
      });
      _loadDailyLogs();
    }
  }

  Future<void> _pickEndDate() async {
    final picked = await showDatePicker(
      context: context,
      initialDate: _endDate ?? _startDate,
      firstDate: _startDate,
      lastDate: DateTime(2032),
    );
    if (picked != null) {
      setState(() => _endDate = picked);
      _loadDailyLogs();
    }
  }

  List<AttendanceEmployee> get _filteredEmployees {
    return _employees.where((e) {
      if (_selectedCompany != null && e.company != _selectedCompany) return false;
      if (_selectedDepartment != null && e.department != _selectedDepartment) return false;
      return true;
    }).toList();
  }

  List<AttendanceLogEntry> get _filteredDailyLogs {
    final q = _searchQuery.trim().toLowerCase();
    return _dailyLogs.where((log) {
      if (_selectedCompany != null && log.company != _selectedCompany) return false;
      if (_selectedDepartment != null && log.department != _selectedDepartment) return false;
      if (q.isNotEmpty) {
        final matchName = log.name.toLowerCase().contains(q);
        final matchCode = log.code.toLowerCase().contains(q);
        final matchDept = log.department.toLowerCase().contains(q);
        if (!matchName && !matchCode && !matchDept) return false;
      }
      return true;
    }).toList();
  }

  Future<void> _exportDailyLogsCsv() async {
    final rows = _filteredDailyLogs;
    if (rows.isEmpty) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('No daily logs to export')),
      );
      return;
    }

    String escapeCsv(String v) {
      final escaped = v.replaceAll('"', '""');
      return '"$escaped"';
    }

    final buffer = StringBuffer();
    buffer.writeln(
      'Code,Employee,Company,Department,Date,Status,Clock In,Clock Out,Work Hours,Late,Early,Break,OT',
    );
    for (final r in rows) {
      buffer.writeln([
        escapeCsv(r.code),
        escapeCsv(r.name),
        escapeCsv(r.company),
        escapeCsv(r.department),
        escapeCsv(r.dateIso),
        escapeCsv(badgeStyleFor(r.statusCode).fullLabel),
        escapeCsv(r.clockIn),
        escapeCsv(r.clockOut),
        escapeCsv(r.workHours),
        escapeCsv(r.late),
        escapeCsv(r.early),
        escapeCsv(r.breakTime),
        escapeCsv(r.ot),
      ].join(','));
    }

    final startStr = _fmtIso(_startDate);
    final endStr = _endDate != null ? '_to_${_fmtIso(_endDate!)}' : '';
    final filename = 'attendance_logs_$startStr$endStr.csv';

    try {
      final msg = await exportCsvFile(
        filename: filename,
        csvContent: buffer.toString(),
      );
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text(msg),
            backgroundColor: const Color(0xFF047857),
          ),
        );
      }
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text('Export failed: $e'),
            backgroundColor: Colors.red.shade700,
          ),
        );
      }
    }
  }

  void _showFullLegendDialog() {
    const items = [
      AttendanceCode.present,
      AttendanceCode.late,
      AttendanceCode.halfDay,
      AttendanceCode.unknown,
      AttendanceCode.absent,
      AttendanceCode.leave,
      AttendanceCode.off,
    ];
    showDialog<void>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text(
          'Attendance Legend',
          style: TextStyle(fontSize: 17, fontWeight: FontWeight.w700),
        ),
        content: Column(
          mainAxisSize: MainAxisSize.min,
          children: items.map((c) {
            final s = badgeStyleFor(c);
            return Padding(
              padding: const EdgeInsets.symmetric(vertical: 5),
              child: Row(
                children: [
                  Container(
                    width: 40,
                    height: 26,
                    alignment: Alignment.center,
                    decoration: BoxDecoration(
                      color: s.bgColor,
                      borderRadius: BorderRadius.circular(6),
                    ),
                    child: Text(
                      s.shortCode,
                      style: TextStyle(
                        fontSize: 12,
                        fontWeight: FontWeight.w800,
                        color: s.textColor,
                      ),
                    ),
                  ),
                  const SizedBox(width: 12),
                  Text(
                    s.fullLabel,
                    style: const TextStyle(
                      fontSize: 13,
                      fontWeight: FontWeight.w600,
                      color: AppTheme.textPrimary,
                    ),
                  ),
                ],
              ),
            );
          }).toList(),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(ctx),
            child: const Text('Close'),
          ),
        ],
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final isDailyLogs = _activeTab == _AttendanceViewTab.dailyLogs;

    return RefreshIndicator(
      onRefresh: _refreshCurrentTab,
      child: ListView(
        padding: const EdgeInsets.fromLTRB(16, 14, 16, 28),
        children: [
          // Header
          Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              const Padding(
                padding: EdgeInsets.only(top: 2),
                child: Icon(
                  Icons.access_time_rounded,
                  size: 26,
                  color: AppTheme.textPrimary,
                ),
              ),
              const SizedBox(width: 10),
              const Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      'Attendance Overview',
                      style: TextStyle(
                        fontSize: 21,
                        fontWeight: FontWeight.w800,
                        color: AppTheme.textPrimary,
                        letterSpacing: -0.4,
                      ),
                    ),
                    SizedBox(height: 2),
                    Text(
                      'Monthly TeamOffice attendance muster across all employees',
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

          // Mode Switcher (+ Export Excel button when Daily Logs active)
          Row(
            children: [
              Expanded(
                child: Container(
                  padding: const EdgeInsets.all(3),
                  decoration: BoxDecoration(
                    color: Colors.white,
                    borderRadius: BorderRadius.circular(24),
                    border: Border.all(color: AppTheme.borderColor),
                  ),
                  child: Row(
                    children: [
                      Expanded(
                        child: _SegmentButton(
                          icon: Icons.calendar_view_month_outlined,
                          label: 'Muster',
                          isActive: !isDailyLogs,
                          onTap: () => setState(
                            () => _activeTab = _AttendanceViewTab.muster,
                          ),
                        ),
                      ),
                      Expanded(
                        child: _SegmentButton(
                          icon: Icons.list_alt_rounded,
                          label: 'Daily Logs',
                          isActive: isDailyLogs,
                          onTap: () => setState(
                            () => _activeTab = _AttendanceViewTab.dailyLogs,
                          ),
                        ),
                      ),
                    ],
                  ),
                ),
              ),
              if (isDailyLogs) ...[
                const SizedBox(width: 8),
                FilledButton.icon(
                  onPressed: _exportDailyLogsCsv,
                  icon: const Icon(Icons.description_outlined, size: 16),
                  label: const Text('Export Excel'),
                  style: FilledButton.styleFrom(
                    backgroundColor: const Color(0xFF059669),
                    foregroundColor: Colors.white,
                    padding: const EdgeInsets.symmetric(
                      horizontal: 12,
                      vertical: 11,
                    ),
                    shape: RoundedRectangleBorder(
                      borderRadius: BorderRadius.circular(12),
                    ),
                    textStyle: const TextStyle(
                      fontSize: 12.5,
                      fontWeight: FontWeight.w700,
                    ),
                  ),
                ),
              ],
            ],
          ),
          const SizedBox(height: 12),

          if (!isDailyLogs) _buildMusterContent() else _buildDailyLogsContent(),
        ],
      ),
    );
  }

  Widget _buildMusterContent() {
    final daysInMonth = DateUtils.getDaysInMonth(_musterMonth.year, _musterMonth.month);
    final employees = _filteredEmployees;

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        // Month Selector
        Container(
          height: 46,
          decoration: BoxDecoration(
            color: Colors.white,
            borderRadius: BorderRadius.circular(14),
            border: Border.all(color: AppTheme.borderColor),
          ),
          child: Row(
            children: [
              IconButton(
                onPressed: () => _changeMusterMonth(-1),
                icon: const Icon(Icons.chevron_left_rounded, size: 22),
                tooltip: 'Previous Month',
              ),
              Expanded(
                child: InkWell(
                  onTap: _pickMusterMonth,
                  borderRadius: BorderRadius.circular(10),
                  child: Row(
                    mainAxisAlignment: MainAxisAlignment.center,
                    children: [
                      const Icon(
                        Icons.calendar_today_outlined,
                        size: 16,
                        color: AppTheme.textPrimary,
                      ),
                      const SizedBox(width: 8),
                      Text(
                        DateFormat('MMMM yyyy').format(_musterMonth),
                        style: const TextStyle(
                          fontSize: 14.5,
                          fontWeight: FontWeight.w700,
                          color: AppTheme.textPrimary,
                        ),
                      ),
                    ],
                  ),
                ),
              ),
              IconButton(
                onPressed: () => _changeMusterMonth(1),
                icon: const Icon(Icons.chevron_right_rounded, size: 22),
                tooltip: 'Next Month',
              ),
            ],
          ),
        ),
        const SizedBox(height: 10),

        // Mobile Filter Chips (Bottom Sheet Pickers)
        SingleChildScrollView(
          scrollDirection: Axis.horizontal,
          child: Row(
            children: [
              MobileFilterChip(
                label: _selectedCompany ?? 'All Companies',
                icon: Icons.business_outlined,
                isActive: _selectedCompany != null,
                onTap: () => showMobileOptionSheet<String>(
                  context: context,
                  title: 'Select Company',
                  allLabel: 'All Companies',
                  selectedValue: _selectedCompany,
                  options: _companies
                      .map((c) => MobileOption<String?>(value: c, label: c))
                      .toList(),
                  onSelected: (v) => setState(() => _selectedCompany = v),
                ),
                onClear: _selectedCompany != null
                    ? () => setState(() => _selectedCompany = null)
                    : null,
              ),
              const SizedBox(width: 8),
              MobileFilterChip(
                label: _selectedDepartment ?? 'All Departments',
                icon: Icons.layers_outlined,
                isActive: _selectedDepartment != null,
                onTap: () => showMobileOptionSheet<String>(
                  context: context,
                  title: 'Select Department',
                  allLabel: 'All Departments',
                  selectedValue: _selectedDepartment,
                  options: _departments
                      .map((d) => MobileOption<String?>(value: d, label: d))
                      .toList(),
                  onSelected: (v) => setState(() => _selectedDepartment = v),
                ),
                onClear: _selectedDepartment != null
                    ? () => setState(() => _selectedDepartment = null)
                    : null,
              ),
            ],
          ),
        ),
        const SizedBox(height: 10),

        // Status Legend Row
        Row(
          children: [
            const Expanded(
              child: Wrap(
                spacing: 10,
                runSpacing: 6,
                crossAxisAlignment: WrapCrossAlignment.center,
                children: [
                  _LegendPill(code: AttendanceCode.present, label: 'Present'),
                  _LegendPill(code: AttendanceCode.unknown, label: 'Unknown'),
                  _LegendPill(code: AttendanceCode.halfDay, label: 'Half Day'),
                  _LegendPill(code: AttendanceCode.late, label: 'Late'),
                ],
              ),
            ),
            const SizedBox(width: 6),
            InkWell(
              onTap: _showFullLegendDialog,
              borderRadius: BorderRadius.circular(14),
              child: Container(
                width: 28,
                height: 24,
                decoration: BoxDecoration(
                  color: Colors.white,
                  borderRadius: BorderRadius.circular(12),
                  border: Border.all(color: AppTheme.borderColor),
                ),
                child: const Icon(
                  Icons.more_horiz_rounded,
                  size: 16,
                  color: AppTheme.textSecondary,
                ),
              ),
            ),
          ],
        ),
        const SizedBox(height: 10),

        // Muster Table Card
        if (_musterLoading)
          const _StatusCard(
            child: Center(
              child: Padding(
                padding: EdgeInsets.all(36),
                child: CircularProgressIndicator(),
              ),
            ),
          )
        else if (_musterError != null)
          _StatusCard(
            child: _ErrorState(
              message: _musterError!,
              onRetry: _loadMusterMonth,
            ),
          )
        else if (employees.isEmpty)
          const _StatusCard(
            child: Padding(
              padding: EdgeInsets.all(28),
              child: Center(
                child: Text(
                  'No employees match the selected filters.',
                  style: TextStyle(color: AppTheme.textSecondary),
                ),
              ),
            ),
          )
        else
          _buildMusterGridCard(employees, daysInMonth),
      ],
    );
  }

  Widget _buildMusterGridCard(
    List<AttendanceEmployee> employees,
    int daysInMonth,
  ) {
    const double empColWidth = 136;
    const double dayColWidth = 46;
    const double headerHeight = 46;
    const double rowHeight = 52;
    const weekdays = ['M', 'T', 'W', 'T', 'F', 'S', 'S'];
    final todayIso = _fmtIso(_now);

    return Container(
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(14),
        border: Border.all(color: AppTheme.borderColor),
      ),
      clipBehavior: Clip.antiAlias,
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          // Sticky Left Employee Column
          SizedBox(
            width: empColWidth,
            child: Column(
              children: [
                Container(
                  height: headerHeight,
                  padding: const EdgeInsets.symmetric(horizontal: 12),
                  alignment: Alignment.centerLeft,
                  decoration: const BoxDecoration(
                    color: Color(0xFFF8FAFC),
                    border: Border(
                      bottom: BorderSide(color: AppTheme.borderColor),
                      right: BorderSide(color: AppTheme.borderColor),
                    ),
                  ),
                  child: const Text(
                    'Employee',
                    style: TextStyle(
                      fontSize: 12.5,
                      fontWeight: FontWeight.w700,
                      color: AppTheme.textPrimary,
                    ),
                  ),
                ),
                ...employees.map((emp) {
                  return Container(
                    height: rowHeight,
                    padding: const EdgeInsets.symmetric(horizontal: 12),
                    alignment: Alignment.centerLeft,
                    decoration: const BoxDecoration(
                      color: Colors.white,
                      border: Border(
                        bottom: BorderSide(color: Color(0xFFF1F5F9)),
                        right: BorderSide(color: AppTheme.borderColor),
                      ),
                    ),
                    child: Column(
                      mainAxisAlignment: MainAxisAlignment.center,
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          emp.name,
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          style: const TextStyle(
                            fontSize: 12.5,
                            fontWeight: FontWeight.w700,
                            color: AppTheme.textPrimary,
                          ),
                        ),
                        const SizedBox(height: 1),
                        Text(
                          emp.code,
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          style: const TextStyle(
                            fontSize: 11,
                            color: AppTheme.textSecondary,
                          ),
                        ),
                      ],
                    ),
                  );
                }),
              ],
            ),
          ),

          // Scrollable Day Matrix
          Expanded(
            child: SingleChildScrollView(
              controller: _musterHorizontalCtrl,
              scrollDirection: Axis.horizontal,
              child: SizedBox(
                width: daysInMonth * dayColWidth,
                child: Column(
                  children: [
                    // Day Header Row
                    Row(
                      children: List.generate(daysInMonth, (index) {
                        final dayNum = index + 1;
                        final date = DateTime(
                          _musterMonth.year,
                          _musterMonth.month,
                          dayNum,
                        );
                        final iso = _fmtIso(date);
                        final isSunday = date.weekday == DateTime.sunday;
                        final isToday = iso == todayIso;
                        final letter = weekdays[date.weekday - 1];

                        return Container(
                          width: dayColWidth,
                          height: headerHeight,
                          alignment: Alignment.center,
                          decoration: BoxDecoration(
                            color: isToday
                                ? const Color(0xFFFFF1F2)
                                : const Color(0xFFF8FAFC),
                            border: const Border(
                              bottom: BorderSide(color: AppTheme.borderColor),
                              right: BorderSide(color: Color(0xFFF1F5F9)),
                            ),
                          ),
                          child: Column(
                            mainAxisAlignment: MainAxisAlignment.center,
                            children: [
                              Text(
                                '$dayNum',
                                style: TextStyle(
                                  fontSize: 12,
                                  fontWeight: FontWeight.w700,
                                  color: (isToday || isSunday)
                                      ? const Color(0xFFE11D48)
                                      : AppTheme.textPrimary,
                                ),
                              ),
                              Text(
                                letter,
                                style: TextStyle(
                                  fontSize: 10.5,
                                  fontWeight: FontWeight.w600,
                                  color: isSunday
                                      ? const Color(0xFFE11D48)
                                      : AppTheme.textSecondary,
                                ),
                              ),
                            ],
                          ),
                        );
                      }),
                    ),

                    // Employee Day Cells
                    ...employees.map((emp) {
                      final empLogs = _musterMatrix[emp.key] ?? const {};
                      return Row(
                        children: List.generate(daysInMonth, (index) {
                          final dayNum = index + 1;
                          final date = DateTime(
                            _musterMonth.year,
                            _musterMonth.month,
                            dayNum,
                          );
                          final iso = _fmtIso(date);
                          final existing = empLogs[iso];
                          final AttendanceLogEntry cellLog;

                          if (existing != null) {
                            cellLog = existing;
                          } else {
                            final isSunday = date.weekday == DateTime.sunday;
                            final isHoliday = _holidayDates.contains(iso);
                            final isFuture = date.isAfter(
                              DateTime(_now.year, _now.month, _now.day),
                            );
                            final fallbackCode = (isSunday || isHoliday)
                                ? AttendanceCode.off
                                : (isFuture
                                    ? AttendanceCode.future
                                    : AttendanceCode.unknown);
                            cellLog = AttendanceLogEntry.synthetic(
                              employee: emp,
                              dateIso: iso,
                              statusCode: fallbackCode,
                            );
                          }

                          final badge = badgeStyleFor(cellLog.statusCode);
                          return InkWell(
                            onTap: () => showDailyLogDetailDialog(context, cellLog),
                            child: Container(
                              width: dayColWidth,
                              height: rowHeight,
                              alignment: Alignment.center,
                              decoration: BoxDecoration(
                                color: badge.bgColor.withValues(alpha: 0.62),
                                border: const Border(
                                  bottom: BorderSide(color: Color(0xFFF1F5F9)),
                                  right: BorderSide(color: Color(0xFFF1F5F9)),
                                ),
                              ),
                              child: Text(
                                badge.shortCode,
                                style: TextStyle(
                                  fontSize: 11.5,
                                  fontWeight: FontWeight.w800,
                                  color: badge.textColor,
                                ),
                              ),
                            ),
                          );
                        }),
                      );
                    }),
                  ],
                ),
              ),
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildDailyLogsContent() {
    final logs = _filteredDailyLogs;
    final startLabel = DateFormat('dd/MM/yyyy').format(_startDate);
    final endLabel =
        _endDate != null ? DateFormat('dd/MM/yyyy').format(_endDate!) : null;

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        // Search Bar
        TextField(
          controller: _searchCtrl,
          onChanged: (v) => setState(() => _searchQuery = v),
          decoration: InputDecoration(
            hintText: 'Search by name or code...',
            hintStyle: const TextStyle(fontSize: 13.5, color: AppTheme.textSecondary),
            prefixIcon: const Icon(Icons.search_rounded, size: 20),
            suffixIcon: _searchQuery.isNotEmpty
                ? IconButton(
                    icon: const Icon(Icons.close_rounded, size: 18),
                    onPressed: () {
                      _searchCtrl.clear();
                      setState(() => _searchQuery = '');
                    },
                  )
                : null,
            filled: true,
            fillColor: Colors.white,
            contentPadding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
            border: OutlineInputBorder(
              borderRadius: BorderRadius.circular(14),
              borderSide: const BorderSide(color: AppTheme.borderColor),
            ),
            enabledBorder: OutlineInputBorder(
              borderRadius: BorderRadius.circular(14),
              borderSide: const BorderSide(color: AppTheme.borderColor),
            ),
          ),
        ),
        const SizedBox(height: 10),

        // Mobile Horizontal Filter Chips
        SingleChildScrollView(
          scrollDirection: Axis.horizontal,
          child: Row(
            children: [
              MobileFilterChip(
                label: startLabel,
                icon: Icons.calendar_today_outlined,
                isActive: true,
                onTap: _pickStartDate,
              ),
              const SizedBox(width: 8),
              MobileFilterChip(
                label: endLabel ?? 'End Date',
                icon: Icons.date_range_outlined,
                isActive: _endDate != null,
                onTap: _pickEndDate,
                onClear: _endDate != null
                    ? () {
                        setState(() => _endDate = null);
                        _loadDailyLogs();
                      }
                    : null,
              ),
              const SizedBox(width: 8),
              MobileFilterChip(
                label: _selectedCompany ?? 'All Companies',
                icon: Icons.business_outlined,
                isActive: _selectedCompany != null,
                onTap: () => showMobileOptionSheet<String>(
                  context: context,
                  title: 'Select Company',
                  allLabel: 'All Companies',
                  selectedValue: _selectedCompany,
                  options: _companies
                      .map((c) => MobileOption<String?>(value: c, label: c))
                      .toList(),
                  onSelected: (v) => setState(() => _selectedCompany = v),
                ),
                onClear: _selectedCompany != null
                    ? () => setState(() => _selectedCompany = null)
                    : null,
              ),
              const SizedBox(width: 8),
              MobileFilterChip(
                label: _selectedDepartment ?? 'All Departments',
                icon: Icons.layers_outlined,
                isActive: _selectedDepartment != null,
                onTap: () => showMobileOptionSheet<String>(
                  context: context,
                  title: 'Select Department',
                  allLabel: 'All Departments',
                  selectedValue: _selectedDepartment,
                  options: _departments
                      .map((d) => MobileOption<String?>(value: d, label: d))
                      .toList(),
                  onSelected: (v) => setState(() => _selectedDepartment = v),
                ),
                onClear: _selectedDepartment != null
                    ? () => setState(() => _selectedDepartment = null)
                    : null,
              ),
            ],
          ),
        ),
        const SizedBox(height: 12),

        // Native Mobile Daily Log Cards
        if (_logsLoading)
          const _StatusCard(
            child: Center(
              child: Padding(
                padding: EdgeInsets.all(36),
                child: CircularProgressIndicator(),
              ),
            ),
          )
        else if (_logsError != null)
          _StatusCard(
            child: _ErrorState(
              message: _logsError!,
              onRetry: _loadDailyLogs,
            ),
          )
        else if (logs.isEmpty)
          const _StatusCard(
            child: Padding(
              padding: EdgeInsets.all(28),
              child: Center(
                child: Text(
                  'No daily attendance logs found for the selected filters.',
                  textAlign: TextAlign.center,
                  style: TextStyle(color: AppTheme.textSecondary),
                ),
              ),
            ),
          )
        else
          ...logs.map((log) {
            final badge = badgeStyleFor(log.statusCode);
            final avatarColors = _avatarColorsFor(log.name);

            return Padding(
              padding: const EdgeInsets.only(bottom: 10),
              child: Material(
                color: Colors.white,
                borderRadius: BorderRadius.circular(18),
                child: InkWell(
                  onTap: () => showDailyLogDetailDialog(context, log),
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
                            CircleAvatar(
                              radius: 21,
                              backgroundColor: avatarColors.$1,
                              child: Text(
                                log.initials,
                                style: TextStyle(
                                  fontSize: 13,
                                  fontWeight: FontWeight.w800,
                                  color: avatarColors.$2,
                                ),
                              ),
                            ),
                            const SizedBox(width: 12),
                            Expanded(
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Text(
                                    log.name,
                                    maxLines: 1,
                                    overflow: TextOverflow.ellipsis,
                                    style: const TextStyle(
                                      fontSize: 15,
                                      fontWeight: FontWeight.w700,
                                      color: AppTheme.textPrimary,
                                    ),
                                  ),
                                  const SizedBox(height: 2),
                                  Row(
                                    children: [
                                      Text(
                                        log.code,
                                        style: const TextStyle(
                                          fontSize: 12,
                                          fontWeight: FontWeight.w700,
                                          color: AppTheme.textSecondary,
                                        ),
                                      ),
                                      if (log.department.isNotEmpty) ...[
                                        const Text(
                                          '  •  ',
                                          style: TextStyle(
                                            fontSize: 12,
                                            color: AppTheme.textSecondary,
                                          ),
                                        ),
                                        Expanded(
                                          child: Text(
                                            log.department,
                                            maxLines: 1,
                                            overflow: TextOverflow.ellipsis,
                                            style: const TextStyle(
                                              fontSize: 12,
                                              color: AppTheme.textSecondary,
                                            ),
                                          ),
                                        ),
                                      ],
                                    ],
                                  ),
                                ],
                              ),
                            ),
                            const SizedBox(width: 8),
                            Container(
                              padding: const EdgeInsets.symmetric(
                                horizontal: 10,
                                vertical: 4,
                              ),
                              decoration: BoxDecoration(
                                color: badge.bgColor,
                                borderRadius: BorderRadius.circular(10),
                              ),
                              child: Text(
                                badge.fullLabel,
                                style: TextStyle(
                                  fontSize: 10.5,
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
                            vertical: 8,
                          ),
                          decoration: BoxDecoration(
                            color: const Color(0xFFF8FAFC),
                            borderRadius: BorderRadius.circular(12),
                          ),
                          child: Row(
                            children: [
                              const Icon(
                                Icons.login_rounded,
                                size: 14,
                                color: Color(0xFF16A34A),
                              ),
                              const SizedBox(width: 5),
                              Text(
                                log.clockIn,
                                style: const TextStyle(
                                  fontSize: 12.5,
                                  fontWeight: FontWeight.w700,
                                  color: AppTheme.textPrimary,
                                ),
                              ),
                              const SizedBox(width: 14),
                              const Icon(
                                Icons.logout_rounded,
                                size: 14,
                                color: Color(0xFFDC2626),
                              ),
                              const SizedBox(width: 5),
                              Text(
                                log.clockOut,
                                style: const TextStyle(
                                  fontSize: 12.5,
                                  fontWeight: FontWeight.w600,
                                  color: AppTheme.textSecondary,
                                ),
                              ),
                              const Spacer(),
                              Icon(
                                Icons.access_time_rounded,
                                size: 14,
                                color: log.hasNonZeroLate
                                    ? const Color(0xFFD97706)
                                    : AppTheme.textSecondary,
                              ),
                              const SizedBox(width: 4),
                              Text(
                                log.late,
                                style: TextStyle(
                                  fontSize: 12.5,
                                  fontWeight: FontWeight.w700,
                                  color: log.hasNonZeroLate
                                      ? const Color(0xFFD97706)
                                      : AppTheme.textSecondary,
                                ),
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
          }),
      ],
    );
  }

  (Color, Color) _avatarColorsFor(String name) {
    const palette = [
      (Color(0xFFD1FAE5), Color(0xFF047857)),
      (Color(0xFFDBEAFE), Color(0xFF1D4ED8)),
      (Color(0xFFE0E7FF), Color(0xFF4338CA)),
      (Color(0xFFF3E8FF), Color(0xFF6D28D9)),
      (Color(0xFFFEF3C7), Color(0xFFB45309)),
    ];
    final idx = name.isEmpty ? 0 : name.codeUnitAt(0) % palette.length;
    return palette[idx];
  }
}

class _SegmentButton extends StatelessWidget {
  final IconData icon;
  final String label;
  final bool isActive;
  final VoidCallback onTap;

  const _SegmentButton({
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
        padding: const EdgeInsets.symmetric(vertical: 9, horizontal: 10),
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

class _LegendPill extends StatelessWidget {
  final AttendanceCode code;
  final String label;

  const _LegendPill({required this.code, required this.label});

  @override
  Widget build(BuildContext context) {
    final style = badgeStyleFor(code);
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        Container(
          padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 2),
          decoration: BoxDecoration(
            color: style.bgColor,
            borderRadius: BorderRadius.circular(5),
          ),
          child: Text(
            style.shortCode,
            style: TextStyle(
              fontSize: 11,
              fontWeight: FontWeight.w800,
              color: style.textColor,
            ),
          ),
        ),
        const SizedBox(width: 4),
        Text(
          label,
          style: const TextStyle(
            fontSize: 11.5,
            fontWeight: FontWeight.w500,
            color: AppTheme.textSecondary,
          ),
        ),
      ],
    );
  }
}

class _StatusCard extends StatelessWidget {
  final Widget child;

  const _StatusCard({required this.child});

  @override
  Widget build(BuildContext context) {
    return Container(
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(14),
        border: Border.all(color: AppTheme.borderColor),
      ),
      child: child,
    );
  }
}

class _ErrorState extends StatelessWidget {
  final String message;
  final VoidCallback onRetry;

  const _ErrorState({required this.message, required this.onRetry});

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.all(20),
      child: Column(
        children: [
          Icon(Icons.error_outline_rounded, color: Colors.red.shade600, size: 32),
          const SizedBox(height: 8),
          Text(
            message,
            textAlign: TextAlign.center,
            style: const TextStyle(fontSize: 13, color: AppTheme.textSecondary),
          ),
          const SizedBox(height: 12),
          OutlinedButton.icon(
            onPressed: onRetry,
            icon: const Icon(Icons.refresh_rounded, size: 16),
            label: const Text('Retry'),
          ),
        ],
      ),
    );
  }
}
