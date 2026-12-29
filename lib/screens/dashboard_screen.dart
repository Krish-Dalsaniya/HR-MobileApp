import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import 'package:provider/provider.dart';
import '../config/api_config.dart';
import '../providers/auth_provider.dart';
import '../services/api_client.dart';
import '../theme/app_theme.dart';

class DashboardScreen extends StatefulWidget {
  final ValueChanged<int>? onAlertCountChanged;
  final VoidCallback? onOpenLeaves;
  final VoidCallback? onOpenAttendance;
  final VoidCallback? onOpenRegularizations;
  final VoidCallback? onOpenHolidays;

  const DashboardScreen({
    super.key,
    this.onAlertCountChanged,
    this.onOpenLeaves,
    this.onOpenAttendance,
    this.onOpenRegularizations,
    this.onOpenHolidays,
  });

  @override
  State<DashboardScreen> createState() => _DashboardScreenState();
}

class _DashboardScreenState extends State<DashboardScreen> {
  final ApiClient _api = ApiClient();

  bool _isLoading = true;
  String? _error;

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
        padding: const EdgeInsets.fromLTRB(16, 12, 16, 28),
        children: [
          _buildMobileHeroCard(auth, stats),
          const SizedBox(height: 14),
          _buildQuickActionsStrip(auth, stats),
          const SizedBox(height: 14),
          if (_isLoading)
            const Padding(
              padding: EdgeInsets.symmetric(vertical: 48),
              child: Center(child: CircularProgressIndicator()),
            )
          else if (_error != null)
            _buildErrorCard()
          else ...[
            if (auth.isHrOrAdmin) ...[
              _buildMobileStatsStrip(stats),
              const SizedBox(height: 14),
            ],
            if (stats.pendingLeaves.isNotEmpty || !auth.isHrOrAdmin) ...[
              _buildLeaveAlertsCard(
                stats.pendingLeaves,
                isManager: auth.isHrOrAdmin,
              ),
              const SizedBox(height: 14),
            ],
            if (auth.isHrOrAdmin) ...[
              _buildLivePunchFeedCard(),
              const SizedBox(height: 14),
            ],
            _buildRecentLeavesCard(isManager: auth.isHrOrAdmin),
            const SizedBox(height: 14),
            _buildUpcomingHolidaysStrip(upcomingHolidays),
            if (stats.pendingRegs.isNotEmpty) ...[
              const SizedBox(height: 14),
              _buildRegularizationAlertsCard(stats.pendingRegs),
            ],
          ],
        ],
      ),
    );
  }

  Widget _buildMobileHeroCard(AuthProvider auth, _DashboardStats stats) {
    final imageUrl = auth.user?['image_url']?.toString();
    final todayLabel = DateFormat('EEE, dd MMM yyyy').format(DateTime.now());
    final todayMyLog = _todayRecords.isNotEmpty ? _todayRecords.first : null;
    final myStatus = todayMyLog?['status']?.toString() ?? 'No Punch';
    final myClockIn = _formatPunchTime(
      todayMyLog?['in_time'] ?? todayMyLog?['clock_in'],
    );

    return Container(
      padding: const EdgeInsets.all(18),
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(22),
        gradient: const LinearGradient(
          colors: [Color(0xFF0F172A), Color(0xFF1E3A8A)],
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
        ),
        boxShadow: [
          BoxShadow(
            color: const Color(0xFF1E3A8A).withValues(alpha: 0.22),
            blurRadius: 18,
            offset: const Offset(0, 8),
          ),
        ],
      ),
      child: Column(
        children: [
          Row(
            children: [
              Container(
                padding: const EdgeInsets.all(2),
                decoration: BoxDecoration(
                  shape: BoxShape.circle,
                  border: Border.all(
                    color: Colors.white.withValues(alpha: 0.4),
                    width: 1.5,
                  ),
                ),
                child: CircleAvatar(
                  radius: 24,
                  backgroundColor: Colors.white.withValues(alpha: 0.16),
                  backgroundImage: (imageUrl != null && imageUrl.isNotEmpty)
                      ? NetworkImage(imageUrl)
                      : null,
                  child: (imageUrl == null || imageUrl.isEmpty)
                      ? Text(
                          _initials(auth.userName),
                          style: const TextStyle(
                            fontSize: 17,
                            fontWeight: FontWeight.w800,
                            color: Colors.white,
                          ),
                        )
                      : null,
                ),
              ),
              const SizedBox(width: 12),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      'Hi, ${auth.userName}',
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: const TextStyle(
                        fontSize: 18.5,
                        fontWeight: FontWeight.w800,
                        color: Colors.white,
                        letterSpacing: -0.3,
                      ),
                    ),
                    const SizedBox(height: 3),
                    Row(
                      children: [
                        Container(
                          padding: const EdgeInsets.symmetric(
                            horizontal: 8,
                            vertical: 2,
                          ),
                          decoration: BoxDecoration(
                            color: Colors.white.withValues(alpha: 0.16),
                            borderRadius: BorderRadius.circular(8),
                          ),
                          child: Text(
                            auth.userRole.toUpperCase(),
                            style: const TextStyle(
                              fontSize: 9.5,
                              fontWeight: FontWeight.w800,
                              color: Colors.white,
                              letterSpacing: 0.5,
                            ),
                          ),
                        ),
                        const SizedBox(width: 8),
                        Flexible(
                          child: Text(
                            todayLabel,
                            maxLines: 1,
                            overflow: TextOverflow.ellipsis,
                            style: TextStyle(
                              fontSize: 11.5,
                              color: Colors.white.withValues(alpha: 0.78),
                            ),
                          ),
                        ),
                      ],
                    ),
                  ],
                ),
              ),
            ],
          ),
          const SizedBox(height: 16),
          Container(
            padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 11),
            decoration: BoxDecoration(
              color: Colors.white.withValues(alpha: 0.12),
              borderRadius: BorderRadius.circular(16),
            ),
            child: auth.isHrOrAdmin
                ? Row(
                    children: [
                      _HeroStat(
                        label: 'Present',
                        value: '${stats.activePresent}',
                        onTap: widget.onOpenAttendance,
                      ),
                      _HeroDivider(),
                      _HeroStat(
                        label: 'Late',
                        value: '${stats.late}',
                        onTap: widget.onOpenAttendance,
                      ),
                      _HeroDivider(),
                      _HeroStat(
                        label: 'Rate',
                        value: '${stats.rate}%',
                        onTap: widget.onOpenAttendance,
                      ),
                      _HeroDivider(),
                      _HeroStat(
                        label: 'Pending',
                        value: '${stats.pendingLeaves.length}',
                        onTap: widget.onOpenLeaves,
                      ),
                    ],
                  )
                : Row(
                    children: [
                      _HeroStat(
                        label: 'Today',
                        value: myStatus,
                        onTap: widget.onOpenAttendance,
                      ),
                      _HeroDivider(),
                      _HeroStat(
                        label: 'Clock In',
                        value: myClockIn,
                        onTap: widget.onOpenAttendance,
                      ),
                      _HeroDivider(),
                      _HeroStat(
                        label: 'Pending Leaves',
                        value: '${stats.pendingLeaves.length}',
                        onTap: widget.onOpenLeaves,
                      ),
                    ],
                  ),
          ),
        ],
      ),
    );
  }

  Widget _buildQuickActionsStrip(AuthProvider auth, _DashboardStats stats) {
    final pendingCount = stats.pendingLeaves.length;
    return Row(
      children: [
        Expanded(
          child: _QuickActionPill(
            icon: Icons.access_time_filled_rounded,
            label: auth.isHrOrAdmin ? 'Attendance' : 'My Punches',
            color: const Color(0xFF059669),
            bg: const Color(0xFFECFDF5),
            onTap: widget.onOpenAttendance,
          ),
        ),
        const SizedBox(width: 8),
        Expanded(
          child: _QuickActionPill(
            icon: Icons.event_available_rounded,
            label: pendingCount > 0 ? 'Leaves ($pendingCount)' : 'Leaves',
            color: const Color(0xFFE11D48),
            bg: const Color(0xFFFFF1F2),
            onTap: widget.onOpenLeaves,
          ),
        ),
        const SizedBox(width: 8),
        _QuickActionIconBtn(
          icon: Icons.refresh_rounded,
          onTap: _loadDashboard,
        ),
      ],
    );
  }

  Widget _buildMobileStatsStrip(_DashboardStats stats) {
    final items = [
      (
        'Present',
        stats.present,
        Icons.check_circle_outline_rounded,
        const Color(0xFF059669),
        const Color(0xFFECFDF5),
      ),
      (
        'Late',
        stats.late,
        Icons.schedule_rounded,
        const Color(0xFFD97706),
        const Color(0xFFFEF3C7),
      ),
      (
        'Half Day',
        stats.halfDay,
        Icons.timelapse_rounded,
        const Color(0xFF7C3AED),
        const Color(0xFFEDE9FE),
      ),
      (
        'On Leave',
        stats.onLeave,
        Icons.beach_access_rounded,
        const Color(0xFF2563EB),
        const Color(0xFFDBEAFE),
      ),
      (
        'Absent',
        stats.absent,
        Icons.cancel_outlined,
        const Color(0xFFE11D48),
        const Color(0xFFFFE4E6),
      ),
    ];

    Widget buildTile((String, int, IconData, Color, Color) item) {
      return Expanded(
        child: Material(
          color: Colors.white,
          borderRadius: BorderRadius.circular(16),
          child: InkWell(
            onTap: widget.onOpenAttendance,
            borderRadius: BorderRadius.circular(16),
            child: Container(
              padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 11),
              decoration: BoxDecoration(
                borderRadius: BorderRadius.circular(16),
                border: Border.all(color: AppTheme.borderColor),
              ),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      Container(
                        padding: const EdgeInsets.all(5),
                        decoration: BoxDecoration(
                          color: item.$5,
                          borderRadius: BorderRadius.circular(8),
                        ),
                        child: Icon(item.$3, size: 15, color: item.$4),
                      ),
                      const Spacer(),
                      Text(
                        '${item.$2}',
                        style: const TextStyle(
                          fontSize: 18,
                          fontWeight: FontWeight.w800,
                          color: AppTheme.textPrimary,
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 6),
                  Text(
                    item.$1,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    style: const TextStyle(
                      fontSize: 12,
                      fontWeight: FontWeight.w600,
                      color: AppTheme.textSecondary,
                    ),
                  ),
                ],
              ),
            ),
          ),
        ),
      );
    }

    return Column(
      children: [
        Row(
          children: [
            buildTile(items[0]),
            const SizedBox(width: 8),
            buildTile(items[1]),
            const SizedBox(width: 8),
            buildTile(items[2]),
          ],
        ),
        const SizedBox(height: 8),
        Row(
          children: [
            buildTile(items[3]),
            const SizedBox(width: 8),
            buildTile(items[4]),
          ],
        ),
      ],
    );
  }

  Widget _buildUpcomingHolidaysStrip(List<Map<String, dynamic>> holidays) {
    final preview = holidays.take(3).toList();
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Padding(
          padding: const EdgeInsets.symmetric(horizontal: 2),
          child: Row(
            children: [
              const Expanded(
                child: Text(
                  'Upcoming Holidays',
                  style: TextStyle(
                    fontSize: 15,
                    fontWeight: FontWeight.w800,
                    color: AppTheme.textPrimary,
                  ),
                ),
              ),
              if (holidays.isNotEmpty || widget.onOpenHolidays != null)
                TextButton(
                  onPressed: () {
                    if (widget.onOpenHolidays != null) {
                      widget.onOpenHolidays!();
                    } else {
                      _showAllHolidaysSheet(holidays);
                    }
                  },
                  style: TextButton.styleFrom(
                    padding: const EdgeInsets.symmetric(
                      horizontal: 10,
                      vertical: 4,
                    ),
                    minimumSize: Size.zero,
                    tapTargetSize: MaterialTapTargetSize.shrinkWrap,
                  ),
                  child: const Text(
                    'View All',
                    style: TextStyle(
                      fontSize: 12.5,
                      fontWeight: FontWeight.w700,
                      color: AppTheme.primaryLight,
                    ),
                  ),
                ),
            ],
          ),
        ),
        const SizedBox(height: 10),
        if (preview.isEmpty)
          const Card(
            child: Padding(
              padding: EdgeInsets.all(16),
              child: Center(
                child: Text(
                  'No upcoming holidays',
                  style: TextStyle(fontSize: 12.5, color: AppTheme.textSecondary),
                ),
              ),
            ),
          )
        else
          ...preview.map((h) {
            final iso = _toIsoDate(h['holiday_date'] ?? h['date']);
            final d = iso.isNotEmpty ? DateTime.tryParse(iso) : null;
            final dayNum = d != null ? '${d.day}' : 'H';
            final monStr = d != null
                ? DateFormat('MMM').format(d).toUpperCase()
                : '';
            final dateStr = d != null
                ? DateFormat('EEEE, dd MMM yyyy').format(d)
                : iso;
            final name = h['holiday_name']?.toString() ??
                h['name']?.toString() ??
                'Holiday';
            return Container(
              margin: const EdgeInsets.only(bottom: 10),
              padding: const EdgeInsets.all(12),
              decoration: BoxDecoration(
                color: Colors.white,
                borderRadius: BorderRadius.circular(18),
                border: Border.all(color: AppTheme.borderColor),
              ),
              child: Row(
                children: [
                  Container(
                    width: 44,
                    height: 44,
                    decoration: BoxDecoration(
                      color: const Color(0xFFEEF2FF),
                      borderRadius: BorderRadius.circular(12),
                    ),
                    child: Column(
                      mainAxisAlignment: MainAxisAlignment.center,
                      children: [
                        Text(
                          dayNum,
                          style: const TextStyle(
                            fontSize: 15,
                            height: 1.0,
                            fontWeight: FontWeight.w800,
                            color: Color(0xFF4F46E5),
                          ),
                        ),
                        if (monStr.isNotEmpty)
                          Text(
                            monStr,
                            style: const TextStyle(
                              fontSize: 9.5,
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
                      mainAxisAlignment: MainAxisAlignment.center,
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          name,
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          style: const TextStyle(
                            fontSize: 14,
                            fontWeight: FontWeight.w700,
                            color: AppTheme.textPrimary,
                          ),
                        ),
                        const SizedBox(height: 2),
                        Text(
                          dateStr,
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
            );
          }),
      ],
    );
  }

  void _showAllHolidaysSheet(List<Map<String, dynamic>> holidays) {
    showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      backgroundColor: Colors.transparent,
      builder: (ctx) => Container(
        constraints: BoxConstraints(
          maxHeight: MediaQuery.of(ctx).size.height * 0.72,
        ),
        decoration: const BoxDecoration(
          color: Colors.white,
          borderRadius: BorderRadius.vertical(top: Radius.circular(24)),
        ),
        child: SafeArea(
          top: false,
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              const SizedBox(height: 10),
              Container(
                width: 40,
                height: 4,
                decoration: BoxDecoration(
                  color: const Color(0xFFCBD5E1),
                  borderRadius: BorderRadius.circular(2),
                ),
              ),
              Padding(
                padding: const EdgeInsets.fromLTRB(18, 12, 10, 8),
                child: Row(
                  children: [
                    const Expanded(
                      child: Text(
                        'Upcoming Holidays',
                        style: TextStyle(
                          fontSize: 18,
                          fontWeight: FontWeight.w800,
                          color: AppTheme.textPrimary,
                        ),
                      ),
                    ),
                    IconButton(
                      onPressed: () => Navigator.pop(ctx),
                      icon: const Icon(Icons.close_rounded),
                    ),
                  ],
                ),
              ),
              const Divider(height: 1, color: AppTheme.borderColor),
              Flexible(
                child: ListView.separated(
                  shrinkWrap: true,
                  padding: const EdgeInsets.all(16),
                  itemCount: holidays.length,
                  separatorBuilder: (_, _) => const SizedBox(height: 10),
                  itemBuilder: (_, index) {
                    final h = holidays[index];
                    final iso = _toIsoDate(h['holiday_date'] ?? h['date']);
                    final d = iso.isNotEmpty ? DateTime.tryParse(iso) : null;
                    final dayNum = d != null ? '${d.day}' : 'H';
                    final monStr = d != null
                        ? DateFormat('MMM').format(d).toUpperCase()
                        : '';
                    final dateStr = d != null
                        ? DateFormat('EEEE, dd MMM yyyy').format(d)
                        : iso;
                    final name = h['holiday_name']?.toString() ??
                        h['name']?.toString() ??
                        'Holiday';
                    return Container(
                      padding: const EdgeInsets.all(12),
                      decoration: BoxDecoration(
                        color: const Color(0xFFF8FAFC),
                        borderRadius: BorderRadius.circular(14),
                        border: Border.all(color: AppTheme.borderColor),
                      ),
                      child: Row(
                        children: [
                          Container(
                            width: 44,
                            height: 44,
                            decoration: BoxDecoration(
                              color: const Color(0xFFEEF2FF),
                              borderRadius: BorderRadius.circular(12),
                            ),
                            child: Column(
                              mainAxisAlignment: MainAxisAlignment.center,
                              children: [
                                Text(
                                  dayNum,
                                  style: const TextStyle(
                                    fontSize: 15,
                                    height: 1.0,
                                    fontWeight: FontWeight.w800,
                                    color: Color(0xFF4F46E5),
                                  ),
                                ),
                                if (monStr.isNotEmpty)
                                  Text(
                                    monStr,
                                    style: const TextStyle(
                                      fontSize: 9.5,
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
                                  style: const TextStyle(
                                    fontSize: 14,
                                    fontWeight: FontWeight.w700,
                                    color: AppTheme.textPrimary,
                                  ),
                                ),
                                const SizedBox(height: 2),
                                Text(
                                  dateStr,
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
                    );
                  },
                ),
              ),
            ],
          ),
        ),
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

  Widget _buildRegularizationAlertsCard(List<Map<String, dynamic>> pendingRegs) {
    return GestureDetector(
      onTap: widget.onOpenRegularizations,
      child: Container(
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

class _HeroStat extends StatelessWidget {
  final String label;
  final String value;
  final VoidCallback? onTap;

  const _HeroStat({
    required this.label,
    required this.value,
    this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    return Expanded(
      child: InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(10),
        child: Column(
          children: [
            Text(
              value,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: const TextStyle(
                fontSize: 16,
                fontWeight: FontWeight.w800,
                color: Colors.white,
              ),
            ),
            const SizedBox(height: 2),
            Text(
              label,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: TextStyle(
                fontSize: 10.5,
                fontWeight: FontWeight.w500,
                color: Colors.white.withValues(alpha: 0.72),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _HeroDivider extends StatelessWidget {
  @override
  Widget build(BuildContext context) {
    return Container(
      width: 1,
      height: 26,
      color: Colors.white.withValues(alpha: 0.16),
    );
  }
}

class _QuickActionIconBtn extends StatelessWidget {
  final IconData icon;
  final VoidCallback? onTap;

  const _QuickActionIconBtn({required this.icon, this.onTap});

  @override
  Widget build(BuildContext context) {
    return Material(
      color: Colors.white,
      shape: const CircleBorder(),
      child: InkWell(
        onTap: onTap,
        customBorder: const CircleBorder(),
        child: Container(
          width: 44,
          height: 44,
          decoration: BoxDecoration(
            shape: BoxShape.circle,
            border: Border.all(color: AppTheme.borderColor),
          ),
          child: Icon(icon, size: 20, color: AppTheme.textPrimary),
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
