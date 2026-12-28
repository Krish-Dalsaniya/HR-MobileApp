import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import 'package:provider/provider.dart';
import '../config/api_config.dart';
import '../models/attendance_models.dart';
import '../models/leave_models.dart';
import '../providers/auth_provider.dart';
import '../services/api_client.dart';
import '../theme/app_theme.dart';
import '../widgets/employee_leave_view.dart';
import '../widgets/leave_dialogs.dart';
import '../widgets/mobile_sheet_picker.dart';

enum _LeaveMainTab { approvals, calendar, employee }

enum _EmployeePeriodMode { day, month, year, range }

class LeavesScreen extends StatefulWidget {
  final ApiClient? apiClient;
  final DateTime? initialDate;

  const LeavesScreen({
    super.key,
    this.apiClient,
    this.initialDate,
  });

  @override
  State<LeavesScreen> createState() => _LeavesScreenState();
}

class _LeavesScreenState extends State<LeavesScreen> {
  late final ApiClient _api;
  late DateTime _now;
  late _LeaveMainTab _activeTab;
  bool _didInitTab = false;

  bool _isLoading = true;
  String? _error;

  // Datasets
  List<LeaveRecord> _allLeaves = [];
  List<LeaveRecord> _myLeaves = [];
  List<AttendanceEmployee> _employees = [];
  Set<String> _holidayDates = {};
  Map<String, String> _holidayNames = {};
  List<LeaveBalanceRow> _apiBalances = [];

  // Team Leave Approvals filters
  String? _filterEmployee;
  String? _filterLeaveType;
  LeaveStatus? _filterStatus;
  DateTime? _filterDate;

  // Company Calendar state
  late DateTime _calendarMonth;
  late DateTime _selectedCalendarDay;

  // Employee Leave tab state
  String? _selectedEmployeeKey;
  _EmployeePeriodMode _periodMode = _EmployeePeriodMode.year;
  late DateTime _periodAnchor;
  DateTimeRange? _periodRange;
  String _employeeSubTab = 'Overview'; // Overview | PL | SL | EML | LOP | WVR | CL | All
  late int _historyYear;

  @override
  void initState() {
    super.initState();
    _api = widget.apiClient ?? ApiClient();
    _now = widget.initialDate ?? DateTime.now();
    _calendarMonth = DateTime(_now.year, _now.month, 1);
    _selectedCalendarDay = DateTime(_now.year, _now.month, _now.day);
    _periodAnchor = DateTime(_now.year, _now.month, _now.day);
    _historyYear = _now.year;
    _activeTab = _LeaveMainTab.approvals;
  }

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    if (!_didInitTab) {
      _didInitTab = true;
      final auth = context.read<AuthProvider>();
      _activeTab = auth.isHrOrAdmin
          ? _LeaveMainTab.approvals
          : _LeaveMainTab.employee;
      _loadLeaveData();
    }
  }

  String _fmtIso(DateTime d) => DateFormat('yyyy-MM-dd').format(d);

  Future<void> _loadLeaveData() async {
    setState(() {
      _isLoading = true;
      _error = null;
    });

    final auth = context.read<AuthProvider>();
    final isManager = auth.isHrOrAdmin;

    try {
      final results = await Future.wait([
        _api
            .get(isManager ? ApiConfig.allLeaveRequests : ApiConfig.myLeaveHistory)
            .catchError((_) => []),
        _api.get(ApiConfig.myLeaveHistory).catchError((_) => []),
        _api
            .get(isManager ? ApiConfig.regularizations : ApiConfig.myRegularizations)
            .catchError((_) => []),
        _api.get(ApiConfig.employees).catchError((_) => []),
        _api.get(ApiConfig.holidays).catchError((_) => []),
        _api.get(ApiConfig.leaveBalances).catchError((_) => []),
      ]);

      if (!mounted) return;

      final leaveRows = extractMapList(
        results[0],
        ['data', 'requests', 'leaves', 'records', 'rows'],
      );
      final myLeaveRows = extractMapList(
        results[1],
        ['data', 'requests', 'leaves', 'records', 'rows'],
      );
      final regRows = extractMapList(
        results[2],
        ['data', 'requests', 'regularizations', 'records', 'rows'],
      );
      final empRows = extractMapList(results[3]);
      final holRows = extractMapList(results[4]);
      final balRows = extractMapList(
        results[5],
        ['data', 'balances', 'summary', 'rows'],
      );

      final parsedLeaves = <LeaveRecord>[
        ...leaveRows.map((m) => LeaveRecord.fromMap(m)),
        ...regRows.map((m) => LeaveRecord.fromMap(m, isRegularization: true)),
      ];
      parsedLeaves.sort((a, b) => b.startDateIso.compareTo(a.startDateIso));

      final parsedMyLeaves = myLeaveRows
          .map((m) => LeaveRecord.fromMap(m))
          .toList()
        ..sort((a, b) => b.startDateIso.compareTo(a.startDateIso));

      final empMap = <String, AttendanceEmployee>{};
      for (final m in empRows) {
        final emp = AttendanceEmployee.fromMap(m);
        empMap[emp.key] = emp;
      }
      for (final l in parsedLeaves) {
        empMap.putIfAbsent(
          l.employeeKey,
          () => AttendanceEmployee(
            key: l.employeeKey,
            code: l.employeeCode,
            name: l.employeeName,
            company: '',
            department: l.department,
          ),
        );
      }

      final sortedEmployees = empMap.values.toList()
        ..sort((a, b) => a.name.toLowerCase().compareTo(b.name.toLowerCase()));

      final holidayDates = <String>{};
      final holidayNames = <String, String>{};
      for (final h in holRows) {
        final iso = normalizeIsoDate(
          h['date'] ?? h['holiday_date'] ?? h['date_str'],
        );
        if (iso.isNotEmpty) {
          holidayDates.add(iso);
          final name = (h['name'] ?? h['title'] ?? h['holiday_name'] ?? 'Holiday')
              .toString()
              .trim();
          holidayNames[iso] = name.isNotEmpty ? name : 'Holiday';
        }
      }

      final parsedBalances = balRows.map(LeaveBalanceRow.fromMap).toList();

      String? defaultEmpKey = _selectedEmployeeKey;
      if (defaultEmpKey == null ||
          !sortedEmployees.any((e) => e.key == defaultEmpKey)) {
        if (!isManager && auth.userName.isNotEmpty) {
          final selfMatch = sortedEmployees.where(
            (e) => e.name.toLowerCase() == auth.userName.toLowerCase(),
          );
          defaultEmpKey = selfMatch.isNotEmpty
              ? selfMatch.first.key
              : (sortedEmployees.isNotEmpty ? sortedEmployees.first.key : null);
        } else {
          defaultEmpKey =
              sortedEmployees.isNotEmpty ? sortedEmployees.first.key : null;
        }
      }

      setState(() {
        _allLeaves = parsedLeaves;
        _myLeaves = parsedMyLeaves.isNotEmpty ? parsedMyLeaves : parsedLeaves;
        _employees = sortedEmployees;
        _holidayDates = holidayDates;
        _holidayNames = holidayNames;
        _apiBalances = parsedBalances;
        _selectedEmployeeKey = defaultEmpKey;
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

  Future<void> _updateLeaveStatus(LeaveRecord record, String newStatus) async {
    try {
      await _api.put(
        ApiConfig.updateLeaveStatus(record.id),
        body: {'status': newStatus},
      );
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text('Leave ${newStatus.toLowerCase()}'),
            backgroundColor: newStatus.toLowerCase() == 'approved'
                ? const Color(0xFF059669)
                : const Color(0xFFE11D48),
          ),
        );
      }
      await _loadLeaveData();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text(e.toString()),
            backgroundColor: Colors.red.shade700,
          ),
        );
      }
    }
  }

  Future<void> _cancelLeave(LeaveRecord record) async {
    try {
      await _api.put(ApiConfig.cancelLeave(record.id));
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('Leave request cancelled')),
        );
      }
      await _loadLeaveData();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text(e.toString()),
            backgroundColor: Colors.red.shade700,
          ),
        );
      }
    }
  }

  Future<void> _handleApplyLeave() async {
    final payload = await showApplyLeaveDialog(context);
    if (payload == null) return;
    try {
      await _api.post(ApiConfig.applyLeave, body: payload);
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(
            content: Text('Leave request submitted'),
            backgroundColor: Color(0xFF059669),
          ),
        );
      }
      await _loadLeaveData();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text(e.toString()),
            backgroundColor: Colors.red.shade700,
          ),
        );
      }
    }
  }

  int get _pendingApprovalsCount => _allLeaves
      .where((l) => l.status == LeaveStatus.pending && !l.isRegularization)
      .length;

  @override
  Widget build(BuildContext context) {
    final auth = context.watch<AuthProvider>();
    final isManager = auth.isHrOrAdmin;

    if (!isManager) {
      return EmployeeLeaveView(
        apiClient: widget.apiClient,
        initialDate: widget.initialDate,
      );
    }

    return RefreshIndicator(
      onRefresh: _loadLeaveData,
      child: ListView(
        padding: const EdgeInsets.fromLTRB(16, 14, 16, 28),
        children: [
          // Header
          Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Container(
                width: 44,
                height: 44,
                decoration: BoxDecoration(
                  color: const Color(0xFFF1F5F9),
                  borderRadius: BorderRadius.circular(12),
                  border: Border.all(color: AppTheme.borderColor),
                ),
                child: const Icon(
                  Icons.beach_access_outlined,
                  size: 24,
                  color: Color(0xFF475569),
                ),
              ),
              const SizedBox(width: 12),
              const Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      'Leave Management',
                      style: TextStyle(
                        fontSize: 21,
                        fontWeight: FontWeight.w800,
                        color: AppTheme.textPrimary,
                        letterSpacing: -0.4,
                      ),
                    ),
                    SizedBox(height: 2),
                    Text(
                      'Oversee company-wide absences, approve team requests, and review metrics',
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

          // 3-Tab Switcher
          Container(
            padding: const EdgeInsets.all(4),
            decoration: BoxDecoration(
              color: Colors.white,
              borderRadius: BorderRadius.circular(24),
              border: Border.all(color: AppTheme.borderColor),
            ),
            child: Row(
              children: [
                if (isManager)
                  Expanded(
                    child: _LeaveSegmentTab(
                      icon: Icons.checklist_rounded,
                      label: 'Team Leave\nApprovals',
                      badgeCount: _pendingApprovalsCount,
                      isActive: _activeTab == _LeaveMainTab.approvals,
                      onTap: () => setState(
                        () => _activeTab = _LeaveMainTab.approvals,
                      ),
                    ),
                  ),
                Expanded(
                  child: _LeaveSegmentTab(
                    icon: Icons.calendar_today_outlined,
                    label: 'Company\nCalendar',
                    isActive: _activeTab == _LeaveMainTab.calendar,
                    onTap: () => setState(
                      () => _activeTab = _LeaveMainTab.calendar,
                    ),
                  ),
                ),
                Expanded(
                  child: _LeaveSegmentTab(
                    icon: Icons.person_outline_rounded,
                    label: 'Employee\nLeave',
                    isActive: _activeTab == _LeaveMainTab.employee,
                    onTap: () => setState(
                      () => _activeTab = _LeaveMainTab.employee,
                    ),
                  ),
                ),
              ],
            ),
          ),
          const SizedBox(height: 14),

          if (_isLoading)
            const Padding(
              padding: EdgeInsets.all(40),
              child: Center(child: CircularProgressIndicator()),
            )
          else if (_error != null)
            _LeaveStatusCard(
              child: Padding(
                padding: const EdgeInsets.all(20),
                child: Column(
                  children: [
                    Text(_error!, textAlign: TextAlign.center),
                    const SizedBox(height: 12),
                    OutlinedButton.icon(
                      onPressed: _loadLeaveData,
                      icon: const Icon(Icons.refresh_rounded, size: 16),
                      label: const Text('Retry'),
                    ),
                  ],
                ),
              ),
            )
          else if (_activeTab == _LeaveMainTab.approvals && isManager)
            _buildApprovalsTab()
          else if (_activeTab == _LeaveMainTab.calendar)
            _buildCalendarTab(isManager)
          else
            _buildEmployeeLeaveTab(auth),
        ],
      ),
    );
  }

  // ===========================================================================
  // TAB 1: TEAM LEAVE APPROVALS
  // ===========================================================================
  Widget _buildApprovalsTab() {
    final leaveOnly = _allLeaves.where((l) => !l.isRegularization).toList();
    final empNames = leaveOnly
        .map((l) => l.employeeName)
        .where((n) => n.isNotEmpty)
        .toSet()
        .toList()
      ..sort();
    final leaveTypes = leaveOnly
        .map((l) => l.leaveType)
        .where((t) => t.isNotEmpty)
        .toSet()
        .toList()
      ..sort();

    final filtered = leaveOnly.where((l) {
      if (_filterEmployee != null && l.employeeName != _filterEmployee) {
        return false;
      }
      if (_filterLeaveType != null && l.leaveType != _filterLeaveType) {
        return false;
      }
      if (_filterStatus != null && l.status != _filterStatus) {
        return false;
      }
      if (_filterDate != null && !l.coversDate(_filterDate!)) {
        return false;
      }
      return true;
    }).toList();

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        // Mobile Horizontal Filter Chips
        SingleChildScrollView(
          scrollDirection: Axis.horizontal,
          child: Row(
            children: [
              MobileFilterChip(
                label: _filterEmployee ?? 'All Employees',
                icon: Icons.person_outline_rounded,
                isActive: _filterEmployee != null,
                onTap: () => showMobileOptionSheet<String>(
                  context: context,
                  title: 'Filter by Employee',
                  allLabel: 'All Employees',
                  selectedValue: _filterEmployee,
                  options: empNames
                      .map((n) => MobileOption<String?>(value: n, label: n))
                      .toList(),
                  onSelected: (v) => setState(() => _filterEmployee = v),
                ),
                onClear: _filterEmployee != null
                    ? () => setState(() => _filterEmployee = null)
                    : null,
              ),
              const SizedBox(width: 8),
              MobileFilterChip(
                label: _filterLeaveType ?? 'All Leave Types',
                icon: Icons.category_outlined,
                isActive: _filterLeaveType != null,
                onTap: () => showMobileOptionSheet<String>(
                  context: context,
                  title: 'Filter by Leave Type',
                  allLabel: 'All Leave Types',
                  selectedValue: _filterLeaveType,
                  options: leaveTypes
                      .map((t) => MobileOption<String?>(value: t, label: t))
                      .toList(),
                  onSelected: (v) => setState(() => _filterLeaveType = v),
                ),
                onClear: _filterLeaveType != null
                    ? () => setState(() => _filterLeaveType = null)
                    : null,
              ),
              const SizedBox(width: 8),
              MobileFilterChip(
                label: _filterStatus != null
                    ? leaveStatusStyle(_filterStatus!).label
                    : 'All Statuses',
                icon: Icons.verified_outlined,
                isActive: _filterStatus != null,
                onTap: () => showMobileOptionSheet<LeaveStatus>(
                  context: context,
                  title: 'Filter by Status',
                  allLabel: 'All Statuses',
                  selectedValue: _filterStatus,
                  options: LeaveStatus.values
                      .map(
                        (s) => MobileOption<LeaveStatus?>(
                          value: s,
                          label: leaveStatusStyle(s).label,
                        ),
                      )
                      .toList(),
                  onSelected: (v) => setState(() => _filterStatus = v),
                ),
                onClear: _filterStatus != null
                    ? () => setState(() => _filterStatus = null)
                    : null,
              ),
              const SizedBox(width: 8),
              MobileFilterChip(
                label: _filterDate != null
                    ? DateFormat('dd/MM/yyyy').format(_filterDate!)
                    : 'Date Filter',
                icon: Icons.calendar_today_outlined,
                isActive: _filterDate != null,
                onTap: () async {
                  final picked = await showDatePicker(
                    context: context,
                    initialDate: _filterDate ?? _now,
                    firstDate: DateTime(2020),
                    lastDate: DateTime(2032),
                  );
                  if (picked != null) {
                    setState(() => _filterDate = picked);
                  }
                },
                onClear: _filterDate != null
                    ? () => setState(() => _filterDate = null)
                    : null,
              ),
            ],
          ),
        ),
        const SizedBox(height: 12),

        if (filtered.isEmpty)
          const _LeaveStatusCard(
            child: Padding(
              padding: EdgeInsets.all(28),
              child: Center(
                child: Text(
                  'No leave requests match the selected filters.',
                  style: TextStyle(color: AppTheme.textSecondary),
                ),
              ),
            ),
          )
        else
          ...filtered.map(
            (rec) => Padding(
              padding: const EdgeInsets.only(bottom: 10),
              child: _TeamLeaveRequestCard(
                record: rec,
                onTap: () => showLeaveDetailsDialog(
                  context,
                  record: rec,
                  canApprove: true,
                  onStatusAction: _updateLeaveStatus,
                ),
              ),
            ),
          ),
      ],
    );
  }

  // ===========================================================================
  // TAB 2: COMPANY CALENDAR
  // ===========================================================================
  Widget _buildCalendarTab(bool isManager) {
    final firstOfMonth = DateTime(_calendarMonth.year, _calendarMonth.month, 1);
    final daysInMonth =
        DateUtils.getDaysInMonth(_calendarMonth.year, _calendarMonth.month);
    // Sunday = 0 .. Saturday = 6
    final leadingEmpty = firstOfMonth.weekday % 7;
    final totalCells = ((leadingEmpty + daysInMonth + 6) ~/ 7) * 7;
    final gridStart = firstOfMonth.subtract(Duration(days: leadingEmpty));

    final selectedDayLeaves = _leavesForDate(_selectedCalendarDay);

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        // Month Navigator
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
                onPressed: () => setState(() {
                  _calendarMonth = DateTime(
                    _calendarMonth.year,
                    _calendarMonth.month - 1,
                    1,
                  );
                }),
                icon: const Icon(Icons.chevron_left_rounded, size: 22),
              ),
              Expanded(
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
                      DateFormat('MMMM yyyy').format(_calendarMonth),
                      style: const TextStyle(
                        fontSize: 15,
                        fontWeight: FontWeight.w700,
                        color: AppTheme.textPrimary,
                      ),
                    ),
                  ],
                ),
              ),
              IconButton(
                onPressed: () => setState(() {
                  _calendarMonth = DateTime(
                    _calendarMonth.year,
                    _calendarMonth.month + 1,
                    1,
                  );
                }),
                icon: const Icon(Icons.chevron_right_rounded, size: 22),
              ),
            ],
          ),
        ),
        const SizedBox(height: 10),

        // Legend
        Wrap(
          spacing: 14,
          runSpacing: 8,
          crossAxisAlignment: WrapCrossAlignment.center,
          children: [
            const _DotLegend(color: Color(0xFF34D399), label: 'Approved'),
            const _DotLegend(color: Color(0xFFFBBF24), label: 'Pending'),
            const _DotLegend(color: Color(0xFFF472B6), label: 'Rejected'),
            const _DotLegend(color: Color(0xFFCBD5E1), label: 'Cancelled'),
            const _DotLegend(color: Color(0xFFC4B5FD), label: 'Holiday'),
            const _DotLegend(color: Color(0xFFE2E8F0), label: 'Leave'),
            Row(
              mainAxisSize: MainAxisSize.min,
              children: [
                Container(
                  width: 20,
                  height: 12,
                  decoration: BoxDecoration(
                    color: const Color(0xFFF1F5F9),
                    borderRadius: BorderRadius.circular(3),
                    border: Border.all(color: const Color(0xFF94A3B8)),
                  ),
                ),
                const SizedBox(width: 5),
                const Text(
                  'Regularization',
                  style: TextStyle(fontSize: 11.5, color: AppTheme.textSecondary),
                ),
              ],
            ),
          ],
        ),
        const SizedBox(height: 10),

        // Calendar Card
        Container(
          decoration: BoxDecoration(
            color: Colors.white,
            borderRadius: BorderRadius.circular(16),
            border: Border.all(color: AppTheme.borderColor),
          ),
          clipBehavior: Clip.antiAlias,
          child: Column(
            children: [
              // Weekday Header
              Container(
                padding: const EdgeInsets.symmetric(vertical: 8),
                decoration: const BoxDecoration(
                  color: Color(0xFFF8FAFC),
                  border: Border(bottom: BorderSide(color: AppTheme.borderColor)),
                ),
                child: const Row(
                  children: [
                    _WeekdayHeader('SUN', isSunday: true),
                    _WeekdayHeader('MON'),
                    _WeekdayHeader('TUE'),
                    _WeekdayHeader('WED'),
                    _WeekdayHeader('THU'),
                    _WeekdayHeader('FRI'),
                    _WeekdayHeader('SAT'),
                  ],
                ),
              ),

              // Weeks
              for (int w = 0; w < totalCells ~/ 7; w++)
                IntrinsicHeight(
                  child: Row(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      for (int d = 0; d < 7; d++)
                        _buildCalendarDayCell(
                          gridStart.add(Duration(days: w * 7 + d)),
                          isManager: isManager,
                        ),
                    ],
                  ),
                ),
            ],
          ),
        ),
        const SizedBox(height: 12),

        // Bottom View Leave List pill
        InkWell(
          onTap: () => showLeavesOnDateSheet(
            context,
            date: _selectedCalendarDay,
            records: selectedDayLeaves,
            canApprove: isManager,
            onStatusAction: _updateLeaveStatus,
          ),
          borderRadius: BorderRadius.circular(14),
          child: Container(
            padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 13),
            decoration: BoxDecoration(
              color: const Color(0xFFECFDF5),
              borderRadius: BorderRadius.circular(14),
              border: Border.all(color: const Color(0xFFD1FAE5)),
            ),
            child: Row(
              children: [
                const Icon(
                  Icons.calendar_today_outlined,
                  size: 18,
                  color: Color(0xFF047857),
                ),
                const SizedBox(width: 10),
                Expanded(
                  child: Text(
                    'View Leave List for ${DateFormat('d MMM yyyy').format(_selectedCalendarDay)}',
                    textAlign: TextAlign.center,
                    style: const TextStyle(
                      fontSize: 13.5,
                      fontWeight: FontWeight.w700,
                      color: AppTheme.textPrimary,
                    ),
                  ),
                ),
                const Icon(
                  Icons.chevron_right_rounded,
                  size: 20,
                  color: AppTheme.textPrimary,
                ),
              ],
            ),
          ),
        ),
      ],
    );
  }

  List<LeaveRecord> _leavesForDate(DateTime day) {
    return _allLeaves.where((r) => r.coversDate(day)).toList();
  }

  Widget _buildCalendarDayCell(DateTime day, {required bool isManager}) {
    final inCurrentMonth = day.month == _calendarMonth.month;
    final isSunday = day.weekday == DateTime.sunday;
    final isSelected = day.year == _selectedCalendarDay.year &&
        day.month == _selectedCalendarDay.month &&
        day.day == _selectedCalendarDay.day;
    final iso = _fmtIso(day);
    final isHoliday = _holidayDates.contains(iso);
    final dayLeaves = inCurrentMonth ? _leavesForDate(day) : <LeaveRecord>[];

    return Expanded(
      child: InkWell(
        onTap: () {
          setState(() => _selectedCalendarDay = day);
          if (dayLeaves.isNotEmpty) {
            showLeavesOnDateSheet(
              context,
              date: day,
              records: dayLeaves,
              canApprove: isManager,
              onStatusAction: _updateLeaveStatus,
            );
          }
        },
        child: Container(
          constraints: const BoxConstraints(minHeight: 68),
          padding: const EdgeInsets.fromLTRB(3, 4, 3, 4),
          decoration: BoxDecoration(
            color: isSelected ? const Color(0xFFF0FDF4) : Colors.white,
            border: Border.all(
              color: isSelected
                  ? const Color(0xFF059669)
                  : const Color(0xFFF1F5F9),
              width: isSelected ? 1.6 : 0.6,
            ),
          ),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Align(
                alignment: Alignment.topRight,
                child: Padding(
                  padding: const EdgeInsets.only(right: 2),
                  child: Text(
                    '${day.day}',
                    style: TextStyle(
                      fontSize: 12,
                      fontWeight: FontWeight.w700,
                      color: !inCurrentMonth
                          ? (isSunday
                              ? const Color(0xFFFDA4AF)
                              : const Color(0xFFCBD5E1))
                          : (isSunday
                              ? const Color(0xFFE11D48)
                              : AppTheme.textPrimary),
                    ),
                  ),
                ),
              ),
              if (isHoliday && inCurrentMonth) ...[
                const SizedBox(height: 2),
                _CalendarChip(
                  text: _holidayNames[iso] ?? 'Holiday',
                  bg: const Color(0xFFEDE9FE),
                  fg: const Color(0xFF6D28D9),
                ),
              ],
              ...dayLeaves.take(2).map((l) {
                final st = leaveStatusStyle(l.status);
                return Padding(
                  padding: const EdgeInsets.only(top: 2),
                  child: _CalendarChip(
                    text: l.shortCalendarName,
                    bg: st.bgColor,
                    fg: st.textColor,
                    hasBorder: l.isRegularization,
                  ),
                );
              }),
              if (dayLeaves.length > 2)
                Padding(
                  padding: const EdgeInsets.only(top: 2),
                  child: Text(
                    '+${dayLeaves.length - 2} more',
                    textAlign: TextAlign.center,
                    style: const TextStyle(
                      fontSize: 8.5,
                      fontWeight: FontWeight.w700,
                      color: AppTheme.textSecondary,
                    ),
                  ),
                ),
            ],
          ),
        ),
      ),
    );
  }

  // ===========================================================================
  // TAB 3: EMPLOYEE LEAVE (Overview, Balance Breakdown, My Leaves, Apply Leave)
  // ===========================================================================
  Widget _buildEmployeeLeaveTab(AuthProvider auth) {
    final isManager = auth.isHrOrAdmin;
    final selectedEmp = _employees.isEmpty
        ? AttendanceEmployee(
            key: 'self',
            code: '-',
            name: auth.userName,
            company: '',
            department: '',
          )
        : _employees.firstWhere(
            (e) => e.key == _selectedEmployeeKey,
            orElse: () => _employees.first,
          );

    // Filter leaves for the selected employee
    final empLeaves = (_selectedEmployeeKey == null && !isManager)
        ? _myLeaves
        : _allLeaves.where((l) => l.employeeKey == selectedEmp.key).toList();

    final isSelfSelected =
        selectedEmp.name.toLowerCase() == auth.userName.toLowerCase();

    // If user drilled into a specific code (PL, SL, EML, CL, LOP, WVR), show Image 3 right panel!
    if (_employeeSubTab != 'Overview' && _employeeSubTab != 'All') {
      return _buildLeaveTypeDetailView(
        emp: selectedEmp,
        empLeaves: empLeaves,
        code: _employeeSubTab,
        isManager: isManager,
      );
    }

    final balances = _buildEmployeeBalances(empLeaves, _periodAnchor.year);
    final periodLeaves = _filterLeavesByPeriod(empLeaves);

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        // + My Leaves / + Apply for Leave pill bar (Image 1 middle panel)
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
                child: InkWell(
                  onTap: () {
                    final selfMatch = _employees.where(
                      (e) =>
                          e.name.toLowerCase() == auth.userName.toLowerCase(),
                    );
                    setState(() {
                      if (selfMatch.isNotEmpty) {
                        _selectedEmployeeKey = selfMatch.first.key;
                      }
                      _employeeSubTab = 'All';
                    });
                  },
                  borderRadius: BorderRadius.circular(20),
                  child: Container(
                    padding: const EdgeInsets.symmetric(
                      horizontal: 8,
                      vertical: 9,
                    ),
                    decoration: BoxDecoration(
                      color: isSelfSelected || _employeeSubTab == 'All'
                          ? const Color(0xFF059669)
                          : Colors.transparent,
                      borderRadius: BorderRadius.circular(20),
                    ),
                    child: Row(
                      mainAxisAlignment: MainAxisAlignment.center,
                      children: [
                        Icon(
                          Icons.add_rounded,
                          size: 16,
                          color: isSelfSelected || _employeeSubTab == 'All'
                              ? Colors.white
                              : AppTheme.textPrimary,
                        ),
                        const SizedBox(width: 5),
                        Flexible(
                          child: Text(
                            'My Leaves',
                            maxLines: 1,
                            overflow: TextOverflow.ellipsis,
                            style: TextStyle(
                              fontSize: 13,
                              fontWeight: FontWeight.w700,
                              color: isSelfSelected || _employeeSubTab == 'All'
                                  ? Colors.white
                                  : AppTheme.textPrimary,
                            ),
                          ),
                        ),
                      ],
                    ),
                  ),
                ),
              ),
              Expanded(
                child: InkWell(
                  onTap: _handleApplyLeave,
                  borderRadius: BorderRadius.circular(20),
                  child: const Padding(
                    padding: EdgeInsets.symmetric(horizontal: 8, vertical: 9),
                    child: Row(
                      mainAxisAlignment: MainAxisAlignment.center,
                      children: [
                        Icon(
                          Icons.add_rounded,
                          size: 16,
                          color: AppTheme.textPrimary,
                        ),
                        SizedBox(width: 5),
                        Flexible(
                          child: Text(
                            'Apply for Leave',
                            maxLines: 1,
                            overflow: TextOverflow.ellipsis,
                            style: TextStyle(
                              fontSize: 13,
                              fontWeight: FontWeight.w700,
                              color: AppTheme.textPrimary,
                            ),
                          ),
                        ),
                      ],
                    ),
                  ),
                ),
              ),
            ],
          ),
        ),
        const SizedBox(height: 12),

        // Employee Dropdown Row
        if (isManager && _employees.isNotEmpty) ...[
          Row(
            children: [
              const SizedBox(
                width: 68,
                child: Text(
                  'Employee',
                  style: TextStyle(
                    fontSize: 13,
                    fontWeight: FontWeight.w500,
                    color: AppTheme.textSecondary,
                  ),
                ),
              ),
              Expanded(
                child: Container(
                  height: 42,
                  padding: const EdgeInsets.symmetric(horizontal: 12),
                  decoration: BoxDecoration(
                    color: Colors.white,
                    borderRadius: BorderRadius.circular(14),
                    border: Border.all(color: AppTheme.borderColor),
                  ),
                  child: DropdownButtonHideUnderline(
                    child: DropdownButton<String>(
                      value: selectedEmp.key,
                      isExpanded: true,
                      icon: const Icon(Icons.keyboard_arrow_down_rounded, size: 18),
                      items: _employees
                          .map(
                            (e) => DropdownMenuItem<String>(
                              value: e.key,
                              child: Row(
                                children: [
                                  const Icon(
                                    Icons.person_outline_rounded,
                                    size: 16,
                                    color: AppTheme.textSecondary,
                                  ),
                                  const SizedBox(width: 8),
                                  Expanded(
                                    child: Text(
                                      e.name,
                                      overflow: TextOverflow.ellipsis,
                                      style: const TextStyle(
                                        fontSize: 13,
                                        fontWeight: FontWeight.w600,
                                      ),
                                    ),
                                  ),
                                ],
                              ),
                            ),
                          )
                          .toList(),
                      onChanged: (v) {
                        if (v != null) setState(() => _selectedEmployeeKey = v);
                      },
                    ),
                  ),
                ),
              ),
            ],
          ),
          const SizedBox(height: 10),
        ],

        // Period Row
        Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            const Padding(
              padding: EdgeInsets.only(top: 10),
              child: SizedBox(
                width: 68,
                child: Text(
                  'Period',
                  style: TextStyle(
                    fontSize: 13,
                    fontWeight: FontWeight.w500,
                    color: AppTheme.textSecondary,
                  ),
                ),
              ),
            ),
            Expanded(
              child: Column(
                children: [
                  Container(
                    padding: const EdgeInsets.all(3),
                    decoration: BoxDecoration(
                      color: Colors.white,
                      borderRadius: BorderRadius.circular(20),
                      border: Border.all(color: AppTheme.borderColor),
                    ),
                    child: Row(
                      children: [
                        _PeriodChip(
                          label: 'Day',
                          isActive: _periodMode == _EmployeePeriodMode.day,
                          onTap: () => setState(
                            () => _periodMode = _EmployeePeriodMode.day,
                          ),
                        ),
                        _PeriodChip(
                          label: 'Month',
                          isActive: _periodMode == _EmployeePeriodMode.month,
                          onTap: () => setState(
                            () => _periodMode = _EmployeePeriodMode.month,
                          ),
                        ),
                        _PeriodChip(
                          label: 'Year',
                          isActive: _periodMode == _EmployeePeriodMode.year,
                          onTap: () => setState(
                            () => _periodMode = _EmployeePeriodMode.year,
                          ),
                        ),
                        _PeriodChip(
                          label: 'Range',
                          isActive: _periodMode == _EmployeePeriodMode.range,
                          onTap: () async {
                            final picked = await showDateRangePicker(
                              context: context,
                              initialDateRange: _periodRange ??
                                  DateTimeRange(
                                    start: DateTime(_now.year, _now.month, 1),
                                    end: _now,
                                  ),
                              firstDate: DateTime(2020),
                              lastDate: DateTime(2032),
                            );
                            if (picked != null) {
                              setState(() {
                                _periodMode = _EmployeePeriodMode.range;
                                _periodRange = picked;
                              });
                            }
                          },
                        ),
                      ],
                    ),
                  ),
                  const SizedBox(height: 8),
                  _buildPeriodSelectorBox(),
                ],
              ),
            ),
          ],
        ),
        const SizedBox(height: 12),

        // Category Sub-Tabs (Overview, PL, SL, EML, LOP, WVR, All)
        SingleChildScrollView(
          scrollDirection: Axis.horizontal,
          child: Row(
            children: ['Overview', 'PL', 'SL', 'EML', 'LOP', 'WVR', 'All']
                .map((tab) {
              final active = _employeeSubTab == tab;
              return Padding(
                padding: const EdgeInsets.only(right: 6),
                child: InkWell(
                  onTap: () => setState(() => _employeeSubTab = tab),
                  borderRadius: BorderRadius.circular(20),
                  child: Container(
                    padding: const EdgeInsets.symmetric(
                      horizontal: 14,
                      vertical: 8,
                    ),
                    decoration: BoxDecoration(
                      color: active ? const Color(0xFF334155) : Colors.white,
                      borderRadius: BorderRadius.circular(20),
                      border: Border.all(
                        color: active
                            ? const Color(0xFF334155)
                            : AppTheme.borderColor,
                      ),
                    ),
                    child: Text(
                      tab,
                      style: TextStyle(
                        fontSize: 12.5,
                        fontWeight: FontWeight.w700,
                        color: active ? Colors.white : AppTheme.textPrimary,
                      ),
                    ),
                  ),
                ),
              );
            }).toList(),
          ),
        ),
        const SizedBox(height: 12),

        if (_employeeSubTab == 'Overview')
          _buildLeaveBalanceOverviewCard(selectedEmp, balances)
        else
          _buildEmployeeAllLeavesList(periodLeaves, isManager),
      ],
    );
  }

  Widget _buildPeriodSelectorBox() {
    String label;
    if (_periodMode == _EmployeePeriodMode.day) {
      label = DateFormat('dd MMM yyyy').format(_periodAnchor);
    } else if (_periodMode == _EmployeePeriodMode.month) {
      label = DateFormat('MMMM yyyy').format(_periodAnchor);
    } else if (_periodMode == _EmployeePeriodMode.range && _periodRange != null) {
      label =
          '${DateFormat('dd MMM').format(_periodRange!.start)} – ${DateFormat('dd MMM yyyy').format(_periodRange!.end)}';
    } else {
      label = 'Jan ${_periodAnchor.year} – Dec ${_periodAnchor.year}';
    }

    return InkWell(
      onTap: () async {
        if (_periodMode == _EmployeePeriodMode.range) {
          final picked = await showDateRangePicker(
            context: context,
            initialDateRange: _periodRange ??
                DateTimeRange(
                  start: DateTime(_now.year, _now.month, 1),
                  end: _now,
                ),
            firstDate: DateTime(2020),
            lastDate: DateTime(2032),
          );
          if (picked != null) setState(() => _periodRange = picked);
          return;
        }
        final picked = await showDatePicker(
          context: context,
          initialDate: _periodAnchor,
          firstDate: DateTime(2020),
          lastDate: DateTime(2032),
        );
        if (picked != null) {
          setState(() {
            _periodAnchor = picked;
            _historyYear = picked.year;
          });
        }
      },
      borderRadius: BorderRadius.circular(14),
      child: Container(
        height: 40,
        padding: const EdgeInsets.symmetric(horizontal: 12),
        decoration: BoxDecoration(
          color: Colors.white,
          borderRadius: BorderRadius.circular(14),
          border: Border.all(color: AppTheme.borderColor),
        ),
        child: Row(
          children: [
            const Icon(
              Icons.calendar_today_outlined,
              size: 15,
              color: AppTheme.textPrimary,
            ),
            const SizedBox(width: 8),
            Expanded(
              child: Text(
                label,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: const TextStyle(
                  fontSize: 13,
                  fontWeight: FontWeight.w600,
                  color: AppTheme.textPrimary,
                ),
              ),
            ),
            const Icon(
              Icons.keyboard_arrow_down_rounded,
              size: 18,
              color: AppTheme.textSecondary,
            ),
          ],
        ),
      ),
    );
  }

  List<LeaveRecord> _filterLeavesByPeriod(List<LeaveRecord> leaves) {
    return leaves.where((l) {
      final start = DateTime.tryParse(l.startDateIso);
      if (start == null) return true;
      switch (_periodMode) {
        case _EmployeePeriodMode.day:
          return start.year == _periodAnchor.year &&
              start.month == _periodAnchor.month &&
              start.day == _periodAnchor.day;
        case _EmployeePeriodMode.month:
          return start.year == _periodAnchor.year &&
              start.month == _periodAnchor.month;
        case _EmployeePeriodMode.year:
          return start.year == _periodAnchor.year;
        case _EmployeePeriodMode.range:
          if (_periodRange == null) return true;
          final s = DateTime(_periodRange!.start.year, _periodRange!.start.month, _periodRange!.start.day);
          final e = DateTime(_periodRange!.end.year, _periodRange!.end.month, _periodRange!.end.day);
          return !start.isBefore(s) && !start.isAfter(e);
      }
    }).toList();
  }

  List<LeaveBalanceRow> _buildEmployeeBalances(
    List<LeaveRecord> empLeaves,
    int year,
  ) {
    const defaults = <String, (String, int)>{
      'PL': ('Paid Leave', 12),
      'SL': ('Sick Leave', 6),
      'EML': ('Emergency Leave', 8),
      'CL': ('Compensatory Leave', 1),
      'LOP': ('LOP (Loss of Pay)', 0),
      'WVR': ('Waiver', 36),
    };

    final apiMap = <String, LeaveBalanceRow>{
      for (final b in _apiBalances) b.code: b,
    };

    final yearLeaves = empLeaves.where((l) {
      final dt = DateTime.tryParse(l.startDateIso);
      return dt == null || dt.year == year;
    }).toList();

    return defaults.entries.map((entry) {
      final code = entry.key;
      final label = entry.value.$1;
      final defaultGranted = entry.value.$2;
      final fromApi = apiMap[code];

      final approvedDays = yearLeaves
          .where((l) =>
              l.leaveTypeCode == code && l.status == LeaveStatus.approved)
          .fold<int>(0, (sum, l) => sum + l.durationDays);
      final pendingDays = yearLeaves
          .where((l) =>
              l.leaveTypeCode == code && l.status == LeaveStatus.pending)
          .fold<int>(0, (sum, l) => sum + l.durationDays);

      if (fromApi != null) {
        return fromApi;
      }

      final available = (defaultGranted - approvedDays).clamp(0, 999);
      final balance = (defaultGranted - approvedDays - pendingDays).clamp(0, 999);
      return LeaveBalanceRow(
        code: code,
        leaveType: label,
        granted: defaultGranted,
        available: available,
        applied: pendingDays,
        balance: balance,
      );
    }).toList();
  }

  Widget _buildLeaveBalanceOverviewCard(
    AttendanceEmployee emp,
    List<LeaveBalanceRow> rows,
  ) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Padding(
          padding: const EdgeInsets.fromLTRB(2, 2, 2, 10),
          child: Text(
            '${emp.name} — Leave Balance (${_periodAnchor.year})',
            style: const TextStyle(
              fontSize: 15.5,
              fontWeight: FontWeight.w800,
              color: AppTheme.textPrimary,
            ),
          ),
        ),
        ...rows.map((row) {
          final meta = metaForLeaveType(row.leaveType);
          return Padding(
            padding: const EdgeInsets.only(bottom: 10),
            child: Material(
              color: Colors.white,
              borderRadius: BorderRadius.circular(16),
              child: InkWell(
                onTap: () => setState(() => _employeeSubTab = row.code),
                borderRadius: BorderRadius.circular(16),
                child: Container(
                  padding: const EdgeInsets.all(14),
                  decoration: BoxDecoration(
                    borderRadius: BorderRadius.circular(16),
                    border: Border.all(color: AppTheme.borderColor),
                  ),
                  child: Column(
                    children: [
                      Row(
                        children: [
                          Container(
                            padding: const EdgeInsets.symmetric(
                              horizontal: 9,
                              vertical: 5,
                            ),
                            decoration: BoxDecoration(
                              color: meta.bgColor,
                              borderRadius: BorderRadius.circular(8),
                            ),
                            child: Text(
                              row.code,
                              style: TextStyle(
                                fontSize: 11.5,
                                fontWeight: FontWeight.w800,
                                color: meta.accentColor,
                              ),
                            ),
                          ),
                          const SizedBox(width: 10),
                          Expanded(
                            child: Text(
                              row.leaveType,
                              style: const TextStyle(
                                fontSize: 15,
                                fontWeight: FontWeight.w700,
                                color: AppTheme.textPrimary,
                              ),
                            ),
                          ),
                          const Icon(
                            Icons.chevron_right_rounded,
                            size: 20,
                            color: Color(0xFF94A3B8),
                          ),
                        ],
                      ),
                      const SizedBox(height: 10),
                      Container(
                        padding: const EdgeInsets.symmetric(vertical: 8),
                        decoration: BoxDecoration(
                          color: const Color(0xFFF8FAFC),
                          borderRadius: BorderRadius.circular(12),
                        ),
                        child: Row(
                          children: [
                            _BalanceMiniStat(
                              label: 'Granted',
                              value: '${row.granted}',
                              color: AppTheme.textPrimary,
                            ),
                            _BalanceMiniStat(
                              label: 'Available',
                              value: '${row.available}',
                              color: const Color(0xFF059669),
                            ),
                            _BalanceMiniStat(
                              label: 'Applied',
                              value: '${row.applied}',
                              color: const Color(0xFFD97706),
                            ),
                            _BalanceMiniStat(
                              label: 'Balance',
                              value: '${row.balance}',
                              color: AppTheme.textPrimary,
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

  Widget _buildLeaveTypeDetailView({
    required AttendanceEmployee emp,
    required List<LeaveRecord> empLeaves,
    required String code,
    required bool isManager,
  }) {
    final balances = _buildEmployeeBalances(empLeaves, _historyYear);
    final bal = balances.firstWhere(
      (b) => b.code == code,
      orElse: () => LeaveBalanceRow(
        code: code,
        leaveType: metaForLeaveType(code).displayName,
        granted: 0,
        available: 0,
        applied: 0,
        balance: 0,
      ),
    );
    final history = empLeaves.where((l) {
      if (l.leaveTypeCode != code) return false;
      final dt = DateTime.tryParse(l.startDateIso);
      return dt == null || dt.year == _historyYear;
    }).toList();

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        // Back Title Row
        Row(
          children: [
            IconButton(
              onPressed: () => setState(() => _employeeSubTab = 'Overview'),
              icon: const Icon(Icons.chevron_left_rounded, size: 26),
              padding: EdgeInsets.zero,
              constraints: const BoxConstraints(),
            ),
            const SizedBox(width: 8),
            Expanded(
              child: Text(
                '${bal.leaveType} (${bal.code})',
                style: const TextStyle(
                  fontSize: 18,
                  fontWeight: FontWeight.w800,
                  color: AppTheme.textPrimary,
                ),
              ),
            ),
          ],
        ),
        const SizedBox(height: 12),

        // Employee Card
        Container(
          padding: const EdgeInsets.all(14),
          decoration: BoxDecoration(
            color: Colors.white,
            borderRadius: BorderRadius.circular(16),
            border: Border.all(color: AppTheme.borderColor),
          ),
          child: Row(
            children: [
              CircleAvatar(
                radius: 23,
                backgroundColor: const Color(0xFFDCFCE7),
                child: Text(
                  emp.initials,
                  style: const TextStyle(
                    fontSize: 15,
                    fontWeight: FontWeight.w700,
                    color: Color(0xFF047857),
                  ),
                ),
              ),
              const SizedBox(width: 12),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      emp.name,
                      style: const TextStyle(
                        fontSize: 16,
                        fontWeight: FontWeight.w700,
                        color: AppTheme.textPrimary,
                      ),
                    ),
                    if (emp.department.isNotEmpty) ...[
                      const SizedBox(height: 2),
                      Row(
                        children: [
                          const Icon(
                            Icons.school_outlined,
                            size: 14,
                            color: AppTheme.textSecondary,
                          ),
                          const SizedBox(width: 5),
                          Text(
                            'Department: ${emp.department}',
                            style: const TextStyle(
                              fontSize: 12.5,
                              color: AppTheme.textSecondary,
                            ),
                          ),
                        ],
                      ),
                    ],
                  ],
                ),
              ),
            ],
          ),
        ),
        const SizedBox(height: 12),

        // Balance Summary Card
        Container(
          padding: const EdgeInsets.all(14),
          decoration: BoxDecoration(
            color: const Color(0xFFF0FDF4),
            borderRadius: BorderRadius.circular(16),
            border: Border.all(color: const Color(0xFFD1FAE5)),
          ),
          child: Column(
            children: [
              Row(
                children: [
                  Container(
                    padding: const EdgeInsets.all(8),
                    decoration: BoxDecoration(
                      color: const Color(0xFFDCFCE7),
                      borderRadius: BorderRadius.circular(10),
                    ),
                    child: const Icon(
                      Icons.calendar_today_outlined,
                      size: 18,
                      color: Color(0xFF047857),
                    ),
                  ),
                  const SizedBox(width: 12),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          '${bal.leaveType} (${bal.code})',
                          style: const TextStyle(
                            fontSize: 15,
                            fontWeight: FontWeight.w700,
                            color: AppTheme.textPrimary,
                          ),
                        ),
                        Text(
                          'Leave balance for $_historyYear',
                          style: const TextStyle(
                            fontSize: 12,
                            color: AppTheme.textSecondary,
                          ),
                        ),
                      ],
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 12),
              Container(
                padding: const EdgeInsets.symmetric(vertical: 12),
                decoration: BoxDecoration(
                  color: Colors.white,
                  borderRadius: BorderRadius.circular(12),
                  border: Border.all(color: const Color(0xFFE2E8F0)),
                ),
                child: Row(
                  children: [
                    _BalanceStatCol(
                      label: 'Granted',
                      value: '${bal.granted}',
                      color: AppTheme.textPrimary,
                    ),
                    _BalanceStatCol(
                      label: 'Available',
                      value: '${bal.available}',
                      color: const Color(0xFF059669),
                    ),
                    _BalanceStatCol(
                      label: 'Applied',
                      value: '${bal.applied}',
                      color: const Color(0xFFD97706),
                    ),
                    _BalanceStatCol(
                      label: 'Balance',
                      value: '${bal.balance}',
                      color: AppTheme.textPrimary,
                    ),
                  ],
                ),
              ),
            ],
          ),
        ),
        const SizedBox(height: 16),

        // Leave History Header + Year Dropdown
        Row(
          children: [
            const Expanded(
              child: Text(
                'Leave History',
                style: TextStyle(
                  fontSize: 16,
                  fontWeight: FontWeight.w800,
                  color: AppTheme.textPrimary,
                ),
              ),
            ),
            Container(
              height: 36,
              padding: const EdgeInsets.symmetric(horizontal: 10),
              decoration: BoxDecoration(
                color: Colors.white,
                borderRadius: BorderRadius.circular(18),
                border: Border.all(color: AppTheme.borderColor),
              ),
              child: DropdownButtonHideUnderline(
                child: DropdownButton<int>(
                  value: _historyYear,
                  icon: const Icon(Icons.keyboard_arrow_down_rounded, size: 16),
                  items: [_now.year - 1, _now.year, _now.year + 1]
                      .map(
                        (y) => DropdownMenuItem<int>(
                          value: y,
                          child: Row(
                            children: [
                              const Icon(Icons.calendar_today_outlined, size: 13),
                              const SizedBox(width: 5),
                              Text(
                                '$y',
                                style: const TextStyle(
                                  fontSize: 12.5,
                                  fontWeight: FontWeight.w600,
                                ),
                              ),
                            ],
                          ),
                        ),
                      )
                      .toList(),
                  onChanged: (v) {
                    if (v != null) setState(() => _historyYear = v);
                  },
                ),
              ),
            ),
          ],
        ),
        const SizedBox(height: 10),

        _buildEmployeeAllLeavesList(history, isManager),
      ],
    );
  }

  Widget _buildEmployeeAllLeavesList(
    List<LeaveRecord> leaves,
    bool isManager,
  ) {
    if (leaves.isEmpty) {
      return const _LeaveStatusCard(
        child: Padding(
          padding: EdgeInsets.all(26),
          child: Center(
            child: Text(
              'No leave history found for this period.',
              style: TextStyle(color: AppTheme.textSecondary),
            ),
          ),
        ),
      );
    }

    return Column(
      children: leaves.map((rec) {
        final meta = metaForLeaveType(rec.leaveType);
        final statusStyle = leaveStatusStyle(rec.status);
        return Padding(
          padding: const EdgeInsets.only(bottom: 10),
          child: InkWell(
            onTap: () => showLeaveDetailsDialog(
              context,
              record: rec,
              canApprove: isManager,
              canCancel: !isManager,
              onStatusAction: _updateLeaveStatus,
              onCancel: _cancelLeave,
            ),
            borderRadius: BorderRadius.circular(16),
            child: Container(
              padding: const EdgeInsets.all(14),
              decoration: BoxDecoration(
                color: Colors.white,
                borderRadius: BorderRadius.circular(16),
                border: Border.all(color: AppTheme.borderColor),
              ),
              child: Row(
                children: [
                  CircleAvatar(
                    radius: 20,
                    backgroundColor: meta.bgColor,
                    child: Icon(
                      Icons.calendar_today_outlined,
                      size: 18,
                      color: meta.accentColor,
                    ),
                  ),
                  const SizedBox(width: 12),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          rec.leaveType,
                          style: const TextStyle(
                            fontSize: 14.5,
                            fontWeight: FontWeight.w700,
                            color: AppTheme.textPrimary,
                          ),
                        ),
                        const SizedBox(height: 2),
                        Text(
                          '${formatDateRange(rec.startDateIso, rec.endDateIso)} (${rec.durationLabel})',
                          style: const TextStyle(
                            fontSize: 12,
                            color: AppTheme.textSecondary,
                          ),
                        ),
                        if (rec.reason.isNotEmpty && rec.reason != '-') ...[
                          const SizedBox(height: 2),
                          Text(
                            rec.reason,
                            maxLines: 1,
                            overflow: TextOverflow.ellipsis,
                            style: const TextStyle(
                              fontSize: 12,
                              color: AppTheme.textPrimary,
                            ),
                          ),
                        ],
                      ],
                    ),
                  ),
                  const SizedBox(width: 8),
                  Column(
                    crossAxisAlignment: CrossAxisAlignment.end,
                    children: [
                      Row(
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          Container(
                            padding: const EdgeInsets.symmetric(
                              horizontal: 9,
                              vertical: 3,
                            ),
                            decoration: BoxDecoration(
                              color: statusStyle.bgColor,
                              borderRadius: BorderRadius.circular(10),
                            ),
                            child: Text(
                              statusStyle.label,
                              style: TextStyle(
                                fontSize: 10,
                                fontWeight: FontWeight.w800,
                                color: statusStyle.textColor,
                              ),
                            ),
                          ),
                          const SizedBox(width: 4),
                          const Icon(
                            Icons.chevron_right_rounded,
                            size: 18,
                            color: AppTheme.textSecondary,
                          ),
                        ],
                      ),
                    ],
                  ),
                ],
              ),
            ),
          ),
        );
      }).toList(),
    );
  }
}

// =============================================================================
// REUSABLE SUB-WIDGETS
// =============================================================================
class _LeaveSegmentTab extends StatelessWidget {
  final IconData icon;
  final String label;
  final int badgeCount;
  final bool isActive;
  final VoidCallback onTap;

  const _LeaveSegmentTab({
    required this.icon,
    required this.label,
    this.badgeCount = 0,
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
        padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 7),
        decoration: BoxDecoration(
          color: isActive ? const Color(0xFF334155) : Colors.transparent,
          borderRadius: BorderRadius.circular(20),
        ),
        child: Row(
          mainAxisAlignment: MainAxisAlignment.center,
          children: [
            Icon(
              icon,
              size: 15,
              color: isActive ? Colors.white : const Color(0xFF334155),
            ),
            const SizedBox(width: 5),
            Flexible(
              child: Text(
                label,
                textAlign: TextAlign.center,
                maxLines: 2,
                overflow: TextOverflow.ellipsis,
                style: TextStyle(
                  fontSize: 10.5,
                  height: 1.15,
                  fontWeight: FontWeight.w700,
                  color: isActive ? Colors.white : const Color(0xFF334155),
                ),
              ),
            ),
            if (badgeCount > 0) ...[
              const SizedBox(width: 4),
              Container(
                padding: const EdgeInsets.symmetric(horizontal: 5, vertical: 1),
                decoration: BoxDecoration(
                  color: isActive ? Colors.white : const Color(0xFF334155),
                  borderRadius: BorderRadius.circular(10),
                ),
                child: Text(
                  '$badgeCount',
                  style: TextStyle(
                    fontSize: 10,
                    fontWeight: FontWeight.w800,
                    color: isActive ? const Color(0xFF334155) : Colors.white,
                  ),
                ),
              ),
            ],
          ],
        ),
      ),
    );
  }
}

class _TeamLeaveRequestCard extends StatelessWidget {
  final LeaveRecord record;
  final VoidCallback onTap;

  const _TeamLeaveRequestCard({
    required this.record,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    final statusStyle = leaveStatusStyle(record.status);
    final typeMeta = metaForLeaveType(record.leaveType);

    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(16),
      child: Container(
        padding: const EdgeInsets.all(14),
        decoration: BoxDecoration(
          color: Colors.white,
          borderRadius: BorderRadius.circular(16),
          border: Border.all(color: AppTheme.borderColor),
        ),
        child: Row(
          children: [
            CircleAvatar(
              radius: 20,
              backgroundColor: typeMeta.bgColor.withValues(alpha: 0.75),
              child: Text(
                record.initials,
                style: TextStyle(
                  fontSize: 13,
                  fontWeight: FontWeight.w700,
                  color: typeMeta.accentColor,
                ),
              ),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      Expanded(
                        child: Text(
                          record.employeeName,
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          style: const TextStyle(
                            fontSize: 15,
                            fontWeight: FontWeight.w700,
                            color: AppTheme.textPrimary,
                          ),
                        ),
                      ),
                      Container(
                        padding: const EdgeInsets.symmetric(
                          horizontal: 9,
                          vertical: 3,
                        ),
                        decoration: BoxDecoration(
                          color: statusStyle.bgColor,
                          borderRadius: BorderRadius.circular(10),
                        ),
                        child: Text(
                          statusStyle.label,
                          style: TextStyle(
                            fontSize: 10,
                            fontWeight: FontWeight.w800,
                            color: statusStyle.textColor,
                          ),
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 3),
                  Text(
                    '${formatDateRange(record.startDateIso, record.endDateIso)} (${record.durationLabel})',
                    style: const TextStyle(
                      fontSize: 12,
                      color: AppTheme.textSecondary,
                    ),
                  ),
                  const SizedBox(height: 4),
                  Row(
                    children: [
                      Icon(
                        Icons.calendar_today_outlined,
                        size: 13,
                        color: typeMeta.accentColor,
                      ),
                      const SizedBox(width: 5),
                      Expanded(
                        child: Text(
                          '${record.leaveType} • ${record.reason}',
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          style: const TextStyle(
                            fontSize: 12,
                            fontWeight: FontWeight.w600,
                            color: AppTheme.textPrimary,
                          ),
                        ),
                      ),
                    ],
                  ),
                ],
              ),
            ),
            const SizedBox(width: 4),
            const Icon(
              Icons.chevron_right_rounded,
              size: 18,
              color: AppTheme.textSecondary,
            ),
          ],
        ),
      ),
    );
  }
}

class _BalanceMiniStat extends StatelessWidget {
  final String label;
  final String value;
  final Color color;

  const _BalanceMiniStat({
    required this.label,
    required this.value,
    required this.color,
  });

  @override
  Widget build(BuildContext context) {
    return Expanded(
      child: Column(
        children: [
          Text(
            label,
            style: const TextStyle(
              fontSize: 10.5,
              color: AppTheme.textSecondary,
            ),
          ),
          const SizedBox(height: 2),
          Text(
            value,
            style: TextStyle(
              fontSize: 14.5,
              fontWeight: FontWeight.w800,
              color: color,
            ),
          ),
        ],
      ),
    );
  }
}

class _DotLegend extends StatelessWidget {
  final Color color;
  final String label;

  const _DotLegend({required this.color, required this.label});

  @override
  Widget build(BuildContext context) {
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        Container(
          width: 10,
          height: 10,
          decoration: BoxDecoration(color: color, shape: BoxShape.circle),
        ),
        const SizedBox(width: 5),
        Text(
          label,
          style: const TextStyle(fontSize: 11.5, color: AppTheme.textSecondary),
        ),
      ],
    );
  }
}

class _WeekdayHeader extends StatelessWidget {
  final String label;
  final bool isSunday;

  const _WeekdayHeader(this.label, {this.isSunday = false});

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

class _CalendarChip extends StatelessWidget {
  final String text;
  final Color bg;
  final Color fg;
  final bool hasBorder;

  const _CalendarChip({
    required this.text,
    required this.bg,
    required this.fg,
    this.hasBorder = false,
  });

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 3, vertical: 2),
      decoration: BoxDecoration(
        color: bg,
        borderRadius: BorderRadius.circular(4),
        border: hasBorder ? Border.all(color: fg.withValues(alpha: 0.45), width: 0.7) : null,
      ),
      child: Text(
        text,
        maxLines: 1,
        overflow: TextOverflow.ellipsis,
        style: TextStyle(
          fontSize: 8.5,
          fontWeight: FontWeight.w700,
          color: fg,
        ),
      ),
    );
  }
}

class _PeriodChip extends StatelessWidget {
  final String label;
  final bool isActive;
  final VoidCallback onTap;

  const _PeriodChip({
    required this.label,
    required this.isActive,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    return Expanded(
      child: InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(16),
        child: Container(
          padding: const EdgeInsets.symmetric(vertical: 7),
          decoration: BoxDecoration(
            color: isActive ? const Color(0xFF334155) : Colors.transparent,
            borderRadius: BorderRadius.circular(16),
          ),
          child: Text(
            label,
            textAlign: TextAlign.center,
            style: TextStyle(
              fontSize: 12,
              fontWeight: FontWeight.w700,
              color: isActive ? Colors.white : AppTheme.textPrimary,
            ),
          ),
        ),
      ),
    );
  }
}

class _BalanceStatCol extends StatelessWidget {
  final String label;
  final String value;
  final Color color;

  const _BalanceStatCol({
    required this.label,
    required this.value,
    required this.color,
  });

  @override
  Widget build(BuildContext context) {
    return Expanded(
      child: Column(
        children: [
          Text(
            label,
            style: const TextStyle(
              fontSize: 11.5,
              color: AppTheme.textSecondary,
            ),
          ),
          const SizedBox(height: 4),
          Text(
            value,
            style: TextStyle(
              fontSize: 18,
              fontWeight: FontWeight.w800,
              color: color,
            ),
          ),
        ],
      ),
    );
  }
}

class _LeaveStatusCard extends StatelessWidget {
  final Widget child;

  const _LeaveStatusCard({required this.child});

  @override
  Widget build(BuildContext context) {
    return Container(
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: AppTheme.borderColor),
      ),
      child: child,
    );
  }
}
