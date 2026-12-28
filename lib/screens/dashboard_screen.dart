import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import 'package:provider/provider.dart';
import '../config/api_config.dart';
import '../providers/auth_provider.dart';
import '../services/api_client.dart';
import '../theme/app_theme.dart';
import '../widgets/dashboard_charts.dart';

class DashboardScreen extends StatefulWidget {
  final ValueChanged<int>? onAlertCountChanged;
  final VoidCallback? onOpenLeaves;
  final VoidCallback? onOpenAttendance;

  const DashboardScreen({
    super.key,
    this.onAlertCountChanged,
    this.onOpenLeaves,
    this.onOpenAttendance,
  });

  @override
  State<DashboardScreen> createState() => _DashboardScreenState();
}

class _DashboardScreenState extends State<DashboardScreen> {
  final ApiClient _api = ApiClient();

  bool _isLoading = true;
  String? _error;
  String _chartRange = 'week'; // 'week' | 'month' | 'year'

  List<Map<String, dynamic>> _weeklyRecords = [];
  List<Map<String, dynamic>> _todayRecords = [];
  List<Map<String, dynamic>> _livePunches = [];
  List<Map<String, dynamic>> _leaveRequests = [];
  List<Map<String, dynamic>> _regularizations = [];
  List<Map<String, dynamic>> _holidays = [];

  @override
  void initState() {
    super.initState();
    _loadDashboard();
  }

  String _fmtIso(DateTime d) => DateFormat('yyyy-MM-dd').format(d);

  String _toIsoDate(dynamic raw) {
    if (raw == null) return '';
    final s = raw.toString().trim();
    if (RegExp(r'^\d{4}-\d{2}-\d{2}').hasMatch(s)) return s.substring(0, 10);
    final parsed = DateTime.tryParse(s);
    if (parsed != null) return _fmtIso(parsed);
    return s.length >= 10 ? s.substring(0, 10) : s;
  }

  List<Map<String, dynamic>> _asMapList(dynamic res) {
    if (res is List) {
      return res.whereType<Map<String, dynamic>>().toList();
    }
    if (res is Map<String, dynamic>) {
      for (final key in ['data', 'records', 'requests', 'rows']) {
        if (res[key] is List) {
          return (res[key] as List).whereType<Map<String, dynamic>>().toList();
        }
      }
    }
    return [];
  }

  Future<void> _loadDashboard() async {
    setState(() {
      _isLoading = true;
      _error = null;
    });

    final now = DateTime.now();
    final todayStr = _fmtIso(now);
    final sevenDaysAgoStr = _fmtIso(now.subtract(const Duration(days: 6)));
    final isManager = context.read<AuthProvider>().isHrOrAdmin;

    try {
      final results = await Future.wait([
        _api
            .get(
              isManager
                  ? ApiConfig.teamOfficeMonthlyAttendance
                  : ApiConfig.myTeamOfficeMonthlyAttendance,
              queryParams: {
                'start_date': sevenDaysAgoStr,
                'end_date': todayStr,
                'include_absent': 'true',
              },
            )
            .catchError((_) => []),
        isManager
            ? _api.get(ApiConfig.teamOfficeLivePunches).catchError((_) => [])
            : Future.value([]),
        _api
            .get(isManager ? ApiConfig.allLeaveRequests : ApiConfig.myLeaveHistory)
            .catchError((_) => []),
        _api
            .get(isManager ? ApiConfig.regularizations : ApiConfig.myRegularizations)
            .catchError((_) => []),
        _api.get(ApiConfig.holidays).catchError((_) => []),
      ]);

      if (!mounted) return;

      final attList = _asMapList(results[0]);
      final punchList = _asMapList(results[1]);
      final leaveList = _asMapList(results[2])
          .where((l) => (l['leave_type']?.toString() ?? '') != 'Waiver')
          .toList();
      final regList = _asMapList(results[3]);
      final holList = _asMapList(results[4]);

      final todayRows = attList.where((r) {
        final d = _toIsoDate(r['date_str'] ?? r['att_date'] ?? r['date']);
        return d == todayStr;
      }).toList();

      final pendingLeavesCount = leaveList
          .where((l) => (l['status']?.toString().toLowerCase() ?? '') == 'pending')
          .length;
      final pendingRegsCount = regList
          .where((r) => (r['status']?.toString().toLowerCase() ?? '') == 'pending')
          .length;
      widget.onAlertCountChanged?.call(pendingLeavesCount + pendingRegsCount);

      setState(() {
        _weeklyRecords = attList;
        _todayRecords = todayRows;
        _livePunches = punchList;
        _leaveRequests = leaveList;
        _regularizations = regList;
        _holidays = holList;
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

  Future<void> _switchChartRange(String range) async {
    setState(() => _chartRange = range);
    final now = DateTime.now();
    final todayStr = _fmtIso(now);
    String startStr;
    if (range == 'month') {
      startStr = '${now.year}-${now.month.toString().padLeft(2, '0')}-01';
    } else if (range == 'year') {
      startStr = '${now.year}-01-01';
    } else {
      startStr = _fmtIso(now.subtract(const Duration(days: 6)));
    }

    final isManager = context.read<AuthProvider>().isHrOrAdmin;
    try {
      final res = await _api.get(
        isManager
            ? ApiConfig.teamOfficeMonthlyAttendance
            : ApiConfig.myTeamOfficeMonthlyAttendance,
        queryParams: {
          'start_date': startStr,
          'end_date': todayStr,
          'include_absent': 'true',
        },
      );
      if (mounted) {
        setState(() {
          _weeklyRecords = _asMapList(res);
        });
      }
    } catch (_) {}
  }

  // Compute today's attendance stats matching HRDashboard.jsx
  _DashboardStats _computeStats() {
    int present = 0, late = 0, halfDay = 0, onLeave = 0, absent = 0;
    for (final r in _todayRecords) {
      final s = (r['status']?.toString() ?? '').toLowerCase();
      if (s == 'present') {
        present++;
      } else if (s.contains('late')) {
        late++;
      } else if (s.contains('half')) {
        halfDay++;
      } else if (s.contains('leave')) {
        onLeave++;
      } else if (s == 'absent') {
        absent++;
      }
    }
    final total = _todayRecords.length;
    final activePresent = present + late + halfDay;
    final rate = total > 0 ? ((activePresent / total) * 100).round() : 0;

    final pendingLeaves = _leaveRequests
        .where((l) => (l['status']?.toString().toLowerCase() ?? '') == 'pending')
        .toList();
    final approvedLeaves = _leaveRequests
        .where((l) => (l['status']?.toString().toLowerCase() ?? '') == 'approved')
        .length;
    final rejectedLeaves = _leaveRequests
        .where((l) => (l['status']?.toString().toLowerCase() ?? '') == 'rejected')
        .length;

    final pendingRegs = _regularizations
        .where((r) => (r['status']?.toString().toLowerCase() ?? '') == 'pending')
        .toList();

    return _DashboardStats(
      present: present,
      late: late,
      halfDay: halfDay,
      onLeave: onLeave,
      absent: absent,
      total: total,
      activePresent: activePresent,
      rate: rate,
      pendingLeaves: pendingLeaves,
      approvedCount: approvedLeaves,
      rejectedCount: rejectedLeaves,
      pendingRegs: pendingRegs,
    );
  }

  List<AttendanceTrendPoint> _computeTrendPoints() {
    final now = DateTime.now();
    final buckets = <AttendanceTrendPoint>[];

    if (_chartRange == 'year') {
      const months = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
      for (int m = 1; m <= now.month; m++) {
        final prefix = '${now.year}-${m.toString().padLeft(2, '0')}';
        final rows = _weeklyRecords.where((r) =>
            _toIsoDate(r['date_str'] ?? r['att_date'] ?? r['date']).startsWith(prefix));
        int present = 0, late = 0;
        for (final r in rows) {
          final s = (r['status']?.toString() ?? '').toLowerCase();
          if (s == 'present' || s.contains('half')) {
            present++;
          } else if (s.contains('late')) {
            present++;
            late++;
          }
        }
        buckets.add(AttendanceTrendPoint(label: months[m - 1], present: present, late: late));
      }
    } else if (_chartRange == 'month') {
      for (int day = 1; day <= now.day; day++) {
        final iso = '${now.year}-${now.month.toString().padLeft(2, '0')}-${day.toString().padLeft(2, '0')}';
        final rows = _weeklyRecords.where((r) =>
            _toIsoDate(r['date_str'] ?? r['att_date'] ?? r['date']) == iso);
        int present = 0, late = 0;
        for (final r in rows) {
          final s = (r['status']?.toString() ?? '').toLowerCase();
          if (s == 'present' || s.contains('half')) {
            present++;
          } else if (s.contains('late')) {
            present++;
            late++;
          }
        }
        buckets.add(AttendanceTrendPoint(label: '$day', present: present, late: late));
      }
    } else {
      for (int i = 6; i >= 0; i--) {
        final d = now.subtract(Duration(days: i));
        final iso = _fmtIso(d);
        final label = DateFormat('d MMM').format(d);
        final rows = _weeklyRecords.where((r) =>
            _toIsoDate(r['date_str'] ?? r['att_date'] ?? r['date']) == iso);
        int present = 0, late = 0;
        for (final r in rows) {
          final s = (r['status']?.toString() ?? '').toLowerCase();
          if (s == 'present' || s.contains('half')) {
            present++;
          } else if (s.contains('late')) {
            present++;
            late++;
          }
        }
        buckets.add(AttendanceTrendPoint(label: label, present: present, late: late));
      }
    }
    return buckets;
  }

  String _initials(String name) {
    final parts = name.trim().split(RegExp(r'\s+')).where((p) => p.isNotEmpty).toList();
    if (parts.isEmpty) return 'E';
    if (parts.length == 1) return parts.first[0].toUpperCase();
    return (parts[0][0] + parts[1][0]).toUpperCase();
  }

  String _formatPunchTime(dynamic raw) {
    if (raw == null) return '--:--';
    final s = raw.toString();
    final parsed = DateTime.tryParse(s);
    if (parsed != null) {
      return DateFormat('hh:mm a').format(parsed.toLocal());
    }
    final match = RegExp(r'(\d{1,2}):(\d{2})').firstMatch(s);
    if (match != null) {
      final h = int.tryParse(match.group(1)!) ?? 0;
      final m = match.group(2)!;
      final ampm = h >= 12 ? 'PM' : 'AM';
      final h12 = h % 12 == 0 ? 12 : h % 12;
      return '${h12.toString().padLeft(2, '0')}:$m $ampm';
    }
    return s;
  }

  @override
  Widget build(BuildContext context) {
    final auth = context.watch<AuthProvider>();
    final stats = _computeStats();
    final trendPoints = _computeTrendPoints();
    final todayIso = _fmtIso(DateTime.now());

    final upcomingHolidays = _holidays.where((h) {
      final d = _toIsoDate(h['holiday_date'] ?? h['date']);
      return d.compareTo(todayIso) >= 0;
    }).toList()
      ..sort((a, b) => _toIsoDate(a['holiday_date'] ?? a['date'])
          .compareTo(_toIsoDate(b['holiday_date'] ?? b['date'])));

    return RefreshIndicator(
      onRefresh: _loadDashboard,
      child: ListView(
        padding: const EdgeInsets.fromLTRB(14, 12, 14, 24),
        children: [
          _buildGreetingBanner(auth),
          const SizedBox(height: 12),
          _buildQuickActionsStrip(),
          const SizedBox(height: 12),
          if (_isLoading)
            const Padding(
              padding: EdgeInsets.symmetric(vertical: 48),
              child: Center(child: CircularProgressIndicator()),
            )
          else if (_error != null)
            _buildErrorCard()
          else ...[
            _buildKpiGrid(stats, trendPoints),
            const SizedBox(height: 12),
            _buildAttendanceActivityCard(trendPoints),
            if (auth.isHrOrAdmin) ...[
              const SizedBox(height: 12),
              _buildLivePunchFeedCard(),
            ],
            const SizedBox(height: 12),
            _buildLeaveAlertsCard(stats.pendingLeaves, isManager: auth.isHrOrAdmin),
            const SizedBox(height: 12),
            _buildRecentLeavesCard(isManager: auth.isHrOrAdmin),
            const SizedBox(height: 12),
            _buildAttendanceAndHolidaysRow(
              stats,
              upcomingHolidays.take(3).toList(),
              isManager: auth.isHrOrAdmin,
            ),
            const SizedBox(height: 12),
            _buildRegularizationAlertsCard(stats.pendingRegs),
          ],
        ],
      ),
    );
  }

  Widget _buildGreetingBanner(AuthProvider auth) {
    final imageUrl = auth.user?['image_url']?.toString();
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 16),
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(18),
        gradient: const LinearGradient(
          colors: [Color(0xFFF0F4FF), Color(0xFFE0EAFF)],
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
        ),
        border: Border.all(color: const Color(0xFFDbeafe)),
      ),
      child: Row(
        children: [
          Container(
            padding: const EdgeInsets.all(2.5),
            decoration: BoxDecoration(
              shape: BoxShape.circle,
              color: Colors.white,
              border: Border.all(color: const Color(0xFF93C5FD), width: 1.5),
            ),
            child: CircleAvatar(
              radius: 26,
              backgroundColor: const Color(0xFFDBEAFE),
              backgroundImage: (imageUrl != null && imageUrl.isNotEmpty)
                  ? NetworkImage(imageUrl)
                  : null,
              child: (imageUrl == null || imageUrl.isEmpty)
                  ? Text(
                      _initials(auth.userName),
                      style: const TextStyle(
                        fontSize: 18,
                        fontWeight: FontWeight.w800,
                        color: AppTheme.primaryColor,
                      ),
                    )
                  : null,
            ),
          ),
          const SizedBox(width: 14),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  'Hi, ${auth.userName}',
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: const TextStyle(
                    fontSize: 19,
                    fontWeight: FontWeight.w800,
                    color: AppTheme.textPrimary,
                    letterSpacing: -0.3,
                  ),
                ),
                const SizedBox(height: 2),
                Text(
                  auth.userRole,
                  style: const TextStyle(
                    fontSize: 13,
                    fontWeight: FontWeight.w500,
                    color: AppTheme.textSecondary,
                  ),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildQuickActionsStrip() {
    return SingleChildScrollView(
      scrollDirection: Axis.horizontal,
      child: Row(
        children: [
          _QuickActionPill(
            icon: Icons.access_time_filled_rounded,
            label: 'Attendance',
            color: const Color(0xFF059669),
            bg: const Color(0xFFECFDF5),
            onTap: widget.onOpenAttendance,
          ),
          const SizedBox(width: 8),
          _QuickActionPill(
            icon: Icons.event_available_rounded,
            label: 'Leaves',
            color: const Color(0xFFE11D48),
            bg: const Color(0xFFFFF1F2),
            onTap: widget.onOpenLeaves,
          ),
          const SizedBox(width: 8),
          _QuickActionPill(
            icon: Icons.refresh_rounded,
            label: 'Sync Data',
            color: const Color(0xFF2563EB),
            bg: const Color(0xFFEFF6FF),
            onTap: _loadDashboard,
          ),
        ],
      ),
    );
  }

  Widget _buildErrorCard() {
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(20),
        child: Column(
          children: [
            Icon(Icons.error_outline, color: Colors.red.shade600, size: 34),
            const SizedBox(height: 8),
            Text('Could not load dashboard: $_error', textAlign: TextAlign.center),
            const SizedBox(height: 12),
            FilledButton.icon(
              onPressed: _loadDashboard,
              icon: const Icon(Icons.refresh, size: 18),
              label: const Text('Retry'),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildKpiGrid(_DashboardStats stats, List<AttendanceTrendPoint> trend) {
    final presentBars = trend.map((e) => e.present.toDouble()).toList();
    final lateLine = trend.map((e) => e.late.toDouble()).toList();
    final rateLine = trend
        .map((e) => stats.total > 0 ? (e.present / stats.total) * 100 : 0.0)
        .toList();

    final totalLeaveCount =
        (stats.pendingLeaves.length + stats.approvedCount + stats.rejectedCount)
            .clamp(1, 100000);

    return Column(
      children: [
        IntrinsicHeight(
          child: Row(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              // 1. Present Today
              Expanded(
                child: _KpiBox(
                  onTap: widget.onOpenAttendance,
                  icon: Icons.groups_rounded,
                  iconBg: const Color(0xFFECFDF5),
                  iconColor: const Color(0xFF059669),
                  title: 'Present Today',
                  value: '${stats.activePresent}',
                  badgeText: '${stats.total} Active',
                  badgeBg: const Color(0xFFECFDF5),
                  badgeColor: const Color(0xFF059669),
                  footer: MiniBarChart(values: presentBars),
                ),
              ),
              const SizedBox(width: 10),
              // 2. Late Arrivals
              Expanded(
                child: _KpiBox(
                  onTap: widget.onOpenAttendance,
                  icon: Icons.access_time_rounded,
                  iconBg: const Color(0xFFFFFBEB),
                  iconColor: const Color(0xFFD97706),
                  title: 'Late Arrivals',
                  value: '${stats.late}',
                  badgeText: 'Today',
                  badgeBg: const Color(0xFFFFFBEB),
                  badgeColor: const Color(0xFFD97706),
                  footer: MiniAreaSparkline(
                    values: lateLine,
                    color: const Color(0xFFF59E0B),
                  ),
                ),
              ),
            ],
          ),
        ),
        const SizedBox(height: 10),
        IntrinsicHeight(
          child: Row(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              // 3. Pending Leaves
              Expanded(
                child: _KpiBox(
                  onTap: widget.onOpenLeaves,
                  icon: Icons.calendar_today_rounded,
                  iconBg: const Color(0xFFFFF7ED),
                  iconColor: const Color(0xFFEA580C),
                  title: 'Pending Leaves',
                  value: '${stats.pendingLeaves.length}',
                  badgeText: 'Action',
                  badgeBg: const Color(0xFFFFF7ED),
                  badgeColor: const Color(0xFFEA580C),
                  footer: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      ClipRRect(
                        borderRadius: BorderRadius.circular(6),
                        child: SizedBox(
                          height: 7,
                          child: Row(
                            children: [
                              if (stats.pendingLeaves.isNotEmpty)
                                Expanded(
                                  flex: stats.pendingLeaves.length,
                                  child: Container(color: const Color(0xFFF97316)),
                                ),
                              if (stats.approvedCount > 0)
                                Expanded(
                                  flex: stats.approvedCount,
                                  child: Container(color: const Color(0xFF10B981)),
                                ),
                              if (stats.rejectedCount > 0)
                                Expanded(
                                  flex: stats.rejectedCount,
                                  child: Container(color: const Color(0xFFF43F5E)),
                                ),
                              if (stats.pendingLeaves.isEmpty &&
                                  stats.approvedCount == 0 &&
                                  stats.rejectedCount == 0 &&
                                  totalLeaveCount > 0)
                                Expanded(
                                  child: Container(color: const Color(0xFFE2E8F0)),
                                ),
                            ],
                          ),
                        ),
                      ),
                      const SizedBox(height: 6),
                      Wrap(
                        spacing: 6,
                        runSpacing: 2,
                        children: [
                          _DotStat(
                              color: const Color(0xFFF97316),
                              label: 'Pending: ${stats.pendingLeaves.length}'),
                          _DotStat(
                              color: const Color(0xFF10B981),
                              label: 'Approved: ${stats.approvedCount}'),
                          _DotStat(
                              color: const Color(0xFFF43F5E),
                              label: 'Rejected: ${stats.rejectedCount}'),
                        ],
                      ),
                    ],
                  ),
                ),
              ),
              const SizedBox(width: 10),
              // 4. Attendance Rate
              Expanded(
                child: _KpiBox(
                  onTap: widget.onOpenAttendance,
                  icon: Icons.schedule_rounded,
                  iconBg: const Color(0xFFEEF2FF),
                  iconColor: const Color(0xFF4F46E5),
                  title: 'Attendance Rate',
                  value: '${stats.rate}%',
                  badgeText: 'Today',
                  badgeBg: const Color(0xFFEEF2FF),
                  badgeColor: const Color(0xFF4F46E5),
                  footer: MiniAreaSparkline(
                    values: rateLine,
                    color: const Color(0xFF6366F1),
                  ),
                ),
              ),
            ],
          ),
        ),
      ],
    );
  }

  Widget _buildAttendanceActivityCard(List<AttendanceTrendPoint> trendPoints) {
    final rangeSubtitle = _chartRange == 'week'
        ? 'Present vs Late (Last 7 Days)'
        : _chartRange == 'month'
            ? 'Present vs Late (This Month)'
            : 'Present vs Late (This Year)';

    return Card(
      child: Padding(
        padding: const EdgeInsets.all(14),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            const Text(
              'Attendance Activity Overview',
              style: TextStyle(
                fontSize: 15,
                fontWeight: FontWeight.w800,
                color: Color(0xFFC2410C),
              ),
            ),
            const SizedBox(height: 2),
            Text(
              rangeSubtitle,
              style: const TextStyle(fontSize: 12, color: AppTheme.textSecondary),
            ),
            const SizedBox(height: 10),
            Row(
              children: [
                Container(
                  padding: const EdgeInsets.all(3),
                  decoration: BoxDecoration(
                    color: const Color(0xFFF1F5F9),
                    borderRadius: BorderRadius.circular(20),
                    border: Border.all(color: const Color(0xFFE2E8F0)),
                  ),
                  child: Row(
                    mainAxisSize: MainAxisSize.min,
                    children: ['week', 'month', 'year'].map((r) {
                      final active = _chartRange == r;
                      final label = r[0].toUpperCase() + r.substring(1);
                      return GestureDetector(
                        onTap: () => _switchChartRange(r),
                        child: Container(
                          padding: const EdgeInsets.symmetric(
                              horizontal: 12, vertical: 5),
                          decoration: BoxDecoration(
                            color: active
                                ? const Color(0xFF059669)
                                : Colors.transparent,
                            borderRadius: BorderRadius.circular(16),
                          ),
                          child: Text(
                            label,
                            style: TextStyle(
                              fontSize: 11,
                              fontWeight: FontWeight.w700,
                              color: active ? Colors.white : AppTheme.textSecondary,
                            ),
                          ),
                        ),
                      );
                    }).toList(),
                  ),
                ),
                const Spacer(),
                const _DotStat(color: Color(0xFF10B981), label: 'Present'),
                const SizedBox(width: 10),
                const _DotStat(color: Color(0xFFF59E0B), label: 'Late'),
              ],
            ),
            const SizedBox(height: 10),
            AttendanceActivityChart(points: trendPoints),
          ],
        ),
      ),
    );
  }

  Widget _buildLivePunchFeedCard() {
    final punches = _livePunches.take(5).toList();
    return Container(
      padding: const EdgeInsets.all(14),
      decoration: BoxDecoration(
        color: const Color(0xFFF0FDF4),
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: const Color(0xFFBBF7D0)),
      ),
      child: Column(
        children: [
          Row(
            children: [
              Container(
                padding: const EdgeInsets.all(7),
                decoration: BoxDecoration(
                  color: const Color(0xFFDCFCE7),
                  borderRadius: BorderRadius.circular(10),
                ),
                child: const Icon(Icons.access_time_rounded,
                    color: Color(0xFF059669), size: 18),
              ),
              const SizedBox(width: 10),
              const Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      'Live Punch Feed',
                      style: TextStyle(
                        fontSize: 14,
                        fontWeight: FontWeight.w800,
                        color: AppTheme.textPrimary,
                      ),
                    ),
                    Text(
                      'Latest punch-in & punch-out',
                      style: TextStyle(fontSize: 11, color: AppTheme.textSecondary),
                    ),
                  ],
                ),
              ),
              _PillBadge(
                text: '${punches.length} latest',
                bg: const Color(0xFFDCFCE7),
                fg: const Color(0xFF047857),
              ),
            ],
          ),
          const SizedBox(height: 10),
          if (punches.isEmpty)
            const Padding(
              padding: EdgeInsets.symmetric(vertical: 14),
              child: Text(
                'No punches recorded today',
                style: TextStyle(fontSize: 12, color: AppTheme.textSecondary),
              ),
            )
          else
            ...punches.take(3).map((p) {
              final name = p['full_name']?.toString() ?? 'Employee';
              final isOut = (p['punch_type']?.toString() ?? '').toLowerCase().contains('out');
              final timeStr = _formatPunchTime(p['punch_time'] ?? p['clock_in']);
              return Container(
                margin: const EdgeInsets.only(bottom: 8),
                padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 9),
                decoration: BoxDecoration(
                  color: Colors.white,
                  borderRadius: BorderRadius.circular(12),
                  border: Border.all(color: const Color(0xFFE2E8F0)),
                ),
                child: Row(
                  children: [
                    CircleAvatar(
                      radius: 17,
                      backgroundColor: isOut
                          ? const Color(0xFFFFE4E6)
                          : const Color(0xFFD1FAE5),
                      child: Text(
                        _initials(name),
                        style: TextStyle(
                          fontSize: 11,
                          fontWeight: FontWeight.w800,
                          color: isOut
                              ? const Color(0xFFE11D48)
                              : const Color(0xFF047857),
                        ),
                      ),
                    ),
                    const SizedBox(width: 10),
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            name,
                            maxLines: 1,
                            overflow: TextOverflow.ellipsis,
                            style: const TextStyle(
                              fontSize: 13,
                              fontWeight: FontWeight.w700,
                              color: AppTheme.textPrimary,
                            ),
                          ),
                          Text(
                            timeStr,
                            style: const TextStyle(
                              fontSize: 11,
                              color: AppTheme.textSecondary,
                            ),
                          ),
                        ],
                      ),
                    ),
                    Container(
                      padding: const EdgeInsets.symmetric(horizontal: 9, vertical: 4),
                      decoration: BoxDecoration(
                        color: isOut
                            ? const Color(0xFFFFE4E6)
                            : const Color(0xFFD1FAE5),
                        borderRadius: BorderRadius.circular(8),
                      ),
                      child: Row(
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          Icon(
                            isOut ? Icons.north_east : Icons.south_west,
                            size: 12,
                            color: isOut
                                ? const Color(0xFFE11D48)
                                : const Color(0xFF047857),
                          ),
                          const SizedBox(width: 3),
                          Text(
                            isOut ? 'OUT' : 'IN',
                            style: TextStyle(
                              fontSize: 11,
                              fontWeight: FontWeight.w800,
                              color: isOut
                                  ? const Color(0xFFE11D48)
                                  : const Color(0xFF047857),
                            ),
                          ),
                        ],
                      ),
                    ),
                  ],
                ),
              );
            }),
        ],
      ),
    );
  }

  Widget _buildLeaveAlertsCard(
    List<Map<String, dynamic>> pendingLeaves, {
    required bool isManager,
  }) {
    return GestureDetector(
      onTap: widget.onOpenLeaves,
      child: Container(
        padding: const EdgeInsets.all(14),
        decoration: BoxDecoration(
          color: const Color(0xFFFFF1F2),
          borderRadius: BorderRadius.circular(16),
          border: Border.all(color: const Color(0xFFFECDD3)),
        ),
        child: Column(
          children: [
            Row(
              children: [
                Container(
                  padding: const EdgeInsets.all(7),
                  decoration: BoxDecoration(
                    color: const Color(0xFFFFE4E6),
                    borderRadius: BorderRadius.circular(10),
                  ),
                  child: const Icon(Icons.event_note_rounded,
                      color: Color(0xFFE11D48), size: 18),
                ),
                const SizedBox(width: 10),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        isManager ? 'New Leave Alerts' : 'Pending Leave Requests',
                        style: const TextStyle(
                          fontSize: 14,
                          fontWeight: FontWeight.w800,
                          color: AppTheme.textPrimary,
                        ),
                      ),
                      const Text(
                        'Awaiting approval',
                        style: TextStyle(fontSize: 11, color: AppTheme.textSecondary),
                      ),
                    ],
                  ),
                ),
                _PillBadge(
                  text: '${pendingLeaves.length} pending',
                  bg: const Color(0xFFFFE4E6),
                  fg: const Color(0xFFBE123C),
                ),
              ],
            ),
            const SizedBox(height: 10),
            if (pendingLeaves.isEmpty)
              Container(
                width: double.infinity,
                padding: const EdgeInsets.symmetric(vertical: 16),
                decoration: BoxDecoration(
                  color: Colors.white.withValues(alpha: 0.7),
                  borderRadius: BorderRadius.circular(12),
                ),
                child: const Text(
                  'No pending leave requests',
                  textAlign: TextAlign.center,
                  style: TextStyle(fontSize: 12, color: AppTheme.textSecondary),
                ),
              )
            else
              ...pendingLeaves.take(3).map((l) {
                final name = l['employee_name']?.toString() ?? 'Employee';
                final leaveType = l['leave_type']?.toString() ?? 'Leave';
                final startIso = _toIsoDate(l['start_date']);
                final dateLabel = startIso.isNotEmpty
                    ? DateFormat('d MMM').format(DateTime.parse(startIso))
                    : '';
                return Container(
                  margin: const EdgeInsets.only(bottom: 8),
                  padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
                  decoration: BoxDecoration(
                    color: Colors.white,
                    borderRadius: BorderRadius.circular(12),
                    border: Border.all(color: const Color(0xFFE2E8F0)),
                  ),
                  child: Row(
                    children: [
                      CircleAvatar(
                        radius: 17,
                        backgroundColor: const Color(0xFFFFE4E6),
                        child: Text(
                          _initials(name),
                          style: const TextStyle(
                            fontSize: 11,
                            fontWeight: FontWeight.w800,
                            color: Color(0xFFE11D48),
                          ),
                        ),
                      ),
                      const SizedBox(width: 10),
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text(
                              name,
                              maxLines: 1,
                              overflow: TextOverflow.ellipsis,
                              style: const TextStyle(
                                fontSize: 13,
                                fontWeight: FontWeight.w700,
                                color: AppTheme.textPrimary,
                              ),
                            ),
                            Text(
                              dateLabel.isNotEmpty
                                  ? '$leaveType • $dateLabel'
                                  : leaveType,
                              maxLines: 1,
                              overflow: TextOverflow.ellipsis,
                              style: const TextStyle(
                                fontSize: 11,
                                color: AppTheme.textSecondary,
                              ),
                            ),
                          ],
                        ),
                      ),
                      const _PillBadge(
                        text: 'Pending',
                        bg: Color(0xFFFEF3C7),
                        fg: Color(0xFFB45309),
                      ),
                    ],
                  ),
                );
              }),
          ],
        ),
      ),
    );
  }

  Widget _buildRecentLeavesCard({required bool isManager}) {
    final recent = _leaveRequests.take(3).toList();
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(14),
        child: Column(
          children: [
            Row(
              children: [
                Container(
                  padding: const EdgeInsets.all(7),
                  decoration: BoxDecoration(
                    color: const Color(0xFFFEF3C7),
                    borderRadius: BorderRadius.circular(10),
                  ),
                  child: const Icon(Icons.groups_rounded,
                      color: Color(0xFFD97706), size: 18),
                ),
                const SizedBox(width: 10),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        isManager ? 'Recent Leave Applications' : 'My Recent Leaves',
                        style: const TextStyle(
                          fontSize: 14,
                          fontWeight: FontWeight.w800,
                          color: AppTheme.textPrimary,
                        ),
                      ),
                      Text(
                        isManager
                            ? 'Latest leave activity across the team'
                            : 'Your recent leave history',
                        style: const TextStyle(fontSize: 11, color: AppTheme.textSecondary),
                      ),
                    ],
                  ),
                ),
                _PillBadge(
                  text: '${_leaveRequests.length} total',
                  bg: const Color(0xFFFEF3C7),
                  fg: const Color(0xFFB45309),
                ),
              ],
            ),
            const SizedBox(height: 12),
            if (recent.isEmpty)
              const Padding(
                padding: EdgeInsets.symmetric(vertical: 16),
                child: Text(
                  'No leave applications found',
                  style: TextStyle(fontSize: 12, color: AppTheme.textSecondary),
                ),
              )
            else
              ...recent.map((r) {
                final name = r['employee_name']?.toString() ?? 'Employee';
                final type = r['leave_type']?.toString() ?? 'Leave';
                final status = r['status']?.toString() ?? 'Pending';
                final iso = _toIsoDate(r['start_date']);
                final parsedDate = iso.isNotEmpty ? DateTime.tryParse(iso) : null;
                final dateStr = parsedDate != null
                    ? DateFormat('dd MMM yyyy').format(parsedDate)
                    : (iso.isNotEmpty ? iso : '-');
                final isApproved = status.toLowerCase() == 'approved';
                final isRejected = status.toLowerCase() == 'rejected';
                return InkWell(
                  onTap: widget.onOpenLeaves,
                  borderRadius: BorderRadius.circular(14),
                  child: Container(
                    margin: const EdgeInsets.only(bottom: 8),
                    padding: const EdgeInsets.symmetric(
                      horizontal: 12,
                      vertical: 10,
                    ),
                    decoration: BoxDecoration(
                      color: const Color(0xFFF8FAFC),
                      borderRadius: BorderRadius.circular(14),
                      border: Border.all(color: const Color(0xFFE2E8F0)),
                    ),
                    child: Row(
                      children: [
                        CircleAvatar(
                          radius: 18,
                          backgroundColor: const Color(0xFFFEF3C7),
                          child: Text(
                            _initials(name),
                            style: const TextStyle(
                              fontSize: 11.5,
                              fontWeight: FontWeight.w800,
                              color: Color(0xFFB45309),
                            ),
                          ),
                        ),
                        const SizedBox(width: 10),
                        Expanded(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Text(
                                name,
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                                style: const TextStyle(
                                  fontSize: 13.5,
                                  fontWeight: FontWeight.w700,
                                  color: AppTheme.textPrimary,
                                ),
                              ),
                              const SizedBox(height: 2),
                              Text(
                                '$type • $dateStr',
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                                style: const TextStyle(
                                  fontSize: 11.5,
                                  color: AppTheme.textSecondary,
                                ),
                              ),
                            ],
                          ),
                        ),
                        const SizedBox(width: 8),
                        _PillBadge(
                          text: status,
                          bg: isApproved
                              ? const Color(0xFFD1FAE5)
                              : isRejected
                                  ? const Color(0xFFFFE4E6)
                                  : const Color(0xFFFEF3C7),
                          fg: isApproved
                              ? const Color(0xFF047857)
                              : isRejected
                                  ? const Color(0xFFE11D48)
                                  : const Color(0xFFB45309),
                        ),
                      ],
                    ),
                  ),
                );
              }),
          ],
        ),
      ),
    );
  }

  Widget _buildAttendanceAndHolidaysRow(
    _DashboardStats stats,
    List<Map<String, dynamic>> holidays, {
    required bool isManager,
  }) {
    final segments = [
      DonutSegment(label: 'Present', value: stats.present, color: const Color(0xFF10B981)),
      DonutSegment(label: 'Late', value: stats.late, color: const Color(0xFFF59E0B)),
      DonutSegment(label: 'Half Day', value: stats.halfDay, color: const Color(0xFF8B5CF6)),
      DonutSegment(label: 'On Leave', value: stats.onLeave, color: const Color(0xFF3B82F6)),
      DonutSegment(label: 'Absent', value: stats.absent, color: const Color(0xFFF43F5E)),
    ];

    return Column(
      children: [
        // Today's Attendance Card (full-width mobile layout)
        Card(
          child: Padding(
            padding: const EdgeInsets.all(14),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            isManager ? "Today's Attendance" : 'Attendance Summary',
                            style: const TextStyle(
                              fontSize: 14.5,
                              fontWeight: FontWeight.w800,
                              color: AppTheme.textPrimary,
                            ),
                          ),
                          Text(
                            isManager
                                ? 'Distribution across workforce'
                                : 'Your attendance breakdown',
                            style: const TextStyle(
                              fontSize: 11.5,
                              color: AppTheme.textSecondary,
                            ),
                          ),
                        ],
                      ),
                    ),
                    if (isManager)
                      _PillBadge(
                        text: '${stats.total} employees',
                        bg: const Color(0xFFF1F5F9),
                        fg: AppTheme.textPrimary,
                      ),
                  ],
                ),
                const SizedBox(height: 14),
                Row(
                  children: [
                    AttendanceDonutChart(
                      total: stats.total,
                      segments: segments,
                    ),
                    const SizedBox(width: 18),
                    Expanded(
                      child: Column(
                        children: segments
                            .map(
                              (s) => Padding(
                                padding: const EdgeInsets.symmetric(vertical: 4),
                                child: Row(
                                  children: [
                                    Container(
                                      width: 9,
                                      height: 9,
                                      decoration: BoxDecoration(
                                        color: s.color,
                                        shape: BoxShape.circle,
                                      ),
                                    ),
                                    const SizedBox(width: 8),
                                    Expanded(
                                      child: Text(
                                        s.label,
                                        style: const TextStyle(
                                          fontSize: 12.5,
                                          color: AppTheme.textSecondary,
                                        ),
                                      ),
                                    ),
                                    Text(
                                      '${s.value}',
                                      style: const TextStyle(
                                        fontSize: 13,
                                        fontWeight: FontWeight.w800,
                                        color: AppTheme.textPrimary,
                                      ),
                                    ),
                                  ],
                                ),
                              ),
                            )
                            .toList(),
                      ),
                    ),
                  ],
                ),
              ],
            ),
          ),
        ),
        const SizedBox(height: 12),

        // Upcoming Holidays Card (full-width mobile layout)
        Card(
          child: Padding(
            padding: const EdgeInsets.all(14),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    Container(
                      padding: const EdgeInsets.all(7),
                      decoration: BoxDecoration(
                        color: const Color(0xFFEEF2FF),
                        borderRadius: BorderRadius.circular(10),
                      ),
                      child: const Icon(Icons.calendar_month_rounded,
                          color: Color(0xFF4F46E5), size: 18),
                    ),
                    const SizedBox(width: 10),
                    const Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            'Upcoming Holidays',
                            style: TextStyle(
                              fontSize: 14.5,
                              fontWeight: FontWeight.w800,
                              color: AppTheme.textPrimary,
                            ),
                          ),
                          Text(
                            'Next 3 company holidays',
                            style: TextStyle(
                              fontSize: 11.5,
                              color: AppTheme.textSecondary,
                            ),
                          ),
                        ],
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 12),
                if (holidays.isEmpty)
                  const Padding(
                    padding: EdgeInsets.symmetric(vertical: 14),
                    child: Text(
                      'No upcoming holidays',
                      style: TextStyle(
                        fontSize: 12,
                        color: AppTheme.textSecondary,
                      ),
                    ),
                  )
                else
                  ...holidays.map((h) {
                    final iso = _toIsoDate(h['holiday_date'] ?? h['date']);
                    final d = iso.isNotEmpty ? DateTime.tryParse(iso) : null;
                    final dayNum = d != null ? '${d.day}' : 'H';
                    final monStr = d != null
                        ? DateFormat('MMM').format(d).toUpperCase()
                        : '';
                    final dateStr =
                        d != null ? DateFormat('EEEE, dd MMM yyyy').format(d) : iso;
                    final name = h['holiday_name']?.toString() ??
                        h['name']?.toString() ??
                        'Holiday';
                    return Container(
                      margin: const EdgeInsets.only(bottom: 8),
                      padding: const EdgeInsets.symmetric(
                        horizontal: 12,
                        vertical: 10,
                      ),
                      decoration: BoxDecoration(
                        color: const Color(0xFFF8FAFC),
                        borderRadius: BorderRadius.circular(14),
                        border: Border.all(color: const Color(0xFFE2E8F0)),
                      ),
                      child: Row(
                        children: [
                          Container(
                            width: 40,
                            height: 40,
                            decoration: BoxDecoration(
                              color: const Color(0xFFEEF2FF),
                              borderRadius: BorderRadius.circular(10),
                            ),
                            child: Column(
                              mainAxisAlignment: MainAxisAlignment.center,
                              children: [
                                Text(
                                  dayNum,
                                  style: const TextStyle(
                                    fontSize: 14,
                                    height: 1.0,
                                    fontWeight: FontWeight.w800,
                                    color: Color(0xFF4F46E5),
                                  ),
                                ),
                                if (monStr.isNotEmpty)
                                  Text(
                                    monStr,
                                    style: const TextStyle(
                                      fontSize: 9,
                                      fontWeight: FontWeight.w700,
                                      color: Color(0xFF4F46E5),
                                    ),
                                  ),
                              ],
                            ),
                          ),
                          const SizedBox(width: 12),
                          Expanded(
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                Text(
                                  name,
                                  maxLines: 1,
                                  overflow: TextOverflow.ellipsis,
                                  style: const TextStyle(
                                    fontSize: 13.5,
                                    fontWeight: FontWeight.w700,
                                    color: AppTheme.textPrimary,
                                  ),
                                ),
                                Text(
                                  dateStr,
                                  style: const TextStyle(
                                    fontSize: 11.5,
                                    color: AppTheme.textSecondary,
                                  ),
                                ),
                              ],
                            ),
                          ),
                        ],
                      ),
                    );
                  }),
              ],
            ),
          ),
        ),
      ],
    );
  }

  Widget _buildRegularizationAlertsCard(List<Map<String, dynamic>> pendingRegs) {
    return Container(
      padding: const EdgeInsets.all(14),
      decoration: BoxDecoration(
        color: const Color(0xFFEEF2FF),
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: const Color(0xFFC7D2FE)),
      ),
      child: Column(
        children: [
          Row(
            children: [
              Container(
                padding: const EdgeInsets.all(7),
                decoration: BoxDecoration(
                  color: const Color(0xFFE0E7FF),
                  borderRadius: BorderRadius.circular(10),
                ),
                child: const Icon(Icons.access_time_rounded,
                    color: Color(0xFF4F46E5), size: 18),
              ),
              const SizedBox(width: 10),
              const Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      'Regularization Alerts',
                      style: TextStyle(
                        fontSize: 14,
                        fontWeight: FontWeight.w800,
                        color: AppTheme.textPrimary,
                      ),
                    ),
                    Text(
                      'Awaiting approval',
                      style: TextStyle(fontSize: 11, color: AppTheme.textSecondary),
                    ),
                  ],
                ),
              ),
              _PillBadge(
                text: '${pendingRegs.length} pending',
                bg: const Color(0xFFE0E7FF),
                fg: const Color(0xFF4338CA),
              ),
            ],
          ),
          const SizedBox(height: 10),
          if (pendingRegs.isEmpty)
            Container(
              width: double.infinity,
              padding: const EdgeInsets.symmetric(vertical: 18),
              decoration: BoxDecoration(
                color: Colors.white.withValues(alpha: 0.7),
                borderRadius: BorderRadius.circular(12),
              ),
              child: const Text(
                'No pending requests',
                textAlign: TextAlign.center,
                style: TextStyle(fontSize: 12, color: AppTheme.textSecondary),
              ),
            )
          else
            ...pendingRegs.take(3).map((r) {
              final name = r['employee_name']?.toString() ?? 'Employee';
              final reqType = r['request_type']?.toString() ?? 'Regularization';
              final iso = _toIsoDate(r['request_date'] ?? r['date']);
              return Container(
                margin: const EdgeInsets.only(bottom: 8),
                padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
                decoration: BoxDecoration(
                  color: Colors.white,
                  borderRadius: BorderRadius.circular(12),
                  border: Border.all(color: const Color(0xFFE2E8F0)),
                ),
                child: Row(
                  children: [
                    CircleAvatar(
                      radius: 16,
                      backgroundColor: const Color(0xFFE0E7FF),
                      child: Text(
                        _initials(name),
                        style: const TextStyle(
                          fontSize: 10,
                          fontWeight: FontWeight.w800,
                          color: Color(0xFF4338CA),
                        ),
                      ),
                    ),
                    const SizedBox(width: 10),
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            name,
                            maxLines: 1,
                            overflow: TextOverflow.ellipsis,
                            style: const TextStyle(
                              fontSize: 13,
                              fontWeight: FontWeight.w700,
                              color: AppTheme.textPrimary,
                            ),
                          ),
                          Text(
                            '$reqType • $iso',
                            style: const TextStyle(
                                fontSize: 11, color: AppTheme.textSecondary),
                          ),
                        ],
                      ),
                    ),
                    const _PillBadge(
                      text: 'Pending',
                      bg: Color(0xFFFEF3C7),
                      fg: Color(0xFFB45309),
                    ),
                  ],
                ),
              );
            }),
        ],
      ),
    );
  }
}

class _DashboardStats {
  final int present;
  final int late;
  final int halfDay;
  final int onLeave;
  final int absent;
  final int total;
  final int activePresent;
  final int rate;
  final List<Map<String, dynamic>> pendingLeaves;
  final int approvedCount;
  final int rejectedCount;
  final List<Map<String, dynamic>> pendingRegs;

  const _DashboardStats({
    required this.present,
    required this.late,
    required this.halfDay,
    required this.onLeave,
    required this.absent,
    required this.total,
    required this.activePresent,
    required this.rate,
    required this.pendingLeaves,
    required this.approvedCount,
    required this.rejectedCount,
    required this.pendingRegs,
  });
}

class _KpiBox extends StatelessWidget {
  final VoidCallback? onTap;
  final IconData icon;
  final Color iconBg;
  final Color iconColor;
  final String title;
  final String value;
  final String badgeText;
  final Color badgeBg;
  final Color badgeColor;
  final Widget footer;

  const _KpiBox({
    this.onTap,
    required this.icon,
    required this.iconBg,
    required this.iconColor,
    required this.title,
    required this.value,
    required this.badgeText,
    required this.badgeBg,
    required this.badgeColor,
    required this.footer,
  });

  @override
  Widget build(BuildContext context) {
    return GestureDetector(
      onTap: onTap,
      child: Card(
        child: Padding(
          padding: const EdgeInsets.all(12),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              Row(
                children: [
                  Container(
                    padding: const EdgeInsets.all(6),
                    decoration: BoxDecoration(
                      color: iconBg,
                      shape: BoxShape.circle,
                    ),
                    child: Icon(icon, color: iconColor, size: 15),
                  ),
                  const SizedBox(width: 8),
                  Expanded(
                    child: Text(
                      title,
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
              const SizedBox(height: 10),
              Row(
                children: [
                  Text(
                    value,
                    style: const TextStyle(
                      fontSize: 22,
                      fontWeight: FontWeight.w800,
                      color: AppTheme.textPrimary,
                    ),
                  ),
                  const SizedBox(width: 8),
                  Flexible(
                    child: _PillBadge(
                      text: badgeText,
                      bg: badgeBg,
                      fg: badgeColor,
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 10),
              footer,
            ],
          ),
        ),
      ),
    );
  }
}

class _PillBadge extends StatelessWidget {
  final String text;
  final Color bg;
  final Color fg;

  const _PillBadge({
    required this.text,
    required this.bg,
    required this.fg,
  });

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
      decoration: BoxDecoration(
        color: bg,
        borderRadius: BorderRadius.circular(8),
      ),
      child: Text(
        text,
        maxLines: 1,
        overflow: TextOverflow.ellipsis,
        style: TextStyle(
          fontSize: 10.5,
          fontWeight: FontWeight.w700,
          color: fg,
        ),
      ),
    );
  }
}

class _DotStat extends StatelessWidget {
  final Color color;
  final String label;

  const _DotStat({required this.color, required this.label});

  @override
  Widget build(BuildContext context) {
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        Container(
          width: 6,
          height: 6,
          decoration: BoxDecoration(color: color, shape: BoxShape.circle),
        ),
        const SizedBox(width: 4),
        Text(
          label,
          style: const TextStyle(
            fontSize: 9.5,
            fontWeight: FontWeight.w600,
            color: AppTheme.textSecondary,
          ),
        ),
      ],
    );
  }
}

class _QuickActionPill extends StatelessWidget {
  final IconData icon;
  final String label;
  final Color color;
  final Color bg;
  final VoidCallback? onTap;

  const _QuickActionPill({
    required this.icon,
    required this.label,
    required this.color,
    required this.bg,
    this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    return Material(
      color: Colors.white,
      borderRadius: BorderRadius.circular(24),
      child: InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(24),
        child: Container(
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 9),
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(24),
            border: Border.all(color: AppTheme.borderColor),
          ),
          child: Row(
            mainAxisSize: MainAxisSize.min,
            children: [
              Container(
                padding: const EdgeInsets.all(5),
                decoration: BoxDecoration(
                  color: bg,
                  shape: BoxShape.circle,
                ),
                child: Icon(icon, size: 15, color: color),
              ),
              const SizedBox(width: 8),
              Text(
                label,
                style: const TextStyle(
                  fontSize: 13,
                  fontWeight: FontWeight.w700,
                  color: AppTheme.textPrimary,
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
