import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import '../config/api_config.dart';
import '../models/attendance_models.dart';
import '../models/leave_models.dart';
import '../services/api_client.dart';
import '../theme/app_theme.dart';
import 'leave_dialogs.dart';
import 'mobile_sheet_picker.dart';

class EmployeeLeaveView extends StatefulWidget {
  final ApiClient? apiClient;
  final DateTime? initialDate;

  const EmployeeLeaveView({
    super.key,
    this.apiClient,
    this.initialDate,
  });

  @override
  State<EmployeeLeaveView> createState() => _EmployeeLeaveViewState();
}

class _EmployeeLeaveViewState extends State<EmployeeLeaveView> {
  late final ApiClient _api;
  late DateTime _now;

  bool _isLoading = true;
  String? _error;

  List<LeaveRecord> _myLeaves = [];
  List<LeaveBalanceRow> _apiBalances = [];

  LeaveStatus? _statusFilter;
  String? _typeFilter;
  DateTime? _dateFilter;

  @override
  void initState() {
    super.initState();
    _api = widget.apiClient ?? ApiClient();
    _now = widget.initialDate ?? DateTime.now();
    _loadData();
  }

  Future<void> _loadData() async {
    setState(() {
      _isLoading = true;
      _error = null;
    });

    try {
      final results = await Future.wait([
        _api.get(ApiConfig.myLeaveHistory).catchError((_) => []),
        _api.get(ApiConfig.myRegularizations).catchError((_) => []),
        _api.get(ApiConfig.leaveBalances).catchError((_) => []),
      ]);

      if (!mounted) return;

      final leaveRows = extractMapList(
        results[0],
        ['data', 'requests', 'leaves', 'records', 'rows'],
      );
      final regRows = extractMapList(
        results[1],
        ['data', 'requests', 'regularizations', 'records', 'rows'],
      );
      final balRows = extractMapList(
        results[2],
        ['data', 'balances', 'summary', 'rows'],
      );

      final parsed = <LeaveRecord>[
        ...leaveRows.map((m) => LeaveRecord.fromMap(m)),
        ...regRows.map((m) => LeaveRecord.fromMap(m, isRegularization: true)),
      ]..sort((a, b) => b.startDateIso.compareTo(a.startDateIso));

      setState(() {
        _myLeaves = parsed;
        _apiBalances = balRows.map(LeaveBalanceRow.fromMap).toList();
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

  List<_EntitlementCardData> _buildEntitlements() {
    const specs = <(String code, String name, String period, int defQuota, Color accent, Color bg)>[
      ('PL', 'Paid Leave', 'ANNUAL', 3, Color(0xFF059669), Color(0xFFDCFCE7)),
      ('SL', 'Sick Leave', 'ANNUAL', 6, Color(0xFFE11D48), Color(0xFFFFE4E6)),
      ('EML', 'Emergency Leave', 'ANNUAL', 3, Color(0xFFEA580C), Color(0xFFFFEDD5)),
      ('CL', 'Compensatory Leave', 'ANNUAL', 0, Color(0xFF2563EB), Color(0xFFDBEAFE)),
      ('LOP', 'LOP (Loss Of Pay)', 'ANNUAL', 0, Color(0xFF2563EB), Color(0xFFDBEAFE)),
      ('WVR', 'Waiver', 'MONTHLY', 3, Color(0xFF7C3AED), Color(0xFFEDE9FE)),
    ];

    final apiMap = <String, LeaveBalanceRow>{
      for (final b in _apiBalances) b.code: b,
    };

    return specs.map((s) {
      final code = s.$1;
      final apiRow = apiMap[code];
      final approvedUsed = _myLeaves
          .where((l) => l.leaveTypeCode == code && l.status == LeaveStatus.approved)
          .fold<int>(0, (sum, l) => sum + l.durationDays);

      final granted = apiRow?.granted ?? s.$4;
      final used = apiRow?.applied ?? approvedUsed;
      final left = apiRow?.available ?? (granted - used).clamp(0, 999);
      final pct = granted > 0 ? ((left / granted) * 100).round().clamp(0, 100) : 0;

      return _EntitlementCardData(
        code: code,
        name: s.$2,
        periodBadge: s.$3,
        quotaLabel: s.$3 == 'MONTHLY' ? '$granted / mo' : '${granted}d',
        left: left,
        used: used,
        percent: pct,
        accent: s.$5,
        bg: s.$6,
        isMonthly: s.$3 == 'MONTHLY',
      );
    }).toList();
  }

  Future<void> _handleApplyLeave(List<_EntitlementCardData> entitlements) async {
    final balMap = <String, (int, int)>{
      for (final e in entitlements) e.name: (e.left, e.left + e.used),
    };
    final payload = await showApplyLeaveDialog(
      context,
      balancesByType: balMap,
    );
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
      await _loadData();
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
      await _loadData();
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

  @override
  Widget build(BuildContext context) {
    final entitlements = _buildEntitlements();
    final leaveTypes = _myLeaves
        .map((l) => l.leaveType)
        .where((t) => t.isNotEmpty)
        .toSet()
        .toList()
      ..sort();

    final filtered = _myLeaves.where((l) {
      if (_statusFilter != null && l.status != _statusFilter) return false;
      if (_typeFilter != null && l.leaveType != _typeFilter) return false;
      if (_dateFilter != null && !l.coversDate(_dateFilter!)) return false;
      return true;
    }).toList();

    return RefreshIndicator(
      onRefresh: _loadData,
      child: ListView(
        padding: const EdgeInsets.fromLTRB(16, 14, 16, 28),
        children: [
          // Header + EMPLOYEE PORTAL pill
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
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Wrap(
                      spacing: 8,
                      runSpacing: 4,
                      crossAxisAlignment: WrapCrossAlignment.center,
                      children: [
                        const Text(
                          'Leave Management',
                          style: TextStyle(
                            fontSize: 20,
                            fontWeight: FontWeight.w800,
                            color: AppTheme.textPrimary,
                            letterSpacing: -0.4,
                          ),
                        ),
                        Container(
                          padding: const EdgeInsets.symmetric(
                            horizontal: 8,
                            vertical: 3,
                          ),
                          decoration: BoxDecoration(
                            color: const Color(0xFFDBEAFE),
                            borderRadius: BorderRadius.circular(10),
                          ),
                          child: const Text(
                            'EMPLOYEE PORTAL',
                            style: TextStyle(
                              fontSize: 9.5,
                              fontWeight: FontWeight.w800,
                              color: Color(0xFF1D4ED8),
                            ),
                          ),
                        ),
                      ],
                    ),
                    const SizedBox(height: 3),
                    const Text(
                      'View your personal leave entitlement, submit requests, and check leave history',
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
          const SizedBox(height: 12),

          // + APPLY FOR LEAVE CTA
          FilledButton.icon(
            onPressed: () => _handleApplyLeave(entitlements),
            icon: const Icon(Icons.add_rounded, size: 18),
            label: const Text('APPLY FOR LEAVE'),
            style: FilledButton.styleFrom(
              backgroundColor: const Color(0xFF334155),
              padding: const EdgeInsets.symmetric(vertical: 13),
              shape: RoundedRectangleBorder(
                borderRadius: BorderRadius.circular(14),
              ),
              textStyle: const TextStyle(
                fontSize: 13,
                fontWeight: FontWeight.w800,
                letterSpacing: 0.4,
              ),
            ),
          ),
          const SizedBox(height: 16),

          // Entitlements Section Header
          Row(
            children: [
              const Icon(
                Icons.auto_awesome_outlined,
                size: 16,
                color: AppTheme.textSecondary,
              ),
              const SizedBox(width: 6),
              const Expanded(
                child: Text(
                  'MY LEAVE ENTITLEMENTS & BALANCES',
                  style: TextStyle(
                    fontSize: 11,
                    fontWeight: FontWeight.w800,
                    color: AppTheme.textSecondary,
                    letterSpacing: 0.4,
                  ),
                ),
              ),
              Text(
                'Quota ${_now.year}',
                style: const TextStyle(
                  fontSize: 11,
                  color: AppTheme.textSecondary,
                ),
              ),
            ],
          ),
          const SizedBox(height: 10),

          // Horizontal Entitlements Cards
          SizedBox(
            height: 132,
            child: ListView.separated(
              scrollDirection: Axis.horizontal,
              itemCount: entitlements.length,
              separatorBuilder: (_, _) => const SizedBox(width: 10),
              itemBuilder: (_, index) => _EntitlementCard(
                data: entitlements[index],
              ),
            ),
          ),
          const SizedBox(height: 18),

          // My Leave Applications Header
          Text(
            'MY LEAVE APPLICATIONS (${_myLeaves.length})',
            style: const TextStyle(
              fontSize: 12,
              fontWeight: FontWeight.w800,
              color: AppTheme.textPrimary,
              letterSpacing: 0.4,
            ),
          ),
          const SizedBox(height: 10),

          // Status Filter Pills (All, Pending, Approved, Rejected, Cancelled)
          SingleChildScrollView(
            scrollDirection: Axis.horizontal,
            child: Row(
              children: [
                _StatusPillFilter(
                  label: 'All',
                  active: _statusFilter == null,
                  onTap: () => setState(() => _statusFilter = null),
                ),
                ...LeaveStatus.values.map((st) {
                  final text = st.name[0].toUpperCase() + st.name.substring(1);
                  return Padding(
                    padding: const EdgeInsets.only(left: 6),
                    child: _StatusPillFilter(
                      label: text,
                      active: _statusFilter == st,
                      onTap: () => setState(() => _statusFilter = st),
                    ),
                  );
                }),
              ],
            ),
          ),
          const SizedBox(height: 10),

          // Type & Date Filter Chips
          SingleChildScrollView(
            scrollDirection: Axis.horizontal,
            child: Row(
              children: [
                MobileFilterChip(
                  label: _typeFilter ?? 'All Leave Types',
                  icon: Icons.category_outlined,
                  isActive: _typeFilter != null,
                  onTap: () => showMobileOptionSheet<String>(
                    context: context,
                    title: 'Filter by Leave Type',
                    allLabel: 'All Leave Types',
                    selectedValue: _typeFilter,
                    options: leaveTypes
                        .map((t) => MobileOption<String?>(value: t, label: t))
                        .toList(),
                    onSelected: (v) => setState(() => _typeFilter = v),
                  ),
                  onClear: _typeFilter != null
                      ? () => setState(() => _typeFilter = null)
                      : null,
                ),
                const SizedBox(width: 8),
                MobileFilterChip(
                  label: _dateFilter != null
                      ? DateFormat('dd/MM/yyyy').format(_dateFilter!)
                      : 'Date Filter',
                  icon: Icons.calendar_today_outlined,
                  isActive: _dateFilter != null,
                  onTap: () async {
                    final picked = await showDatePicker(
                      context: context,
                      initialDate: _dateFilter ?? _now,
                      firstDate: DateTime(2020),
                      lastDate: DateTime(2032),
                    );
                    if (picked != null) {
                      setState(() => _dateFilter = picked);
                    }
                  },
                  onClear: _dateFilter != null
                      ? () => setState(() => _dateFilter = null)
                      : null,
                ),
              ],
            ),
          ),
          const SizedBox(height: 12),

          if (_isLoading)
            const Padding(
              padding: EdgeInsets.all(36),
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
                      onPressed: _loadData,
                      icon: const Icon(Icons.refresh_rounded, size: 16),
                      label: const Text('Retry'),
                    ),
                  ],
                ),
              ),
            )
          else if (filtered.isEmpty)
            const Card(
              child: Padding(
                padding: EdgeInsets.all(28),
                child: Center(
                  child: Text(
                    'No leave applications found.',
                    style: TextStyle(color: AppTheme.textSecondary),
                  ),
                ),
              ),
            )
          else
            ...filtered.map((rec) {
              final meta = metaForLeaveType(rec.leaveType);
              final statusStyle = leaveStatusStyle(rec.status);
              return Padding(
                padding: const EdgeInsets.only(bottom: 10),
                child: Material(
                  color: Colors.white,
                  borderRadius: BorderRadius.circular(18),
                  child: InkWell(
                    onTap: () => showLeaveDetailsDialog(
                      context,
                      record: rec,
                      canApprove: false,
                      canCancel: rec.status == LeaveStatus.pending,
                      onCancel: _cancelLeave,
                    ),
                    borderRadius: BorderRadius.circular(18),
                    child: Container(
                      padding: const EdgeInsets.all(14),
                      decoration: BoxDecoration(
                        borderRadius: BorderRadius.circular(18),
                        border: Border.all(color: AppTheme.borderColor),
                      ),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Row(
                            children: [
                              Container(
                                padding: const EdgeInsets.symmetric(
                                  horizontal: 9,
                                  vertical: 4,
                                ),
                                decoration: BoxDecoration(
                                  color: meta.bgColor,
                                  borderRadius: BorderRadius.circular(8),
                                ),
                                child: Text(
                                  rec.leaveType.toUpperCase(),
                                  style: TextStyle(
                                    fontSize: 10.5,
                                    fontWeight: FontWeight.w800,
                                    color: meta.accentColor,
                                  ),
                                ),
                              ),
                              const Spacer(),
                              Container(
                                padding: const EdgeInsets.symmetric(
                                  horizontal: 9,
                                  vertical: 4,
                                ),
                                decoration: BoxDecoration(
                                  color: statusStyle.bgColor,
                                  borderRadius: BorderRadius.circular(10),
                                ),
                                child: Text(
                                  statusStyle.label,
                                  style: TextStyle(
                                    fontSize: 10.5,
                                    fontWeight: FontWeight.w800,
                                    color: statusStyle.textColor,
                                  ),
                                ),
                              ),
                              const SizedBox(width: 4),
                              const Icon(
                                Icons.chevron_right_rounded,
                                size: 18,
                                color: Color(0xFF94A3B8),
                              ),
                            ],
                          ),
                          const SizedBox(height: 8),
                          Text(
                            '${formatDateRange(rec.startDateIso, rec.endDateIso)} (${rec.durationLabel})',
                            style: const TextStyle(
                              fontSize: 14,
                              fontWeight: FontWeight.w700,
                              color: AppTheme.textPrimary,
                            ),
                          ),
                          if (rec.reason.isNotEmpty && rec.reason != '-') ...[
                            const SizedBox(height: 3),
                            Text(
                              rec.reason,
                              maxLines: 2,
                              overflow: TextOverflow.ellipsis,
                              style: const TextStyle(
                                fontSize: 12.5,
                                color: AppTheme.textSecondary,
                              ),
                            ),
                          ],
                          const SizedBox(height: 6),
                          Text(
                            'Applied on ${formatDisplayDate(rec.submittedIso)}',
                            style: const TextStyle(
                              fontSize: 11,
                              color: AppTheme.textSecondary,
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
      ),
    );
  }
}

class _EntitlementCardData {
  final String code;
  final String name;
  final String periodBadge;
  final String quotaLabel;
  final int left;
  final int used;
  final int percent;
  final Color accent;
  final Color bg;
  final bool isMonthly;

  const _EntitlementCardData({
    required this.code,
    required this.name,
    required this.periodBadge,
    required this.quotaLabel,
    required this.left,
    required this.used,
    required this.percent,
    required this.accent,
    required this.bg,
    required this.isMonthly,
  });
}

class _EntitlementCard extends StatelessWidget {
  final _EntitlementCardData data;

  const _EntitlementCard({required this.data});

  @override
  Widget build(BuildContext context) {
    return Container(
      width: 162,
      padding: const EdgeInsets.all(12),
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: AppTheme.borderColor),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        mainAxisAlignment: MainAxisAlignment.spaceBetween,
        children: [
          Row(
            children: [
              Container(
                padding: const EdgeInsets.symmetric(horizontal: 7, vertical: 2),
                decoration: BoxDecoration(
                  color: data.bg,
                  borderRadius: BorderRadius.circular(8),
                ),
                child: Text(
                  data.periodBadge,
                  style: TextStyle(
                    fontSize: 9,
                    fontWeight: FontWeight.w800,
                    color: data.accent,
                  ),
                ),
              ),
              const Spacer(),
              Text(
                data.quotaLabel,
                style: const TextStyle(
                  fontSize: 11,
                  fontWeight: FontWeight.w600,
                  color: AppTheme.textSecondary,
                ),
              ),
            ],
          ),
          Text(
            data.name,
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
            style: const TextStyle(
              fontSize: 12.5,
              fontWeight: FontWeight.w700,
              color: AppTheme.textPrimary,
            ),
          ),
          RichText(
            text: TextSpan(
              children: [
                TextSpan(
                  text: '${data.left} ',
                  style: const TextStyle(
                    fontSize: 20,
                    fontWeight: FontWeight.w800,
                    color: AppTheme.textPrimary,
                  ),
                ),
                TextSpan(
                  text: data.isMonthly ? 'left' : 'days left',
                  style: const TextStyle(
                    fontSize: 11.5,
                    color: AppTheme.textSecondary,
                  ),
                ),
              ],
            ),
          ),
          Column(
            children: [
              Row(
                mainAxisAlignment: MainAxisAlignment.spaceBetween,
                children: [
                  Text(
                    'Used: ${data.used}',
                    style: const TextStyle(
                      fontSize: 10.5,
                      color: AppTheme.textSecondary,
                    ),
                  ),
                  Text(
                    '${data.percent}%',
                    style: const TextStyle(
                      fontSize: 10.5,
                      fontWeight: FontWeight.w700,
                      color: AppTheme.textSecondary,
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 4),
              ClipRRect(
                borderRadius: BorderRadius.circular(4),
                child: LinearProgressIndicator(
                  value: data.percent / 100,
                  minHeight: 4,
                  backgroundColor: const Color(0xFFF1F5F9),
                  valueColor: AlwaysStoppedAnimation<Color>(data.accent),
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }
}

class _StatusPillFilter extends StatelessWidget {
  final String label;
  final bool active;
  final VoidCallback onTap;

  const _StatusPillFilter({
    required this.label,
    required this.active,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(20),
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 13, vertical: 7),
        decoration: BoxDecoration(
          color: active ? const Color(0xFF0F172A) : Colors.white,
          borderRadius: BorderRadius.circular(20),
          border: Border.all(
            color: active ? const Color(0xFF0F172A) : AppTheme.borderColor,
          ),
        ),
        child: Text(
          label,
          style: TextStyle(
            fontSize: 12,
            fontWeight: FontWeight.w700,
            color: active ? Colors.white : AppTheme.textPrimary,
          ),
        ),
      ),
    );
  }
}
