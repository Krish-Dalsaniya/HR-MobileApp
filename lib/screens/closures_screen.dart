import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import 'package:provider/provider.dart';
import '../config/api_config.dart';
import '../models/attendance_models.dart';
import '../models/closure_models.dart';
import '../providers/auth_provider.dart';
import '../services/api_client.dart';
import '../theme/app_theme.dart';
import '../utils/csv_exporter.dart';
import '../widgets/closure_dialogs.dart';
import '../widgets/mobile_sheet_picker.dart';

class ClosuresScreen extends StatefulWidget {
  final ApiClient? apiClient;
  final DateTime? initialDate;

  const ClosuresScreen({
    super.key,
    this.apiClient,
    this.initialDate,
  });

  @override
  State<ClosuresScreen> createState() => _ClosuresScreenState();
}

class _ClosuresScreenState extends State<ClosuresScreen> {
  late final ApiClient _api;
  late DateTime _now;
  final TextEditingController _searchCtrl = TextEditingController();

  bool _isLoading = true;
  String? _error;

  List<ClosureRecord> _closures = [];
  ClosureMetrics _metrics = const ClosureMetrics();

  String _searchTerm = '';
  String? _employeeFilter;
  String? _statusFilter;
  DateTime? _dateFilter;

  @override
  void initState() {
    super.initState();
    _api = widget.apiClient ?? ApiClient();
    _now = widget.initialDate ?? DateTime.now();
    _loadData();
  }

  @override
  void dispose() {
    _searchCtrl.dispose();
    super.dispose();
  }

  Future<void> _loadData() async {
    setState(() {
      _isLoading = true;
      _error = null;
    });

    try {
      final results = await Future.wait([
        _api.get(ApiConfig.pmsClosures),
        _api.get(ApiConfig.pmsClosureMetrics).catchError((_) => <String, dynamic>{}),
      ]);
      if (!mounted) return;

      final rows = extractMapList(results[0], ['data', 'closures', 'rows']);
      final parsedClosures = rows.map(ClosureRecord.fromMap).toList();

      final rawMetrics = results[1];
      ClosureMetrics parsedMetrics = const ClosureMetrics();
      if (rawMetrics is Map<String, dynamic>) {
        final inner = rawMetrics['data'] is Map<String, dynamic>
            ? rawMetrics['data'] as Map<String, dynamic>
            : rawMetrics;
        parsedMetrics = ClosureMetrics.fromMap(inner);
      }

      setState(() {
        _closures = parsedClosures;
        _metrics = parsedMetrics;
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

  Future<void> _approveClosure(ClosureRecord record) async {
    try {
      await _api.put(
        ApiConfig.pmsClosureById(record.id),
        body: {'status': 'Approved'},
      );
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(
            content: Text('Closure approved successfully'),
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

  Future<void> _deleteClosure(ClosureRecord record) async {
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('Delete Closure?'),
        content: const Text('Are you sure you want to delete this closure?'),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(ctx, false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(ctx, true),
            style: FilledButton.styleFrom(
              backgroundColor: const Color(0xFFE11D48),
            ),
            child: const Text('Delete'),
          ),
        ],
      ),
    );
    if (confirmed != true) return;

    try {
      await _api.delete(ApiConfig.pmsClosureById(record.id));
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(
            content: Text('Closure deleted successfully'),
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

  Future<void> _openForm({ClosureRecord? existing}) async {
    ClosureRecord? detail = existing;
    if (existing?.id != null && existing!.items.isEmpty) {
      try {
        final res = await _api.get(ApiConfig.pmsClosureById(existing.id));
        if (res is Map<String, dynamic>) {
          detail = ClosureRecord.fromMap(res);
        }
      } catch (_) {}
    }
    if (!mounted) return;
    final saved = await showClosureFormSheet(
      context,
      api: _api,
      existing: detail,
    );
    if (saved == true && mounted) {
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: Text(
            existing != null
                ? 'Closure updated successfully'
                : 'Closure submitted successfully',
          ),
          backgroundColor: const Color(0xFF059669),
        ),
      );
      await _loadData();
    }
  }

  Future<void> _exportCsv(List<ClosureRecord> list) async {
    if (list.isEmpty) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('No closures to export')),
      );
      return;
    }

    String csvCell(String v) => '"${v.replaceAll('"', '""')}"';
    final buf = StringBuffer()
      ..writeln(
        'Date,Employee,Project,Task Details,Hours,Total Hours,Status,Submitted Time',
      );
    for (final c in list) {
      final lateLabel = computeClosureLateStatus(c, _closures).label;
      if (c.items.isEmpty) {
        buf.writeln([
          csvCell(c.formattedClosureDate),
          csvCell(c.employeeName),
          csvCell(''),
          csvCell(c.remarks),
          csvCell('${c.totalHours}'),
          csvCell('${c.totalHours}'),
          csvCell(c.status),
          csvCell('${c.formattedSubmittedTime} ${c.formattedSubmittedDate} ($lateLabel)'),
        ].join(','));
      } else {
        for (final it in c.items) {
          buf.writeln([
            csvCell(c.formattedClosureDate),
            csvCell(c.employeeName),
            csvCell(it.projectName),
            csvCell(it.plainDescription),
            csvCell('${it.hoursSpent}'),
            csvCell('${c.totalHours}'),
            csvCell(c.status),
            csvCell('${c.formattedSubmittedTime} ${c.formattedSubmittedDate} ($lateLabel)'),
          ].join(','));
        }
      }
    }

    final msg = await exportCsvFile(
      filename: 'closures_${DateFormat('yyyyMMdd').format(_now)}.csv',
      csvContent: buf.toString(),
    );
    if (mounted) {
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(msg)));
    }
  }

  @override
  Widget build(BuildContext context) {
    final auth = context.watch<AuthProvider>();
    final isAdmin = auth.isHrOrAdmin;
    final isSuperAdmin =
        auth.userRole.toLowerCase() == 'superadmin' ||
        auth.userRole.toLowerCase() == 'super admin';

    final employeeNames = _closures
        .map((c) => c.employeeName)
        .where((n) => n.isNotEmpty)
        .toSet()
        .toList()
      ..sort();

    final dateFilterIso =
        _dateFilter != null ? DateFormat('yyyy-MM-dd').format(_dateFilter!) : null;

    final filtered = _closures.where((c) {
      if (isAdmin &&
          _employeeFilter != null &&
          c.employeeName != _employeeFilter) {
        return false;
      }
      if (_statusFilter != null &&
          c.status.toLowerCase() != _statusFilter!.toLowerCase()) {
        return false;
      }
      if (dateFilterIso != null && c.closureDateIso != dateFilterIso) {
        return false;
      }
      if (_searchTerm.trim().isNotEmpty) {
        final q = _searchTerm.trim().toLowerCase();
        final match = c.employeeName.toLowerCase().contains(q) ||
            c.status.toLowerCase().contains(q) ||
            c.formattedClosureDate.toLowerCase().contains(q) ||
            c.remarks.toLowerCase().contains(q) ||
            c.items.any((it) =>
                it.projectName.toLowerCase().contains(q) ||
                it.plainDescription.toLowerCase().contains(q));
        if (!match) return false;
      }
      return true;
    }).toList();

    final hasFilters = _employeeFilter != null ||
        _statusFilter != null ||
        _dateFilter != null ||
        _searchTerm.isNotEmpty;

    return RefreshIndicator(
      onRefresh: _loadData,
      child: ListView(
        padding: const EdgeInsets.fromLTRB(16, 12, 16, 28),
        children: [
          // Header
          Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Container(
                width: 44,
                height: 44,
                decoration: BoxDecoration(
                  color: const Color(0xFFEEF2FF),
                  borderRadius: BorderRadius.circular(12),
                  border: Border.all(color: const Color(0xFFE0E7FF)),
                ),
                child: const Icon(
                  Icons.check_box_outlined,
                  size: 24,
                  color: Color(0xFF4F46E5),
                ),
              ),
              const SizedBox(width: 12),
              const Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      'Closure Management',
                      style: TextStyle(
                        fontSize: 20,
                        fontWeight: FontWeight.w800,
                        color: AppTheme.textPrimary,
                        letterSpacing: -0.3,
                      ),
                    ),
                    SizedBox(height: 2),
                    Text(
                      'Daily work reporting and closure tracking',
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

          // Action buttons: Add Closure + Export Excel
          Row(
            children: [
              Expanded(
                child: FilledButton.icon(
                  onPressed: () => _openForm(),
                  icon: const Icon(Icons.add_rounded, size: 18),
                  label: const Text('Add Closure'),
                  style: FilledButton.styleFrom(
                    backgroundColor: const Color(0xFF334155),
                    padding: const EdgeInsets.symmetric(vertical: 12),
                    shape: RoundedRectangleBorder(
                      borderRadius: BorderRadius.circular(14),
                    ),
                    textStyle: const TextStyle(
                      fontSize: 13,
                      fontWeight: FontWeight.w700,
                    ),
                  ),
                ),
              ),
              const SizedBox(width: 8),
              OutlinedButton.icon(
                onPressed: () => _exportCsv(filtered),
                icon: const Icon(Icons.download_rounded, size: 17),
                label: const Text('Export'),
                style: OutlinedButton.styleFrom(
                  foregroundColor: AppTheme.textPrimary,
                  side: const BorderSide(color: AppTheme.borderColor),
                  backgroundColor: Colors.white,
                  padding: const EdgeInsets.symmetric(
                    horizontal: 14,
                    vertical: 12,
                  ),
                  shape: RoundedRectangleBorder(
                    borderRadius: BorderRadius.circular(14),
                  ),
                  textStyle: const TextStyle(
                    fontSize: 12.5,
                    fontWeight: FontWeight.w700,
                  ),
                ),
              ),
            ],
          ),
          const SizedBox(height: 14),

          // 2x2 Metrics Grid (visible without horizontal scroll)
          GridView.count(
            crossAxisCount: 2,
            shrinkWrap: true,
            physics: const NeverScrollableScrollPhysics(),
            mainAxisSpacing: 10,
            crossAxisSpacing: 10,
            childAspectRatio: 2.05,
            children: [
              _ClosureMetricCard(
                label: isAdmin ? "Today's Closures" : "My Today's Closures",
                count: _metrics.todaysClosures,
                icon: Icons.calendar_today_outlined,
                bg: const Color(0xFFEFF6FF),
                fg: const Color(0xFF2563EB),
              ),
              _ClosureMetricCard(
                label: isAdmin ? 'Total Closures' : 'My Total Closures',
                count: _metrics.totalClosures,
                icon: Icons.description_outlined,
                bg: const Color(0xFFF5F3FF),
                fg: const Color(0xFF7C3AED),
              ),
              _ClosureMetricCard(
                label: isAdmin ? 'Pending Review' : 'My Pending Review',
                count: _metrics.pendingReview,
                icon: Icons.schedule_rounded,
                bg: const Color(0xFFFFF7ED),
                fg: const Color(0xFFEA580C),
              ),
              _ClosureMetricCard(
                label: isAdmin ? 'Approved' : 'My Approved',
                count: _metrics.approved,
                icon: Icons.check_circle_outline_rounded,
                bg: const Color(0xFFECFDF5),
                fg: const Color(0xFF059669),
              ),
            ],
          ),
          const SizedBox(height: 14),

          // Search Box
          TextField(
            controller: _searchCtrl,
            onChanged: (v) => setState(() => _searchTerm = v),
            decoration: InputDecoration(
              hintText: 'Search Closures...',
              prefixIcon: const Icon(Icons.search_rounded, size: 20),
              suffixIcon: _searchTerm.isNotEmpty
                  ? IconButton(
                      onPressed: () {
                        _searchCtrl.clear();
                        setState(() => _searchTerm = '');
                      },
                      icon: const Icon(Icons.close_rounded, size: 18),
                    )
                  : null,
              filled: true,
              fillColor: Colors.white,
              contentPadding: const EdgeInsets.symmetric(vertical: 10),
            ),
          ),
          const SizedBox(height: 10),

          // Mobile Filter Chips
          SingleChildScrollView(
            scrollDirection: Axis.horizontal,
            child: Row(
              children: [
                if (isAdmin) ...[
                  MobileFilterChip(
                    label: _employeeFilter ?? 'All Employees',
                    icon: Icons.person_outline_rounded,
                    isActive: _employeeFilter != null,
                    onTap: () => showMobileOptionSheet<String>(
                      context: context,
                      title: 'Filter by Employee',
                      allLabel: 'All Employees',
                      selectedValue: _employeeFilter,
                      options: employeeNames
                          .map((n) => MobileOption<String?>(value: n, label: n))
                          .toList(),
                      onSelected: (v) => setState(() => _employeeFilter = v),
                    ),
                    onClear: _employeeFilter != null
                        ? () => setState(() => _employeeFilter = null)
                        : null,
                  ),
                  const SizedBox(width: 8),
                ],
                MobileFilterChip(
                  label: _statusFilter ?? 'All Statuses',
                  icon: Icons.verified_outlined,
                  isActive: _statusFilter != null,
                  onTap: () => showMobileOptionSheet<String>(
                    context: context,
                    title: 'Filter by Status',
                    allLabel: 'All Statuses',
                    selectedValue: _statusFilter,
                    options: const [
                      'Draft',
                      'Submitted',
                      'Pending',
                      'Reviewed',
                      'Approved',
                    ]
                        .map((s) => MobileOption<String?>(value: s, label: s))
                        .toList(),
                    onSelected: (v) => setState(() => _statusFilter = v),
                  ),
                  onClear: _statusFilter != null
                      ? () => setState(() => _statusFilter = null)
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
                    if (picked != null) setState(() => _dateFilter = picked);
                  },
                  onClear: _dateFilter != null
                      ? () => setState(() => _dateFilter = null)
                      : null,
                ),
                if (hasFilters) ...[
                  const SizedBox(width: 8),
                  TextButton(
                    onPressed: () {
                      _searchCtrl.clear();
                      setState(() {
                        _searchTerm = '';
                        _employeeFilter = null;
                        _statusFilter = null;
                        _dateFilter = null;
                      });
                    },
                    child: const Text(
                      'Clear All',
                      style: TextStyle(
                        fontSize: 12.5,
                        fontWeight: FontWeight.w700,
                        color: Color(0xFFE11D48),
                      ),
                    ),
                  ),
                ],
              ],
            ),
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
                    'No closures found.',
                    style: TextStyle(color: AppTheme.textSecondary),
                  ),
                ),
              ),
            )
          else
            ...filtered.map((c) {
              final lateStatus = computeClosureLateStatus(c, _closures);
              final isApproved = c.status.toLowerCase() == 'approved';
              final statusBg = isApproved
                  ? const Color(0xFFDCFCE7)
                  : const Color(0xFFFFEDD5);
              final statusFg = isApproved
                  ? const Color(0xFF15803D)
                  : const Color(0xFFEA580C);
              final lateBg = lateStatus.isInTime
                  ? const Color(0xFFDCFCE7)
                  : lateStatus.isWaived
                      ? const Color(0xFFFEF3C7)
                      : const Color(0xFFFFE4E6);
              final lateFg = lateStatus.isInTime
                  ? const Color(0xFF15803D)
                  : lateStatus.isWaived
                      ? const Color(0xFFB45309)
                      : const Color(0xFFE11D48);
              final previewProj = c.items
                  .map((it) => it.projectName)
                  .where((n) => n.isNotEmpty)
                  .toSet()
                  .join(', ');

              return Padding(
                padding: const EdgeInsets.only(bottom: 10),
                child: Material(
                  color: Colors.white,
                  borderRadius: BorderRadius.circular(18),
                  child: InkWell(
                    onTap: () => showClosureDetailSheet(
                      context,
                      record: c,
                      allClosures: _closures,
                      isAdmin: isAdmin,
                      canApprove: isAdmin,
                      canDelete: isSuperAdmin,
                      api: _api,
                      onEdit: (rec) => _openForm(existing: rec),
                      onApprove: _approveClosure,
                      onDelete: _deleteClosure,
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
                              if (isAdmin) ...[
                                CircleAvatar(
                                  radius: 17,
                                  backgroundColor: const Color(0xFFEEF2FF),
                                  child: Text(
                                    c.initials,
                                    style: const TextStyle(
                                      fontSize: 11.5,
                                      fontWeight: FontWeight.w800,
                                      color: Color(0xFF4F46E5),
                                    ),
                                  ),
                                ),
                                const SizedBox(width: 10),
                                Expanded(
                                  child: Column(
                                    crossAxisAlignment:
                                        CrossAxisAlignment.start,
                                    children: [
                                      Text(
                                        c.employeeName,
                                        maxLines: 1,
                                        overflow: TextOverflow.ellipsis,
                                        style: const TextStyle(
                                          fontSize: 15,
                                          fontWeight: FontWeight.w700,
                                          color: AppTheme.textPrimary,
                                        ),
                                      ),
                                      Text(
                                        c.formattedClosureDate,
                                        style: const TextStyle(
                                          fontSize: 11.5,
                                          color: AppTheme.textSecondary,
                                        ),
                                      ),
                                    ],
                                  ),
                                ),
                              ] else
                                Expanded(
                                  child: Text(
                                    c.formattedClosureDate,
                                    style: const TextStyle(
                                      fontSize: 15,
                                      fontWeight: FontWeight.w700,
                                      color: AppTheme.textPrimary,
                                    ),
                                  ),
                                ),
                              Container(
                                padding: const EdgeInsets.symmetric(
                                  horizontal: 8,
                                  vertical: 3,
                                ),
                                decoration: BoxDecoration(
                                  color: statusBg,
                                  borderRadius: BorderRadius.circular(8),
                                ),
                                child: Text(
                                  c.status.toUpperCase(),
                                  style: TextStyle(
                                    fontSize: 10,
                                    fontWeight: FontWeight.w800,
                                    color: statusFg,
                                  ),
                                ),
                              ),
                              const SizedBox(width: 6),
                              Container(
                                padding: const EdgeInsets.symmetric(
                                  horizontal: 8,
                                  vertical: 3,
                                ),
                                decoration: BoxDecoration(
                                  color: const Color(0xFFEEF2FF),
                                  borderRadius: BorderRadius.circular(8),
                                ),
                                child: Text(
                                  c.totalHoursLabel,
                                  style: const TextStyle(
                                    fontSize: 11,
                                    fontWeight: FontWeight.w800,
                                    color: Color(0xFF4F46E5),
                                  ),
                                ),
                              ),
                            ],
                          ),
                          const SizedBox(height: 8),
                          if (previewProj.isNotEmpty) ...[
                            Text(
                              '$previewProj (${c.items.length} ${c.items.length == 1 ? 'task' : 'tasks'})',
                              maxLines: 1,
                              overflow: TextOverflow.ellipsis,
                              style: const TextStyle(
                                fontSize: 12.5,
                                fontWeight: FontWeight.w600,
                                color: AppTheme.textPrimary,
                              ),
                            ),
                            const SizedBox(height: 4),
                          ],
                          Row(
                            children: [
                              const Icon(
                                Icons.schedule_rounded,
                                size: 13.5,
                                color: AppTheme.textSecondary,
                              ),
                              const SizedBox(width: 4),
                              Expanded(
                                child: Text(
                                  '${c.formattedSubmittedTime} • ${c.formattedSubmittedDate}',
                                  maxLines: 1,
                                  overflow: TextOverflow.ellipsis,
                                  style: const TextStyle(
                                    fontSize: 11.5,
                                    color: AppTheme.textSecondary,
                                  ),
                                ),
                              ),
                              const SizedBox(width: 8),
                              if (lateStatus.label != '—')
                                Container(
                                  padding: const EdgeInsets.symmetric(
                                    horizontal: 7,
                                    vertical: 2.5,
                                  ),
                                  decoration: BoxDecoration(
                                    color: lateBg,
                                    borderRadius: BorderRadius.circular(6),
                                  ),
                                  child: Text(
                                    lateStatus.label.toUpperCase(),
                                    style: TextStyle(
                                      fontSize: 9.5,
                                      fontWeight: FontWeight.w800,
                                      color: lateFg,
                                    ),
                                  ),
                                ),
                            ],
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

class _ClosureMetricCard extends StatelessWidget {
  final String label;
  final int count;
  final IconData icon;
  final Color bg;
  final Color fg;

  const _ClosureMetricCard({
    required this.label,
    required this.count,
    required this.icon,
    required this.bg,
    required this.fg,
  });

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: AppTheme.borderColor),
      ),
      child: Row(
        children: [
          Container(
            width: 38,
            height: 38,
            decoration: BoxDecoration(
              color: bg,
              borderRadius: BorderRadius.circular(10),
            ),
            child: Icon(icon, size: 19, color: fg),
          ),
          const SizedBox(width: 10),
          Expanded(
            child: Column(
              mainAxisAlignment: MainAxisAlignment.center,
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  '$count',
                  style: const TextStyle(
                    fontSize: 18,
                    fontWeight: FontWeight.w900,
                    color: AppTheme.textPrimary,
                    height: 1.1,
                  ),
                ),
                const SizedBox(height: 2),
                Text(
                  label,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: const TextStyle(
                    fontSize: 10.5,
                    fontWeight: FontWeight.w700,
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
}
