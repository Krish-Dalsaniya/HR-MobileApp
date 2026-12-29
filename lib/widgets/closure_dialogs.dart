import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import '../config/api_config.dart';
import '../models/attendance_models.dart';
import '../models/closure_models.dart';
import '../services/api_client.dart';
import '../theme/app_theme.dart';
import 'mobile_sheet_picker.dart';

typedef ClosureApproveCallback = Future<void> Function(ClosureRecord record);
typedef ClosureEditCallback = Future<void> Function(ClosureRecord record);
typedef ClosureDeleteCallback = Future<void> Function(ClosureRecord record);

Future<void> showClosureDetailSheet(
  BuildContext context, {
  required ClosureRecord record,
  required List<ClosureRecord> allClosures,
  required bool isAdmin,
  required bool canApprove,
  required bool canDelete,
  required ApiClient api,
  ClosureEditCallback? onEdit,
  ClosureApproveCallback? onApprove,
  ClosureDeleteCallback? onDelete,
}) {
  return showModalBottomSheet<void>(
    context: context,
    isScrollControlled: true,
    backgroundColor: Colors.transparent,
    builder: (_) => _ClosureDetailSheet(
      initialRecord: record,
      allClosures: allClosures,
      isAdmin: isAdmin,
      canApprove: canApprove,
      canDelete: canDelete,
      api: api,
      onEdit: onEdit,
      onApprove: onApprove,
      onDelete: onDelete,
    ),
  );
}

class _ClosureDetailSheet extends StatefulWidget {
  final ClosureRecord initialRecord;
  final List<ClosureRecord> allClosures;
  final bool isAdmin;
  final bool canApprove;
  final bool canDelete;
  final ApiClient api;
  final ClosureEditCallback? onEdit;
  final ClosureApproveCallback? onApprove;
  final ClosureDeleteCallback? onDelete;

  const _ClosureDetailSheet({
    required this.initialRecord,
    required this.allClosures,
    required this.isAdmin,
    required this.canApprove,
    required this.canDelete,
    required this.api,
    this.onEdit,
    this.onApprove,
    this.onDelete,
  });

  @override
  State<_ClosureDetailSheet> createState() => _ClosureDetailSheetState();
}

class _ClosureDetailSheetState extends State<_ClosureDetailSheet> {
  late ClosureRecord _record;
  bool _loadingDetail = false;
  bool _submitting = false;

  @override
  void initState() {
    super.initState();
    _record = widget.initialRecord;
    _fetchDetail();
  }

  Future<void> _fetchDetail() async {
    if (_record.id == null) return;
    setState(() => _loadingDetail = true);
    try {
      final res = await widget.api.get(ApiConfig.pmsClosureById(_record.id));
      if (!mounted) return;
      if (res is Map<String, dynamic>) {
        setState(() {
          _record = ClosureRecord.fromMap(res);
          _loadingDetail = false;
        });
      } else {
        setState(() => _loadingDetail = false);
      }
    } catch (_) {
      if (mounted) setState(() => _loadingDetail = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final lateStatus = computeClosureLateStatus(_record, widget.allClosures);
    final isApproved = _record.status.toLowerCase() == 'approved';
    final statusBg = isApproved
        ? const Color(0xFFDCFCE7)
        : const Color(0xFFFEF3C7);
    final statusFg = isApproved
        ? const Color(0xFF15803D)
        : const Color(0xFFB45309);

    return Container(
      constraints: BoxConstraints(
        maxHeight: MediaQuery.of(context).size.height * 0.9,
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
              padding: const EdgeInsets.fromLTRB(10, 8, 12, 6),
              child: Row(
                children: [
                  IconButton(
                    onPressed: () => Navigator.of(context).pop(),
                    icon: const Icon(Icons.close_rounded),
                  ),
                  const Expanded(
                    child: Text(
                      'Closure Details',
                      style: TextStyle(
                        fontSize: 18,
                        fontWeight: FontWeight.w800,
                        color: AppTheme.textPrimary,
                      ),
                    ),
                  ),
                  if (widget.onEdit != null)
                    TextButton.icon(
                      onPressed: _submitting
                          ? null
                          : () {
                              Navigator.of(context).pop();
                              widget.onEdit!(_record);
                            },
                      icon: const Icon(Icons.edit_outlined, size: 16),
                      label: const Text('Edit'),
                    ),
                ],
              ),
            ),
            const Divider(height: 1, color: AppTheme.borderColor),
            if (_loadingDetail)
              const LinearProgressIndicator(minHeight: 2),
            Flexible(
              child: SingleChildScrollView(
                padding: const EdgeInsets.all(16),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    // Summary Banner
                    Container(
                      padding: const EdgeInsets.all(14),
                      decoration: BoxDecoration(
                        color: const Color(0xFFF8FAFC),
                        borderRadius: BorderRadius.circular(16),
                        border: Border.all(color: AppTheme.borderColor),
                      ),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Row(
                            children: [
                              Container(
                                padding: const EdgeInsets.all(9),
                                decoration: BoxDecoration(
                                  color: const Color(0xFFEEF2FF),
                                  borderRadius: BorderRadius.circular(10),
                                ),
                                child: const Icon(
                                  Icons.description_outlined,
                                  color: Color(0xFF4F46E5),
                                  size: 20,
                                ),
                              ),
                              const SizedBox(width: 10),
                              Expanded(
                                child: Column(
                                  crossAxisAlignment: CrossAxisAlignment.start,
                                  children: [
                                    const Text(
                                      'Closure Summary',
                                      style: TextStyle(
                                        fontSize: 15,
                                        fontWeight: FontWeight.w800,
                                        color: AppTheme.textPrimary,
                                      ),
                                    ),
                                    Text(
                                      _record.formattedLongDate,
                                      style: const TextStyle(
                                        fontSize: 11.5,
                                        color: AppTheme.textSecondary,
                                      ),
                                    ),
                                  ],
                                ),
                              ),
                              Container(
                                padding: const EdgeInsets.symmetric(
                                  horizontal: 10,
                                  vertical: 4,
                                ),
                                decoration: BoxDecoration(
                                  color: statusBg,
                                  borderRadius: BorderRadius.circular(10),
                                ),
                                child: Text(
                                  _record.status.toUpperCase(),
                                  style: TextStyle(
                                    fontSize: 10.5,
                                    fontWeight: FontWeight.w800,
                                    color: statusFg,
                                  ),
                                ),
                              ),
                            ],
                          ),
                          const SizedBox(height: 12),
                          Row(
                            children: [
                              Expanded(
                                child: _MetaTile(
                                  label: 'TOTAL TIME',
                                  value: _record.totalHoursLabel,
                                ),
                              ),
                              const SizedBox(width: 10),
                              Expanded(
                                child: _MetaTile(
                                  label: 'SUBMITTED',
                                  value:
                                      '${_record.formattedSubmittedTime} • ${_record.formattedSubmittedDate}',
                                  badgeText: lateStatus.label,
                                  badgeBg: lateStatus.isInTime
                                      ? const Color(0xFFDCFCE7)
                                      : lateStatus.isWaived
                                          ? const Color(0xFFFEF3C7)
                                          : const Color(0xFFFFE4E6),
                                  badgeFg: lateStatus.isInTime
                                      ? const Color(0xFF15803D)
                                      : lateStatus.isWaived
                                          ? const Color(0xFFB45309)
                                          : const Color(0xFFE11D48),
                                ),
                              ),
                            ],
                          ),
                        ],
                      ),
                    ),
                    if (widget.isAdmin) ...[
                      const SizedBox(height: 12),
                      Container(
                        padding: const EdgeInsets.all(12),
                        decoration: BoxDecoration(
                          color: Colors.white,
                          borderRadius: BorderRadius.circular(14),
                          border: Border.all(color: AppTheme.borderColor),
                        ),
                        child: Row(
                          children: [
                            CircleAvatar(
                              radius: 18,
                              backgroundColor: const Color(0xFFEEF2FF),
                              child: Text(
                                _record.initials,
                                style: const TextStyle(
                                  fontSize: 12,
                                  fontWeight: FontWeight.w800,
                                  color: Color(0xFF4F46E5),
                                ),
                              ),
                            ),
                            const SizedBox(width: 10),
                            Expanded(
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Text(
                                    _record.employeeName,
                                    style: const TextStyle(
                                      fontSize: 14,
                                      fontWeight: FontWeight.w700,
                                      color: AppTheme.textPrimary,
                                    ),
                                  ),
                                  const Text(
                                    'Employee',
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
                      ),
                    ],
                    if (_record.remarks.isNotEmpty) ...[
                      const SizedBox(height: 12),
                      Container(
                        padding: const EdgeInsets.all(12),
                        decoration: BoxDecoration(
                          color: const Color(0xFFF8FAFC),
                          borderRadius: BorderRadius.circular(14),
                          border: Border.all(color: AppTheme.borderColor),
                        ),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            const Text(
                              'ADDITIONAL REMARKS',
                              style: TextStyle(
                                fontSize: 10.5,
                                fontWeight: FontWeight.w800,
                                color: AppTheme.textSecondary,
                                letterSpacing: 0.7,
                              ),
                            ),
                            const SizedBox(height: 4),
                            Text(
                              _record.remarks,
                              style: const TextStyle(
                                fontSize: 13,
                                color: AppTheme.textPrimary,
                              ),
                            ),
                          ],
                        ),
                      ),
                    ],
                    const SizedBox(height: 14),
                    Row(
                      children: [
                        const Expanded(
                          child: Text(
                            'TASK BREAKDOWN',
                            style: TextStyle(
                              fontSize: 11,
                              fontWeight: FontWeight.w800,
                              color: AppTheme.textSecondary,
                              letterSpacing: 0.8,
                            ),
                          ),
                        ),
                        Text(
                          '${_record.items.length} ${_record.items.length == 1 ? 'Project Entry' : 'Project Entries'}',
                          style: const TextStyle(
                            fontSize: 11.5,
                            fontWeight: FontWeight.w700,
                            color: AppTheme.textSecondary,
                          ),
                        ),
                      ],
                    ),
                    const SizedBox(height: 8),
                    if (_record.items.isEmpty)
                      const Padding(
                        padding: EdgeInsets.symmetric(vertical: 16),
                        child: Text(
                          'No task items recorded.',
                          style: TextStyle(color: AppTheme.textSecondary),
                        ),
                      )
                    else
                      ..._record.items.map((item) {
                        final hoursLabel = item.hoursSpent == item.hoursSpent.roundToDouble()
                            ? '${item.hoursSpent.toInt()} hrs'
                            : '${item.hoursSpent.toStringAsFixed(1)} hrs';
                        return Container(
                          margin: const EdgeInsets.only(bottom: 10),
                          padding: const EdgeInsets.all(14),
                          decoration: BoxDecoration(
                            color: Colors.white,
                            borderRadius: BorderRadius.circular(16),
                            border: Border.all(color: AppTheme.borderColor),
                          ),
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Wrap(
                                spacing: 6,
                                runSpacing: 6,
                                crossAxisAlignment: WrapCrossAlignment.center,
                                children: [
                                  if (item.projectName.isNotEmpty ||
                                      item.projectId.isNotEmpty)
                                    Container(
                                      padding: const EdgeInsets.symmetric(
                                        horizontal: 8,
                                        vertical: 4,
                                      ),
                                      decoration: BoxDecoration(
                                        color: const Color(0xFFF1F5F9),
                                        borderRadius: BorderRadius.circular(8),
                                      ),
                                      child: Text(
                                        item.projectName.isNotEmpty
                                            ? item.projectName
                                            : item.projectId,
                                        style: const TextStyle(
                                          fontSize: 11,
                                          fontWeight: FontWeight.w700,
                                          color: AppTheme.textPrimary,
                                        ),
                                      ),
                                    ),
                                  if (item.projectPhase.isNotEmpty)
                                    Container(
                                      padding: const EdgeInsets.symmetric(
                                        horizontal: 8,
                                        vertical: 4,
                                      ),
                                      decoration: BoxDecoration(
                                        color: const Color(0xFFDBEAFE),
                                        borderRadius: BorderRadius.circular(8),
                                      ),
                                      child: Text(
                                        item.projectPhase,
                                        style: const TextStyle(
                                          fontSize: 11,
                                          fontWeight: FontWeight.w700,
                                          color: Color(0xFF1D4ED8),
                                        ),
                                      ),
                                    ),
                                  Container(
                                    padding: const EdgeInsets.symmetric(
                                      horizontal: 8,
                                      vertical: 4,
                                    ),
                                    decoration: BoxDecoration(
                                      color: const Color(0xFFEEF2FF),
                                      borderRadius: BorderRadius.circular(8),
                                    ),
                                    child: Text(
                                      hoursLabel,
                                      style: const TextStyle(
                                        fontSize: 11,
                                        fontWeight: FontWeight.w800,
                                        color: Color(0xFF4F46E5),
                                      ),
                                    ),
                                  ),
                                ],
                              ),
                              if (item.taskTitle.isNotEmpty &&
                                  item.taskTitle != item.taskDescription.trim()) ...[
                                const SizedBox(height: 8),
                                Text(
                                  item.taskTitle,
                                  style: const TextStyle(
                                    fontSize: 13.5,
                                    fontWeight: FontWeight.w800,
                                    color: AppTheme.textPrimary,
                                  ),
                                ),
                              ],
                              const SizedBox(height: 8),
                              Container(
                                width: double.infinity,
                                padding: const EdgeInsets.all(11),
                                decoration: BoxDecoration(
                                  color: const Color(0xFFF8FAFC),
                                  borderRadius: BorderRadius.circular(12),
                                ),
                                child: Text(
                                  item.plainDescription.isNotEmpty
                                      ? item.plainDescription
                                      : 'No task description provided.',
                                  style: const TextStyle(
                                    fontSize: 13,
                                    height: 1.45,
                                    color: AppTheme.textPrimary,
                                  ),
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
            if ((widget.canApprove && !isApproved) || widget.canDelete) ...[
              const Divider(height: 1, color: AppTheme.borderColor),
              Padding(
                padding: const EdgeInsets.fromLTRB(16, 12, 16, 16),
                child: Row(
                  children: [
                    if (widget.canDelete && widget.onDelete != null)
                      OutlinedButton.icon(
                        onPressed: _submitting
                            ? null
                            : () async {
                                setState(() => _submitting = true);
                                try {
                                  await widget.onDelete!(_record);
                                  if (context.mounted) {
                                    Navigator.of(context).pop();
                                  }
                                } finally {
                                  if (mounted) setState(() => _submitting = false);
                                }
                              },
                        icon: const Icon(Icons.delete_outline, size: 17),
                        label: const Text('Delete'),
                        style: OutlinedButton.styleFrom(
                          foregroundColor: const Color(0xFFE11D48),
                          side: const BorderSide(color: Color(0xFFFECDD3)),
                        ),
                      ),
                    const Spacer(),
                    if (widget.canApprove && !isApproved && widget.onApprove != null)
                      FilledButton.icon(
                        onPressed: _submitting
                            ? null
                            : () async {
                                setState(() => _submitting = true);
                                try {
                                  await widget.onApprove!(_record);
                                  if (context.mounted) {
                                    Navigator.of(context).pop();
                                  }
                                } finally {
                                  if (mounted) setState(() => _submitting = false);
                                }
                              },
                        icon: const Icon(Icons.check_circle_outline, size: 18),
                        label: const Text('Approve Closure'),
                        style: FilledButton.styleFrom(
                          backgroundColor: const Color(0xFF059669),
                          padding: const EdgeInsets.symmetric(
                            horizontal: 18,
                            vertical: 12,
                          ),
                        ),
                      ),
                  ],
                ),
              ),
            ],
          ],
        ),
      ),
    );
  }
}

class _MetaTile extends StatelessWidget {
  final String label;
  final String value;
  final String? badgeText;
  final Color? badgeBg;
  final Color? badgeFg;

  const _MetaTile({
    required this.label,
    required this.value,
    this.badgeText,
    this.badgeBg,
    this.badgeFg,
  });

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.all(10),
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(12),
        border: Border.all(color: AppTheme.borderColor),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            label,
            style: const TextStyle(
              fontSize: 9.5,
              fontWeight: FontWeight.w800,
              color: AppTheme.textSecondary,
              letterSpacing: 0.6,
            ),
          ),
          const SizedBox(height: 3),
          Text(
            value,
            style: const TextStyle(
              fontSize: 12.5,
              fontWeight: FontWeight.w800,
              color: AppTheme.textPrimary,
            ),
          ),
          if (badgeText != null && badgeText!.isNotEmpty) ...[
            const SizedBox(height: 4),
            Container(
              padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 2),
              decoration: BoxDecoration(
                color: badgeBg,
                borderRadius: BorderRadius.circular(6),
              ),
              child: Text(
                badgeText!,
                style: TextStyle(
                  fontSize: 9.5,
                  fontWeight: FontWeight.w800,
                  color: badgeFg,
                ),
              ),
            ),
          ],
        ],
      ),
    );
  }
}

Future<bool?> showClosureFormSheet(
  BuildContext context, {
  required ApiClient api,
  ClosureRecord? existing,
}) {
  return showModalBottomSheet<bool>(
    context: context,
    isScrollControlled: true,
    backgroundColor: Colors.transparent,
    builder: (_) => _ClosureFormSheet(
      api: api,
      existing: existing,
    ),
  );
}

class _DraftClosureEntry {
  String projectId;
  String projectLabel;
  String phase;
  final TextEditingController descCtrl;
  final TextEditingController hoursCtrl;

  _DraftClosureEntry({
    this.projectId = '',
    this.projectLabel = '',
    this.phase = '',
    String description = '',
    String hours = '',
  })  : descCtrl = TextEditingController(text: description),
        hoursCtrl = TextEditingController(text: hours);

  void dispose() {
    descCtrl.dispose();
    hoursCtrl.dispose();
  }
}

class _ClosureFormSheet extends StatefulWidget {
  final ApiClient api;
  final ClosureRecord? existing;

  const _ClosureFormSheet({
    required this.api,
    this.existing,
  });

  @override
  State<_ClosureFormSheet> createState() => _ClosureFormSheetState();
}

class _ClosureFormSheetState extends State<_ClosureFormSheet> {
  late DateTime _closureDate;
  late String _status;
  late List<_DraftClosureEntry> _entries;
  final List<String> _phases = List<String>.from(kDefaultClosurePhases);

  List<ClosureProjectOption> _projects = [];
  bool _loadingProjects = true;
  bool _submitting = false;
  String? _formError;

  bool get _isEdit => widget.existing != null;

  @override
  void initState() {
    super.initState();
    final ex = widget.existing;
    _closureDate = ex != null
        ? (DateTime.tryParse(ex.closureDateIso) ?? DateTime.now())
        : DateTime.now();
    _status = ex?.status.isNotEmpty == true ? ex!.status : 'Submitted';

    if (ex != null && ex.items.isNotEmpty) {
      _entries = ex.items.map((it) {
        if (it.projectPhase.isNotEmpty && !_phases.contains(it.projectPhase)) {
          _phases.add(it.projectPhase);
        }
        return _DraftClosureEntry(
          projectId: it.projectId,
          projectLabel: it.projectName.isNotEmpty ? it.projectName : it.projectId,
          phase: it.projectPhase,
          description: it.plainDescription,
          hours: it.hoursSpent > 0 ? '${it.hoursSpent}' : '',
        );
      }).toList();
    } else {
      _entries = [_DraftClosureEntry()];
    }
    _fetchProjects();
  }

  @override
  void dispose() {
    for (final e in _entries) {
      e.dispose();
    }
    super.dispose();
  }

  Future<void> _fetchProjects() async {
    try {
      final res = await widget.api.get(
        ApiConfig.pmsProjects,
        queryParams: {'limit': '500'},
      );
      if (!mounted) return;
      final rows = extractMapList(res, ['data', 'projects', 'rows']);
      setState(() {
        _projects = rows.map(ClosureProjectOption.fromMap).toList();
        _loadingProjects = false;
      });
    } catch (_) {
      if (mounted) setState(() => _loadingProjects = false);
    }
  }

  double get _totalHours => _entries.fold<double>(
        0,
        (sum, e) => sum + (double.tryParse(e.hoursCtrl.text.trim()) ?? 0),
      );

  Future<void> _addCustomPhase(_DraftClosureEntry entry) async {
    final ctrl = TextEditingController();
    final added = await showDialog<String>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('Add Phase'),
        content: TextField(
          controller: ctrl,
          autofocus: true,
          decoration: const InputDecoration(
            hintText: 'Enter phase name...',
          ),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(ctx),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(ctx, ctrl.text.trim()),
            child: const Text('Add'),
          ),
        ],
      ),
    );
    ctrl.dispose();
    if (added != null && added.isNotEmpty && mounted) {
      setState(() {
        if (!_phases.contains(added)) _phases.add(added);
        entry.phase = added;
      });
    }
  }

  Future<void> _submit() async {
    for (var i = 0; i < _entries.length; i++) {
      final entry = _entries[i];
      if (entry.projectId.isEmpty && _projects.isNotEmpty) {
        setState(() {
          _formError = 'Please select a Team Office project for Task ${i + 1}.';
        });
        return;
      }
      if (entry.descCtrl.text.trim().isEmpty) {
        setState(() {
          _formError = 'Please provide a task description for Task ${i + 1}.';
        });
        return;
      }
      final hrs = double.tryParse(entry.hoursCtrl.text.trim()) ?? 0;
      if (hrs <= 0) {
        setState(() {
          _formError = 'Please enter valid hours spent for Task ${i + 1}.';
        });
        return;
      }
    }

    setState(() {
      _submitting = true;
      _formError = null;
    });

    final payload = {
      'closure_date': DateFormat('yyyy-MM-dd').format(_closureDate),
      'remarks': widget.existing?.remarks ?? '',
      'status': _status,
      'items': _entries
          .map((e) => {
                'project_id': e.projectId,
                'project_phase': e.phase.isEmpty ? null : e.phase,
                'task_description': e.descCtrl.text.trim(),
                'hours_spent': double.tryParse(e.hoursCtrl.text.trim()) ?? 0,
              })
          .toList(),
    };

    try {
      if (_isEdit && widget.existing?.id != null) {
        await widget.api.put(
          ApiConfig.pmsClosureById(widget.existing!.id),
          body: payload,
        );
      } else {
        await widget.api.post(ApiConfig.pmsClosures, body: payload);
      }
      if (mounted) Navigator.of(context).pop(true);
    } catch (e) {
      if (mounted) {
        setState(() {
          _submitting = false;
          _formError = e.toString();
        });
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final bottomInset = MediaQuery.of(context).viewInsets.bottom;
    final totalStr = _totalHours == _totalHours.roundToDouble()
        ? '${_totalHours.toInt()}'
        : _totalHours.toStringAsFixed(1);

    return Container(
      padding: EdgeInsets.only(bottom: bottomInset),
      constraints: BoxConstraints(
        maxHeight: MediaQuery.of(context).size.height * 0.92,
      ),
      decoration: const BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.vertical(top: Radius.circular(24)),
      ),
      child: SafeArea(
        top: false,
        child: SingleChildScrollView(
          padding: const EdgeInsets.fromLTRB(18, 10, 18, 22),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Center(
                child: Container(
                  width: 40,
                  height: 4,
                  decoration: BoxDecoration(
                    color: const Color(0xFFCBD5E1),
                    borderRadius: BorderRadius.circular(2),
                  ),
                ),
              ),
              const SizedBox(height: 12),
              Row(
                children: [
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          _isEdit ? 'Edit Daily Closure' : 'Daily Closure',
                          style: const TextStyle(
                            fontSize: 18,
                            fontWeight: FontWeight.w800,
                            color: AppTheme.textPrimary,
                          ),
                        ),
                        const SizedBox(height: 2),
                        Text(
                          _isEdit
                              ? 'Update tasks and hours recorded for this closure'
                              : 'Record tasks completed during the day',
                          style: const TextStyle(
                            fontSize: 12,
                            color: AppTheme.textSecondary,
                          ),
                        ),
                      ],
                    ),
                  ),
                  IconButton(
                    onPressed: () => Navigator.of(context).pop(false),
                    icon: const Icon(Icons.close_rounded),
                  ),
                ],
              ),
              const Divider(height: 1, color: AppTheme.borderColor),
              const SizedBox(height: 14),
              Row(
                children: [
                  Expanded(
                    child: InkWell(
                      onTap: () async {
                        final picked = await showDatePicker(
                          context: context,
                          initialDate: _closureDate,
                          firstDate: DateTime(2020),
                          lastDate: DateTime(2032),
                        );
                        if (picked != null) {
                          setState(() => _closureDate = picked);
                        }
                      },
                      borderRadius: BorderRadius.circular(12),
                      child: InputDecorator(
                        decoration: const InputDecoration(
                          labelText: 'Closure Date *',
                          suffixIcon: Icon(
                            Icons.calendar_today_outlined,
                            size: 17,
                          ),
                        ),
                        child: Text(
                          DateFormat('dd-MM-yyyy').format(_closureDate),
                        ),
                      ),
                    ),
                  ),
                  const SizedBox(width: 10),
                  Container(
                    padding: const EdgeInsets.symmetric(
                      horizontal: 14,
                      vertical: 13,
                    ),
                    decoration: BoxDecoration(
                      color: const Color(0xFFEEF2FF),
                      borderRadius: BorderRadius.circular(12),
                      border: Border.all(color: const Color(0xFFE0E7FF)),
                    ),
                    child: Column(
                      children: [
                        const Text(
                          'TOTAL HOURS',
                          style: TextStyle(
                            fontSize: 9.5,
                            fontWeight: FontWeight.w800,
                            color: Color(0xFF4F46E5),
                          ),
                        ),
                        Text(
                          '$totalStr hrs',
                          style: const TextStyle(
                            fontSize: 15,
                            fontWeight: FontWeight.w900,
                            color: Color(0xFF4F46E5),
                          ),
                        ),
                      ],
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 14),
              ...List.generate(_entries.length, (idx) {
                final entry = _entries[idx];
                final matchedProj = _projects
                    .where((p) => p.value == entry.projectId)
                    .firstOrNull;
                final projectDisplay = matchedProj?.label ??
                    (entry.projectLabel.isNotEmpty
                        ? entry.projectLabel
                        : (_loadingProjects
                            ? 'Loading projects...'
                            : 'Select Project...'));
                return Container(
                  margin: const EdgeInsets.only(bottom: 12),
                  padding: const EdgeInsets.all(14),
                  decoration: BoxDecoration(
                    color: const Color(0xFFF8FAFC),
                    borderRadius: BorderRadius.circular(16),
                    border: Border.all(color: AppTheme.borderColor),
                  ),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      Row(
                        children: [
                          Text(
                            'TASK ${idx + 1}',
                            style: const TextStyle(
                              fontSize: 12,
                              fontWeight: FontWeight.w800,
                              color: Color(0xFF4F46E5),
                              letterSpacing: 0.7,
                            ),
                          ),
                          const Spacer(),
                          if (_entries.length > 1)
                            IconButton(
                              onPressed: () {
                                setState(() {
                                  final removed = _entries.removeAt(idx);
                                  removed.dispose();
                                });
                              },
                              icon: const Icon(
                                Icons.close_rounded,
                                size: 18,
                                color: Color(0xFFE11D48),
                              ),
                              padding: EdgeInsets.zero,
                              constraints: const BoxConstraints(),
                            ),
                        ],
                      ),
                      const SizedBox(height: 10),
                      InkWell(
                        onTap: _projects.isEmpty
                            ? null
                            : () => showMobileOptionSheet<String>(
                                  context: context,
                                  title: 'Select Project',
                                  includeAllOption: false,
                                  selectedValue: entry.projectId,
                                  options: _projects
                                      .map((p) => MobileOption<String?>(
                                            value: p.value,
                                            label: p.label,
                                          ))
                                      .toList(),
                                  onSelected: (val) {
                                    if (val != null) {
                                      final chosen = _projects
                                          .firstWhere((p) => p.value == val);
                                      setState(() {
                                        entry.projectId = chosen.value;
                                        entry.projectLabel = chosen.label;
                                        _formError = null;
                                      });
                                    }
                                  },
                                ),
                        child: InputDecorator(
                          decoration: const InputDecoration(
                            labelText: 'Team Office Project *',
                            filled: true,
                            fillColor: Colors.white,
                            suffixIcon: Icon(Icons.keyboard_arrow_down_rounded),
                          ),
                          child: Text(
                            projectDisplay,
                            maxLines: 1,
                            overflow: TextOverflow.ellipsis,
                          ),
                        ),
                      ),
                      const SizedBox(height: 10),
                      Row(
                        children: [
                          Expanded(
                            child: InkWell(
                              onTap: () => showMobileOptionSheet<String>(
                                context: context,
                                title: 'Select Phase',
                                includeAllOption: false,
                                selectedValue: entry.phase,
                                options: _phases
                                    .map((ph) => MobileOption<String?>(
                                          value: ph,
                                          label: ph,
                                        ))
                                    .toList(),
                                onSelected: (val) {
                                  if (val != null) {
                                    setState(() => entry.phase = val);
                                  }
                                },
                              ),
                              child: InputDecorator(
                                decoration: const InputDecoration(
                                  labelText: 'Phase',
                                  filled: true,
                                  fillColor: Colors.white,
                                  suffixIcon:
                                      Icon(Icons.keyboard_arrow_down_rounded),
                                ),
                                child: Text(
                                  entry.phase.isNotEmpty
                                      ? entry.phase
                                      : 'Select phase...',
                                  maxLines: 1,
                                  overflow: TextOverflow.ellipsis,
                                ),
                              ),
                            ),
                          ),
                          const SizedBox(width: 8),
                          IconButton.outlined(
                            tooltip: 'Add Custom Phase',
                            onPressed: () => _addCustomPhase(entry),
                            icon: const Icon(Icons.add_rounded, size: 18),
                          ),
                        ],
                      ),
                      const SizedBox(height: 10),
                      TextField(
                        controller: entry.descCtrl,
                        onChanged: (_) => setState(() => _formError = null),
                        decoration: const InputDecoration(
                          labelText: 'Task Description *',
                          hintText: 'Describe work completed on this project...',
                          filled: true,
                          fillColor: Colors.white,
                        ),
                        maxLines: 3,
                      ),
                      const SizedBox(height: 10),
                      TextField(
                        controller: entry.hoursCtrl,
                        onChanged: (_) => setState(() => _formError = null),
                        keyboardType: const TextInputType.numberWithOptions(
                          decimal: true,
                        ),
                        decoration: const InputDecoration(
                          labelText: 'Hours Spent *',
                          hintText: 'e.g. 4.5',
                          filled: true,
                          fillColor: Colors.white,
                          prefixIcon: Icon(Icons.access_time, size: 18),
                        ),
                      ),
                    ],
                  ),
                );
              }),
              OutlinedButton.icon(
                onPressed: () {
                  setState(() => _entries.add(_DraftClosureEntry()));
                },
                icon: const Icon(Icons.add_rounded, size: 18),
                label: const Text('Add Task Entry'),
                style: OutlinedButton.styleFrom(
                  padding: const EdgeInsets.symmetric(vertical: 12),
                  shape: RoundedRectangleBorder(
                    borderRadius: BorderRadius.circular(12),
                  ),
                ),
              ),
              if (_formError != null) ...[
                const SizedBox(height: 10),
                Text(
                  _formError!,
                  style: TextStyle(
                    fontSize: 12,
                    fontWeight: FontWeight.w600,
                    color: Colors.red.shade700,
                  ),
                ),
              ],
              const SizedBox(height: 16),
              Row(
                children: [
                  Expanded(
                    child: OutlinedButton(
                      onPressed: _submitting
                          ? null
                          : () => Navigator.of(context).pop(false),
                      style: OutlinedButton.styleFrom(
                        padding: const EdgeInsets.symmetric(vertical: 14),
                        shape: RoundedRectangleBorder(
                          borderRadius: BorderRadius.circular(12),
                        ),
                      ),
                      child: const Text('Cancel'),
                    ),
                  ),
                  const SizedBox(width: 10),
                  Expanded(
                    flex: 2,
                    child: FilledButton(
                      onPressed: _submitting ? null : _submit,
                      style: FilledButton.styleFrom(
                        backgroundColor: const Color(0xFF334155),
                        padding: const EdgeInsets.symmetric(vertical: 14),
                      ),
                      child: _submitting
                          ? const SizedBox(
                              width: 18,
                              height: 18,
                              child: CircularProgressIndicator(
                                strokeWidth: 2,
                                color: Colors.white,
                              ),
                            )
                          : Text(_isEdit ? 'Update Closure' : 'Submit Closure'),
                    ),
                  ),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }
}
