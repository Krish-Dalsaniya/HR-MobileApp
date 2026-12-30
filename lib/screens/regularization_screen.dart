import 'dart:async';
import 'package:flutter/material.dart';
import 'package:geolocator/geolocator.dart';
import 'package:intl/intl.dart';
import 'package:provider/provider.dart';
import '../config/api_config.dart';
import '../models/attendance_models.dart';
import '../models/regularization_models.dart';
import '../providers/auth_provider.dart';
import '../services/api_client.dart';
import '../services/location_service.dart';
import '../theme/app_theme.dart';
import '../widgets/mobile_sheet_picker.dart';
import '../widgets/regularization_dialogs.dart';

enum _RegSubTab { requests, outOfOffice }

class RegularizationScreen extends StatefulWidget {
  final ApiClient? apiClient;
  final DateTime? initialDate;

  const RegularizationScreen({
    super.key,
    this.apiClient,
    this.initialDate,
  });

  @override
  State<RegularizationScreen> createState() => _RegularizationScreenState();
}

class _RegularizationScreenState extends State<RegularizationScreen> {
  late final ApiClient _api;
  late DateTime _now;
  bool _didInit = false;

  _RegSubTab _subTab = _RegSubTab.requests;

  bool _isLoading = true;
  String? _error;
  Timer? _breadcrumbTimer;
  Timer? _elapsedTicker;
  StreamSubscription<Position>? _positionSub;
  DateTime? _lastBreadcrumbSentAt;
  dynamic _busyJourneyId;

  List<RegularizationRecord> _requests = [];
  List<String> _employeeNames = [];

  String? _employeeFilter;
  RegularizationType? _typeFilter;
  String? _statusFilter;
  DateTime? _dateFilter;

  @override
  void initState() {
    super.initState();
    _api = widget.apiClient ?? ApiClient();
    _now = widget.initialDate ?? DateTime.now();
  }

  @override
  void dispose() {
    _breadcrumbTimer?.cancel();
    _elapsedTicker?.cancel();
    _positionSub?.cancel();
    super.dispose();
  }

  String _formatElapsed(String startedAtIso) {
    final started = DateTime.tryParse(startedAtIso);
    if (started == null) return '00:00:00 / 04:00:00';
    var diff = DateTime.now().difference(started);
    if (diff.isNegative) diff = Duration.zero;
    const maxDur = Duration(hours: 4);
    if (diff > maxDur) diff = maxDur;
    final hh = diff.inHours.toString().padLeft(2, '0');
    final mm = (diff.inMinutes % 60).toString().padLeft(2, '0');
    final ss = (diff.inSeconds % 60).toString().padLeft(2, '0');
    return '$hh:$mm:$ss / 04:00:00';
  }

  Future<void> _sendBreadcrumbPing(dynamic tripId, double lat, double lng) async {
    final now = DateTime.now();
    if (_lastBreadcrumbSentAt != null &&
        now.difference(_lastBreadcrumbSentAt!).inSeconds < 60) {
      return;
    }
    _lastBreadcrumbSentAt = now;
    try {
      await _api.post(
        ApiConfig.addJourneyBreadcrumb(tripId),
        body: {'lat': lat, 'lng': lng},
      );
    } catch (_) {
      // Silent retry on next ping
    }
  }

  void _syncBreadcrumbTimer(List<RegularizationRecord> list) {
    _breadcrumbTimer?.cancel();
    _elapsedTicker?.cancel();
    _positionSub?.cancel();

    if (list.any((r) => r.isInProgressJourney)) {
      _elapsedTicker = Timer.periodic(const Duration(seconds: 1), (_) {
        if (mounted) setState(() {});
      });
    }
    final currentUserEmail =
        context.read<AuthProvider>().userEmail.toLowerCase().trim();
    final activeTrips = list.where((r) {
      if (!r.isInProgressJourney) return false;
      if (r.employeeEmail.isNotEmpty && currentUserEmail.isNotEmpty) {
        return r.employeeEmail.toLowerCase().trim() == currentUserEmail;
      }
      return true;
    }).toList();

    if (activeTrips.isEmpty) return;
    final activeId = activeTrips.first.id;

    // Foreground location stream (keeps recording on Android/iOS even when locked)
    try {
      _positionSub = LocationService.getJourneyPositionStream().listen(
        (pos) => _sendBreadcrumbPing(activeId, pos.latitude, pos.longitude),
        onError: (_) {},
      );
    } catch (_) {
      // Stream unavailable in test/unsupported environments; fallback timer handles it
    }

    // Fallback periodic timer for Web / desktop
    _breadcrumbTimer = Timer.periodic(const Duration(minutes: 2), (_) async {
      try {
        final loc = await LocationService.captureCurrentLocation();
        await _sendBreadcrumbPing(activeId, loc.lat, loc.lng);
      } catch (_) {
        // Silent retry on next interval
      }
    });
  }

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    if (!_didInit) {
      _didInit = true;
      _loadRequests();
    }
  }

  Future<void> _loadRequests() async {
    setState(() {
      _isLoading = true;
      _error = null;
    });

    final isManager = context.read<AuthProvider>().isHrOrAdmin;
    try {
      final endpoint =
          isManager ? ApiConfig.regularizations : ApiConfig.myRegularizations;
      final res = await _api.get(endpoint);
      if (!mounted) return;

      final rows = extractMapList(
        res,
        ['data', 'requests', 'regularizations', 'rows'],
      );
      final parsed = rows.map(RegularizationRecord.fromMap).toList();

      setState(() {
        _requests = parsed;
        _isLoading = false;
      });
      _syncBreadcrumbTimer(parsed);

      if (_employeeNames.isEmpty) {
        _api.get(ApiConfig.employees).then((empRes) {
          final empRows = extractMapList(empRes, ['data', 'employees', 'rows']);
          final names = empRows
              .map((e) => (e['full_name'] ?? e['name'] ?? '').toString().trim())
              .where((n) => n.isNotEmpty)
              .toSet()
              .toList()
            ..sort();
          if (mounted && names.isNotEmpty) {
            setState(() => _employeeNames = names);
          }
        }).catchError((_) {});
      }
    } catch (e) {
      if (mounted) {
        setState(() {
          _error = e.toString();
          _isLoading = false;
        });
      }
    }
  }

  Future<void> _applyRequest() async {
    final isOooTab = _subTab == _RegSubTab.outOfOffice;
    final payload = await showApplyRegularizationSheet(
      context,
      initialType:
          isOooTab ? RegularizationType.outOfOffice : RegularizationType.onDuty,
      availableTypes: isOooTab
          ? const [RegularizationType.outOfOffice]
          : const [
              RegularizationType.onDuty,
              RegularizationType.waiver,
              RegularizationType.regularization,
            ],
      employeeNames: _employeeNames,
    );
    if (payload == null) return;

    try {
      await _api.post(ApiConfig.regularizations, body: payload);
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(
            content: Text('Request submitted successfully'),
            backgroundColor: Color(0xFF059669),
          ),
        );
      }
      await _loadRequests();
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

  Future<void> _updateStatus(
    RegularizationRecord record,
    String status,
    String remarks,
  ) async {
    try {
      await _api.patch(
        ApiConfig.updateRegularizationStatus(record.id),
        body: {
          'status': status,
          'rejection_reason': remarks,
        },
      );
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text('Request ${status.toLowerCase()}'),
            backgroundColor: status == 'Approved'
                ? const Color(0xFF059669)
                : const Color(0xFFE11D48),
          ),
        );
      }
      await _loadRequests();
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

  Future<void> _startJourney(RegularizationRecord record) async {
    setState(() => _busyJourneyId = record.id);
    try {
      final loc = await LocationService.captureCurrentLocation();
      await _api.post(
        ApiConfig.startJourney(record.id),
        body: {'lat': loc.lat, 'lng': loc.lng, 'address': loc.address},
      );
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(
            content: Text('Journey started! GPS location captured.'),
            backgroundColor: Color(0xFF0F766E),
          ),
        );
      }
      await _loadRequests();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text(e.toString()),
            backgroundColor: Colors.red.shade700,
          ),
        );
      }
    } finally {
      if (mounted) setState(() => _busyJourneyId = null);
    }
  }

  Future<void> _endJourney(RegularizationRecord record) async {
    setState(() => _busyJourneyId = record.id);
    try {
      final loc = await LocationService.captureCurrentLocation();
      await _api.post(
        ApiConfig.endJourney(record.id),
        body: {'lat': loc.lat, 'lng': loc.lng, 'address': loc.address},
      );
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(
            content: Text('Journey ended! Duration & distance recorded.'),
            backgroundColor: Color(0xFF059669),
          ),
        );
      }
      await _loadRequests();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text(e.toString()),
            backgroundColor: Colors.red.shade700,
          ),
        );
      }
    } finally {
      if (mounted) setState(() => _busyJourneyId = null);
    }
  }

  Future<void> _withdrawRequest(RegularizationRecord record) async {
    try {
      await _api.delete(ApiConfig.deleteRegularization(record.id));
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('Request withdrawn')),
        );
      }
      await _loadRequests();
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
    final auth = context.watch<AuthProvider>();
    final isManager = auth.isHrOrAdmin;
    final showTeam = isManager;
    final isSuperAdmin = auth.userRole.toLowerCase() == 'superadmin';

    final tabList = _requests.where((r) {
      return _subTab == _RegSubTab.outOfOffice
          ? r.isOutOfOffice
          : !r.isOutOfOffice;
    }).toList();

    final empNames = tabList
        .map((r) => r.employeeName)
        .where((n) => n.isNotEmpty)
        .toSet()
        .toList()
      ..sort();

    final filtered = tabList.where((r) {
      if (showTeam &&
          _employeeFilter != null &&
          r.employeeName != _employeeFilter) {
        return false;
      }
      if (_subTab == _RegSubTab.requests &&
          _typeFilter != null &&
          r.type != _typeFilter) {
        return false;
      }
      if (_statusFilter != null &&
          r.status.toLowerCase() != _statusFilter!.toLowerCase()) {
        return false;
      }
      if (_dateFilter != null && !r.coversDate(_dateFilter!)) {
        return false;
      }
      return true;
    }).toList();

    return RefreshIndicator(
      onRefresh: _loadRequests,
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
                  Icons.fact_check_outlined,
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
                      'Regularization & Permission',
                      style: TextStyle(
                        fontSize: 19.5,
                        fontWeight: FontWeight.w800,
                        color: AppTheme.textPrimary,
                        letterSpacing: -0.3,
                      ),
                    ),
                    SizedBox(height: 2),
                    Text(
                      'Apply and manage On Duty, Waiver, and Regularization requests',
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

          // Apply Request CTA
          SizedBox(
            width: double.infinity,
            child: FilledButton.icon(
              onPressed: _applyRequest,
              icon: const Icon(Icons.add_rounded, size: 18),
              label: const Text('Apply Request'),
              style: FilledButton.styleFrom(
                backgroundColor: const Color(0xFF334155),
                padding: const EdgeInsets.symmetric(vertical: 13),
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
          const SizedBox(height: 12),

          // Sub-tabs: Requests (On Duty / Waiver / Regularization) vs Out of Office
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
                  child: _RegToggleBtn(
                    label: showTeam ? 'Team Requests' : 'Requests',
                    icon: Icons.assignment_outlined,
                    active: _subTab == _RegSubTab.requests,
                    onTap: () => setState(() => _subTab = _RegSubTab.requests),
                  ),
                ),
                Expanded(
                  child: _RegToggleBtn(
                    label: 'Out of Office',
                    icon: Icons.directions_walk_rounded,
                    active: _subTab == _RegSubTab.outOfOffice,
                    onTap: () => setState(() {
                      _subTab = _RegSubTab.outOfOffice;
                      _typeFilter = null;
                    }),
                  ),
                ),
              ],
            ),
          ),
          const SizedBox(height: 12),

          // Mobile Filter Chips
          SingleChildScrollView(
            scrollDirection: Axis.horizontal,
            child: Row(
              children: [
                if (showTeam) ...[
                  MobileFilterChip(
                    label: _employeeFilter ?? 'All Employees',
                    icon: Icons.person_outline_rounded,
                    isActive: _employeeFilter != null,
                    onTap: () => showMobileOptionSheet<String>(
                      context: context,
                      title: 'Filter by Employee',
                      allLabel: 'All Employees',
                      selectedValue: _employeeFilter,
                      options: empNames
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
                if (_subTab == _RegSubTab.requests) ...[
                  MobileFilterChip(
                    label: _typeFilter?.apiValue ?? 'All Types',
                    icon: Icons.category_outlined,
                    isActive: _typeFilter != null,
                    onTap: () => showMobileOptionSheet<RegularizationType>(
                      context: context,
                      title: 'Filter by Type',
                      allLabel: 'All Types',
                      selectedValue: _typeFilter,
                      options: const [
                        RegularizationType.onDuty,
                        RegularizationType.waiver,
                        RegularizationType.regularization,
                      ]
                          .map(
                            (t) => MobileOption<RegularizationType?>(
                              value: t,
                              label: t.apiValue,
                            ),
                          )
                          .toList(),
                      onSelected: (v) => setState(() => _typeFilter = v),
                    ),
                    onClear: _typeFilter != null
                        ? () => setState(() => _typeFilter = null)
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
                    options: const ['Pending', 'Approved', 'Rejected']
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
                      onPressed: _loadRequests,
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
                    'No regularization or permission requests found.',
                    textAlign: TextAlign.center,
                    style: TextStyle(color: AppTheme.textSecondary),
                  ),
                ),
              ),
            )
          else
            ...filtered.map((rec) {
              final badgeText = rec.isOutOfOffice ? rec.journeyStatus : rec.status;
              final Color statusBg;
              final Color statusFg;
              if (rec.isOutOfOffice) {
                final js = rec.journeyStatus.toLowerCase();
                if (js == 'completed') {
                  statusBg = const Color(0xFFDCFCE7);
                  statusFg = const Color(0xFF15803D);
                } else if (js == 'in progress') {
                  statusBg = const Color(0xFFDBEAFE);
                  statusFg = const Color(0xFF1D4ED8);
                } else if (js == 'auto-ended') {
                  statusBg = const Color(0xFFFEF3C7);
                  statusFg = const Color(0xFFB45309);
                } else {
                  statusBg = const Color(0xFFF1F5F9);
                  statusFg = const Color(0xFF475569);
                }
              } else {
                statusBg = rec.isApproved
                    ? const Color(0xFFDCFCE7)
                    : rec.isRejected
                        ? const Color(0xFFFFE4E6)
                        : const Color(0xFFFEF3C7);
                statusFg = rec.isApproved
                    ? const Color(0xFF15803D)
                    : rec.isRejected
                        ? const Color(0xFFE11D48)
                        : const Color(0xFFB45309);
              }
              final canWithdraw =
                  isSuperAdmin || (!showTeam && rec.isPending);

              return Padding(
                padding: const EdgeInsets.only(bottom: 10),
                child: Material(
                  color: Colors.white,
                  borderRadius: BorderRadius.circular(18),
                  child: InkWell(
                    onTap: () => showRegularizationDetailSheet(
                      context,
                      record: rec,
                      isManager: showTeam,
                      canWithdraw: canWithdraw,
                      onStatusAction: _updateStatus,
                      onWithdraw: _withdrawRequest,
                      onStartJourney: _startJourney,
                      onEndJourney: _endJourney,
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
                              if (showTeam) ...[
                                CircleAvatar(
                                  radius: 17,
                                  backgroundColor: rec.type.bgColor,
                                  child: Text(
                                    rec.initials,
                                    style: TextStyle(
                                      fontSize: 11.5,
                                      fontWeight: FontWeight.w800,
                                      color: rec.type.textColor,
                                    ),
                                  ),
                                ),
                                const SizedBox(width: 10),
                                Expanded(
                                  child: Text(
                                    rec.employeeName,
                                    maxLines: 1,
                                    overflow: TextOverflow.ellipsis,
                                    style: const TextStyle(
                                      fontSize: 15,
                                      fontWeight: FontWeight.w700,
                                      color: AppTheme.textPrimary,
                                    ),
                                  ),
                                ),
                              ] else
                                Expanded(
                                  child: Text(
                                    rec.formattedDate,
                                    style: const TextStyle(
                                      fontSize: 14.5,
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
                                  color: rec.type.bgColor,
                                  borderRadius: BorderRadius.circular(8),
                                ),
                                child: Text(
                                  rec.type.apiValue.toUpperCase(),
                                  style: TextStyle(
                                    fontSize: 10,
                                    fontWeight: FontWeight.w800,
                                    color: rec.type.textColor,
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
                                  color: statusBg,
                                  borderRadius: BorderRadius.circular(10),
                                ),
                                child: Text(
                                  badgeText.toUpperCase(),
                                  style: TextStyle(
                                    fontSize: 10,
                                    fontWeight: FontWeight.w800,
                                    color: statusFg,
                                  ),
                                ),
                              ),
                            ],
                          ),
                          const SizedBox(height: 8),
                          Row(
                            children: [
                              const Icon(
                                Icons.schedule_rounded,
                                size: 14,
                                color: AppTheme.textSecondary,
                              ),
                              const SizedBox(width: 5),
                              Expanded(
                                child: Text(
                                  showTeam
                                      ? '${rec.formattedDate}  •  ${rec.timeRangeLabel}'
                                      : rec.timeRangeLabel,
                                  style: const TextStyle(
                                    fontSize: 12.5,
                                    fontWeight: FontWeight.w600,
                                    color: AppTheme.textPrimary,
                                  ),
                                ),
                              ),
                              Text(
                                rec.totalHoursLabel,
                                style: const TextStyle(
                                  fontSize: 12.5,
                                  fontWeight: FontWeight.w800,
                                  color: AppTheme.primaryColor,
                                ),
                              ),
                            ],
                          ),
                          const SizedBox(height: 6),
                          Text(
                            rec.isOutOfOffice
                                ? 'Purpose: ${rec.reason}${rec.assignedBy.isNotEmpty ? ' • By ${rec.assignedBy}' : ''}'
                                : rec.reason,
                            maxLines: 2,
                            overflow: TextOverflow.ellipsis,
                            style: const TextStyle(
                              fontSize: 12.5,
                              color: AppTheme.textSecondary,
                            ),
                          ),
                          if (rec.isOutOfOffice &&
                              (rec.startDestination.isNotEmpty ||
                                  rec.finalDestination.isNotEmpty)) ...[
                            const SizedBox(height: 6),
                            Text(
                              '${rec.startDestination.isNotEmpty ? rec.startDestination : 'Start'} → ${rec.finalDestination.isNotEmpty ? rec.finalDestination : 'Destination'}${rec.distanceKm != null ? ' • ${rec.distanceKm!.toStringAsFixed(2)} km' : ''}',
                              maxLines: 1,
                              overflow: TextOverflow.ellipsis,
                              style: const TextStyle(
                                fontSize: 12,
                                fontWeight: FontWeight.w600,
                                color: Color(0xFF0F766E),
                              ),
                            ),
                          ],
                          if (rec.isInProgressJourney) ...[
                            const SizedBox(height: 8),
                            Container(
                              padding: const EdgeInsets.symmetric(
                                horizontal: 10,
                                vertical: 6,
                              ),
                              decoration: BoxDecoration(
                                color: const Color(0xFFEFF6FF),
                                borderRadius: BorderRadius.circular(10),
                                border: Border.all(
                                    color: const Color(0xFFBFDBFE)),
                              ),
                              child: Row(
                                children: [
                                  const Icon(Icons.timer_outlined,
                                      size: 15, color: Color(0xFF1D4ED8)),
                                  const SizedBox(width: 6),
                                  Text(
                                    'Elapsed: ${_formatElapsed(rec.journeyStartedAt)}',
                                    style: const TextStyle(
                                      fontSize: 12,
                                      fontWeight: FontWeight.w800,
                                      color: Color(0xFF1D4ED8),
                                    ),
                                  ),
                                ],
                              ),
                            ),
                          ],
                          if (rec.isPlannedJourney || rec.isInProgressJourney) ...[
                            const SizedBox(height: 10),
                            SizedBox(
                              width: double.infinity,
                              child: FilledButton.icon(
                                onPressed: _busyJourneyId == rec.id
                                    ? null
                                    : () => rec.isPlannedJourney
                                        ? _startJourney(rec)
                                        : _endJourney(rec),
                                icon: Icon(
                                  rec.isPlannedJourney
                                      ? Icons.play_arrow_rounded
                                      : Icons.stop_circle_outlined,
                                  size: 18,
                                ),
                                label: Text(
                                  _busyJourneyId == rec.id
                                      ? 'Capturing GPS...'
                                      : rec.isPlannedJourney
                                          ? 'Start Journey'
                                          : 'End Journey',
                                ),
                                style: FilledButton.styleFrom(
                                  backgroundColor: rec.isPlannedJourney
                                      ? const Color(0xFF0F766E)
                                      : const Color(0xFFE11D48),
                                  padding:
                                      const EdgeInsets.symmetric(vertical: 10),
                                  shape: RoundedRectangleBorder(
                                    borderRadius: BorderRadius.circular(12),
                                  ),
                                ),
                              ),
                            ),
                          ],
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

class _RegToggleBtn extends StatelessWidget {
  final String label;
  final IconData icon;
  final bool active;
  final VoidCallback onTap;

  const _RegToggleBtn({
    required this.label,
    required this.icon,
    required this.active,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(20),
      child: AnimatedContainer(
        duration: const Duration(milliseconds: 180),
        padding: const EdgeInsets.symmetric(vertical: 8, horizontal: 8),
        decoration: BoxDecoration(
          color: active ? const Color(0xFF334155) : Colors.transparent,
          borderRadius: BorderRadius.circular(20),
        ),
        child: Row(
          mainAxisAlignment: MainAxisAlignment.center,
          children: [
            Icon(
              icon,
              size: 15,
              color: active ? Colors.white : const Color(0xFF334155),
            ),
            const SizedBox(width: 5),
            Flexible(
              child: Text(
                label,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: TextStyle(
                  fontSize: 12,
                  fontWeight: FontWeight.w700,
                  color: active ? Colors.white : const Color(0xFF334155),
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}
