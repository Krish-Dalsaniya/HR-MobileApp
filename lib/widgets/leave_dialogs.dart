import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import '../models/leave_models.dart';
import '../theme/app_theme.dart';

typedef LeaveApprovalCallback = Future<void> Function(
  LeaveRecord record,
  String newStatus,
);

typedef LeaveCancelCallback = Future<void> Function(LeaveRecord record);

Future<void> showLeaveDetailsDialog(
  BuildContext context, {
  required LeaveRecord record,
  bool canApprove = false,
  bool canCancel = false,
  LeaveApprovalCallback? onStatusAction,
  LeaveCancelCallback? onCancel,
}) {
  return showModalBottomSheet<void>(
    context: context,
    isScrollControlled: true,
    backgroundColor: Colors.transparent,
    builder: (_) => _LeaveDetailsDialog(
      record: record,
      canApprove: canApprove,
      canCancel: canCancel,
      onStatusAction: onStatusAction,
      onCancel: onCancel,
    ),
  );
}

class _LeaveDetailsDialog extends StatefulWidget {
  final LeaveRecord record;
  final bool canApprove;
  final bool canCancel;
  final LeaveApprovalCallback? onStatusAction;
  final LeaveCancelCallback? onCancel;

  const _LeaveDetailsDialog({
    required this.record,
    required this.canApprove,
    required this.canCancel,
    this.onStatusAction,
    this.onCancel,
  });

  @override
  State<_LeaveDetailsDialog> createState() => _LeaveDetailsDialogState();
}

class _LeaveDetailsDialogState extends State<_LeaveDetailsDialog> {
  bool _submitting = false;

  Future<void> _handleApproval(String newStatus) async {
    if (widget.onStatusAction == null) return;
    setState(() => _submitting = true);
    try {
      await widget.onStatusAction!(widget.record, newStatus);
      if (mounted) Navigator.of(context).pop();
    } finally {
      if (mounted) setState(() => _submitting = false);
    }
  }

  Future<void> _handleCancel() async {
    if (widget.onCancel == null) return;
    setState(() => _submitting = true);
    try {
      await widget.onCancel!(widget.record);
      if (mounted) Navigator.of(context).pop();
    } finally {
      if (mounted) setState(() => _submitting = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final r = widget.record;
    final statusStyle = leaveStatusStyle(r.status);
    final typeMeta = metaForLeaveType(r.leaveType);
    final isPending = r.status == LeaveStatus.pending;

    return Container(
      constraints: BoxConstraints(
        maxHeight: MediaQuery.of(context).size.height * 0.88,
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
            // Header
            Padding(
              padding: const EdgeInsets.fromLTRB(10, 8, 16, 6),
              child: Row(
                children: [
                  IconButton(
                    onPressed: () => Navigator.of(context).pop(),
                    icon: const Icon(
                      Icons.close_rounded,
                      color: AppTheme.textPrimary,
                    ),
                    tooltip: 'Close',
                  ),
                  const Expanded(
                    child: Text(
                      'Leave Details',
                      style: TextStyle(
                        fontSize: 18,
                        fontWeight: FontWeight.w800,
                        color: AppTheme.textPrimary,
                      ),
                    ),
                  ),
                ],
              ),
            ),
            const Divider(height: 1, color: AppTheme.borderColor),
            Flexible(
              child: SingleChildScrollView(
                padding: const EdgeInsets.fromLTRB(16, 16, 16, 16),
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    // Employee identity card
                    Container(
                      padding: const EdgeInsets.all(14),
                      decoration: BoxDecoration(
                        color: Colors.white,
                        borderRadius: BorderRadius.circular(14),
                        border: Border.all(color: AppTheme.borderColor),
                      ),
                      child: Row(
                        children: [
                          CircleAvatar(
                            radius: 25,
                            backgroundColor: const Color(0xFFDCFCE7),
                            child: Text(
                              r.initials,
                              style: const TextStyle(
                                fontSize: 16,
                                fontWeight: FontWeight.w700,
                                color: Color(0xFF047857),
                              ),
                            ),
                          ),
                          const SizedBox(width: 14),
                          Expanded(
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                Text(
                                  r.employeeName,
                                  style: const TextStyle(
                                    fontSize: 17,
                                    fontWeight: FontWeight.w700,
                                    color: AppTheme.textPrimary,
                                  ),
                                ),
                                const SizedBox(height: 4),
                                Row(
                                  children: [
                                    const Icon(
                                      Icons.badge_outlined,
                                      size: 14,
                                      color: AppTheme.textSecondary,
                                    ),
                                    const SizedBox(width: 5),
                                    Text(
                                      'Employee Code: ${r.employeeCode}',
                                      style: const TextStyle(
                                        fontSize: 12.5,
                                        color: AppTheme.textSecondary,
                                      ),
                                    ),
                                  ],
                                ),
                                if (r.department.isNotEmpty) ...[
                                  const SizedBox(height: 2),
                                  Row(
                                    children: [
                                      const Icon(
                                        Icons.layers_outlined,
                                        size: 14,
                                        color: AppTheme.textSecondary,
                                      ),
                                      const SizedBox(width: 5),
                                      Expanded(
                                        child: Text(
                                          'Department: ${r.department}',
                                          maxLines: 1,
                                          overflow: TextOverflow.ellipsis,
                                          style: const TextStyle(
                                            fontSize: 12.5,
                                            color: AppTheme.textSecondary,
                                          ),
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

                    // Leave Type & Status Banner
                    Container(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 14,
                        vertical: 11,
                      ),
                      decoration: BoxDecoration(
                        color: typeMeta.bgColor.withValues(alpha: 0.65),
                        borderRadius: BorderRadius.circular(12),
                      ),
                      child: Row(
                        children: [
                          Icon(
                            Icons.calendar_today_outlined,
                            size: 18,
                            color: typeMeta.accentColor,
                          ),
                          const SizedBox(width: 10),
                          Expanded(
                            child: Text(
                              r.leaveType,
                              style: const TextStyle(
                                fontSize: 15,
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
                              color: statusStyle.bgColor,
                              borderRadius: BorderRadius.circular(12),
                            ),
                            child: Text(
                              statusStyle.label,
                              style: TextStyle(
                                fontSize: 11,
                                fontWeight: FontWeight.w800,
                                color: statusStyle.textColor,
                                letterSpacing: 0.3,
                              ),
                            ),
                          ),
                        ],
                      ),
                    ),
                    const SizedBox(height: 12),

                    // Details list card
                    Container(
                      decoration: BoxDecoration(
                        color: Colors.white,
                        borderRadius: BorderRadius.circular(14),
                        border: Border.all(color: AppTheme.borderColor),
                      ),
                      child: Column(
                        children: [
                          _DetailRow(
                            icon: Icons.calendar_today_outlined,
                            label: 'From Date',
                            value: formatDisplayDate(r.startDateIso),
                          ),
                          const _DetailDivider(),
                          _DetailRow(
                            icon: Icons.calendar_today_outlined,
                            label: 'To Date',
                            value: formatDisplayDate(r.endDateIso),
                          ),
                          const _DetailDivider(),
                          _DetailRow(
                            icon: Icons.access_time_rounded,
                            label: 'Duration',
                            value: r.durationLabel,
                          ),
                          const _DetailDivider(),
                          Padding(
                            padding: const EdgeInsets.symmetric(
                              horizontal: 14,
                              vertical: 12,
                            ),
                            child: Row(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                const Padding(
                                  padding: EdgeInsets.only(top: 2),
                                  child: Icon(
                                    Icons.chat_bubble_outline_rounded,
                                    size: 18,
                                    color: AppTheme.textSecondary,
                                  ),
                                ),
                                const SizedBox(width: 12),
                                Expanded(
                                  child: Column(
                                    crossAxisAlignment: CrossAxisAlignment.start,
                                    children: [
                                      const Text(
                                        'Reason',
                                        style: TextStyle(
                                          fontSize: 13.5,
                                          color: AppTheme.textSecondary,
                                        ),
                                      ),
                                      const SizedBox(height: 3),
                                      Text(
                                        r.reason,
                                        style: const TextStyle(
                                          fontSize: 14,
                                          fontWeight: FontWeight.w500,
                                          color: AppTheme.textPrimary,
                                        ),
                                      ),
                                    ],
                                  ),
                                ),
                              ],
                            ),
                          ),
                          const _DetailDivider(),
                          _DetailRow(
                            icon: Icons.calendar_today_outlined,
                            label: 'Submitted On',
                            value: formatDisplayDate(r.submittedIso),
                          ),
                        ],
                      ),
                    ),

                    if (isPending &&
                        ((widget.canApprove && widget.onStatusAction != null) ||
                            (widget.canCancel && widget.onCancel != null))) ...[
                      const SizedBox(height: 14),
                      if (widget.canApprove && widget.onStatusAction != null)
                        Row(
                          children: [
                            Expanded(
                              child: OutlinedButton.icon(
                                onPressed: _submitting
                                    ? null
                                    : () => _handleApproval('Rejected'),
                                icon: const Icon(Icons.close_rounded, size: 18),
                                label: const Text('Reject'),
                                style: OutlinedButton.styleFrom(
                                  foregroundColor: const Color(0xFFE11D48),
                                  side: const BorderSide(
                                    color: Color(0xFFFDA4AF),
                                  ),
                                  padding: const EdgeInsets.symmetric(
                                    vertical: 12,
                                  ),
                                  shape: RoundedRectangleBorder(
                                    borderRadius: BorderRadius.circular(12),
                                  ),
                                ),
                              ),
                            ),
                            const SizedBox(width: 10),
                            Expanded(
                              child: FilledButton.icon(
                                onPressed: _submitting
                                    ? null
                                    : () => _handleApproval('Approved'),
                                icon: const Icon(Icons.check_rounded, size: 18),
                                label: const Text('Approve'),
                                style: FilledButton.styleFrom(
                                  backgroundColor: const Color(0xFF059669),
                                  padding: const EdgeInsets.symmetric(
                                    vertical: 12,
                                  ),
                                  shape: RoundedRectangleBorder(
                                    borderRadius: BorderRadius.circular(12),
                                  ),
                                ),
                              ),
                            ),
                          ],
                        )
                      else if (widget.canCancel && widget.onCancel != null)
                        SizedBox(
                          width: double.infinity,
                          child: OutlinedButton(
                            onPressed: _submitting ? null : _handleCancel,
                            style: OutlinedButton.styleFrom(
                              foregroundColor: const Color(0xFFE11D48),
                              side: const BorderSide(color: Color(0xFFFDA4AF)),
                              padding: const EdgeInsets.symmetric(vertical: 12),
                              shape: RoundedRectangleBorder(
                                borderRadius: BorderRadius.circular(12),
                              ),
                            ),
                            child: const Text('Cancel Request'),
                          ),
                        ),
                    ],
                  ],
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _DetailDivider extends StatelessWidget {
  const _DetailDivider();

  @override
  Widget build(BuildContext context) {
    return const Divider(
      height: 1,
      indent: 14,
      endIndent: 14,
      color: Color(0xFFF1F5F9),
    );
  }
}

class _DetailRow extends StatelessWidget {
  final IconData icon;
  final String label;
  final String value;

  const _DetailRow({
    required this.icon,
    required this.label,
    required this.value,
  });

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 13),
      child: Row(
        children: [
          Icon(icon, size: 18, color: AppTheme.textSecondary),
          const SizedBox(width: 12),
          Expanded(
            child: Text(
              label,
              style: const TextStyle(
                fontSize: 13.5,
                color: AppTheme.textSecondary,
              ),
            ),
          ),
          Text(
            value,
            style: const TextStyle(
              fontSize: 14,
              fontWeight: FontWeight.w700,
              color: AppTheme.textPrimary,
            ),
          ),
        ],
      ),
    );
  }
}

Future<void> showLeavesOnDateSheet(
  BuildContext context, {
  required DateTime date,
  required List<LeaveRecord> records,
  required bool canApprove,
  LeaveApprovalCallback? onStatusAction,
}) {
  final formattedTitle = DateFormat('d MMM yyyy').format(date);

  return showModalBottomSheet<void>(
    context: context,
    isScrollControlled: true,
    backgroundColor: Colors.transparent,
    builder: (ctx) {
      return Container(
        constraints: BoxConstraints(
          maxHeight: MediaQuery.of(ctx).size.height * 0.72,
        ),
        decoration: const BoxDecoration(
          color: Colors.white,
          borderRadius: BorderRadius.vertical(top: Radius.circular(22)),
        ),
        child: SafeArea(
          top: false,
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Padding(
                padding: const EdgeInsets.fromLTRB(10, 14, 16, 10),
                child: Row(
                  children: [
                    IconButton(
                      onPressed: () => Navigator.of(ctx).pop(),
                      icon: const Icon(
                        Icons.close_rounded,
                        color: AppTheme.textPrimary,
                      ),
                    ),
                    Expanded(
                      child: Text(
                        'Leaves on $formattedTitle',
                        style: const TextStyle(
                          fontSize: 18,
                          fontWeight: FontWeight.w800,
                          color: AppTheme.textPrimary,
                        ),
                      ),
                    ),
                  ],
                ),
              ),
              const Divider(height: 1, color: AppTheme.borderColor),
              if (records.isEmpty)
                const Padding(
                  padding: EdgeInsets.all(32),
                  child: Text(
                    'No leaves or waivers scheduled on this date.',
                    style: TextStyle(color: AppTheme.textSecondary),
                  ),
                )
              else
                Flexible(
                  child: ListView.separated(
                    shrinkWrap: true,
                    padding: const EdgeInsets.all(16),
                    itemCount: records.length,
                    separatorBuilder: (_, _) => const SizedBox(height: 10),
                    itemBuilder: (_, index) {
                      final rec = records[index];
                      final typeMeta = metaForLeaveType(rec.leaveType);
                      final pillBg = rec.isWaiver &&
                              rec.leaveType.toLowerCase().contains('lop')
                          ? const Color(0xFFFEF3C7)
                          : typeMeta.bgColor;
                      final pillFg = rec.isWaiver &&
                              rec.leaveType.toLowerCase().contains('lop')
                          ? const Color(0xFFB45309)
                          : typeMeta.accentColor;
                      final pillLabel = rec.isWaiver &&
                              rec.leaveType.toLowerCase().contains('lop')
                          ? 'LOP (WAIVER)'
                          : typeMeta.displayName.toUpperCase();

                      return InkWell(
                        onTap: () {
                          Navigator.of(ctx).pop();
                          showLeaveDetailsDialog(
                            context,
                            record: rec,
                            canApprove: canApprove,
                            onStatusAction: onStatusAction,
                          );
                        },
                        borderRadius: BorderRadius.circular(14),
                        child: Container(
                          padding: const EdgeInsets.symmetric(
                            horizontal: 14,
                            vertical: 12,
                          ),
                          decoration: BoxDecoration(
                            color: Colors.white,
                            borderRadius: BorderRadius.circular(14),
                            border: Border.all(color: AppTheme.borderColor),
                          ),
                          child: Row(
                            children: [
                              CircleAvatar(
                                radius: 20,
                                backgroundColor: const Color(0xFFDCFCE7),
                                child: Text(
                                  rec.initials,
                                  style: const TextStyle(
                                    fontSize: 13,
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
                                      rec.employeeName,
                                      maxLines: 1,
                                      overflow: TextOverflow.ellipsis,
                                      style: const TextStyle(
                                        fontSize: 14.5,
                                        fontWeight: FontWeight.w700,
                                        color: AppTheme.textPrimary,
                                      ),
                                    ),
                                    if (rec.department.isNotEmpty)
                                      Text(
                                        'Dept: ${rec.department}',
                                        maxLines: 1,
                                        overflow: TextOverflow.ellipsis,
                                        style: const TextStyle(
                                          fontSize: 12,
                                          color: AppTheme.textSecondary,
                                        ),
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
                                  color: pillBg,
                                  borderRadius: BorderRadius.circular(12),
                                ),
                                child: Text(
                                  pillLabel,
                                  style: TextStyle(
                                    fontSize: 10.5,
                                    fontWeight: FontWeight.w800,
                                    color: pillFg,
                                  ),
                                ),
                              ),
                              const SizedBox(width: 4),
                              const Icon(
                                Icons.chevron_right_rounded,
                                size: 20,
                                color: AppTheme.textSecondary,
                              ),
                            ],
                          ),
                        ),
                      );
                    },
                  ),
                ),
            ],
          ),
        ),
      );
    },
  );
}

Future<Map<String, dynamic>?> showApplyLeaveDialog(
  BuildContext context, {
  Map<String, (int available, int granted)>? balancesByType,
}) async {
  final reasonCtrl = TextEditingController();
  final attachmentCtrl = TextEditingController();
  String leaveType = 'Paid Leave';
  DateTime startDate = DateTime.now();
  DateTime endDate = DateTime.now();
  String startSession = 'Full Day';
  String endSession = 'Full Day';
  DateTime? compForDate;
  TimeOfDay startTime = const TimeOfDay(hour: 9, minute: 0);
  TimeOfDay endTime = const TimeOfDay(hour: 18, minute: 0);
  String? validationError;

  String fmtTime(TimeOfDay t) =>
      '${t.hour.toString().padLeft(2, '0')}:${t.minute.toString().padLeft(2, '0')}';

  final submitted = await showModalBottomSheet<bool>(
    context: context,
    isScrollControlled: true,
    backgroundColor: Colors.transparent,
    builder: (ctx) => StatefulBuilder(
      builder: (ctx, setDialogState) {
        final bottomInset = MediaQuery.of(ctx).viewInsets.bottom;
        final bal = balancesByType?[leaveType];
        final isSick = leaveType == 'Sick Leave';
        final isComp = leaveType == 'Compensatory Leave';
        final isWaiver = leaveType == 'Waiver';

        return Container(
          padding: EdgeInsets.only(bottom: bottomInset),
          decoration: const BoxDecoration(
            color: Colors.white,
            borderRadius: BorderRadius.vertical(top: Radius.circular(24)),
          ),
          child: SafeArea(
            top: false,
            child: SingleChildScrollView(
              padding: const EdgeInsets.fromLTRB(18, 10, 18, 20),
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
                      const Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text(
                              'APPLY FOR LEAVE',
                              style: TextStyle(
                                fontSize: 17,
                                fontWeight: FontWeight.w800,
                                color: AppTheme.textPrimary,
                              ),
                            ),
                            SizedBox(height: 2),
                            Text(
                              'Add one or multiple leave requests below',
                              style: TextStyle(
                                fontSize: 12,
                                color: AppTheme.textSecondary,
                              ),
                            ),
                          ],
                        ),
                      ),
                      IconButton(
                        onPressed: () => Navigator.pop(ctx, false),
                        icon: const Icon(Icons.close_rounded),
                      ),
                    ],
                  ),
                  const Divider(height: 1, color: AppTheme.borderColor),
                  const SizedBox(height: 14),
                  DropdownButtonFormField<String>(
                    initialValue: leaveType,
                    isExpanded: true,
                    decoration: const InputDecoration(labelText: 'LEAVE TYPE'),
                    items: const [
                      DropdownMenuItem(
                        value: 'Paid Leave',
                        child: Text('Paid Leave'),
                      ),
                      DropdownMenuItem(
                        value: 'Sick Leave',
                        child: Text('Sick Leave'),
                      ),
                      DropdownMenuItem(
                        value: 'Emergency Leave',
                        child: Text('Emergency Leave'),
                      ),
                      DropdownMenuItem(
                        value: 'Compensatory Leave',
                        child: Text('Compensatory Leave'),
                      ),
                      DropdownMenuItem(
                        value: 'LOP (Loss Of Pay)',
                        child: Text('LOP (Loss Of Pay)'),
                      ),
                      DropdownMenuItem(
                        value: 'Waiver',
                        child: Text('Waiver'),
                      ),
                    ],
                    onChanged: (v) {
                      if (v != null) {
                        setDialogState(() {
                          leaveType = v;
                          validationError = null;
                          if (leaveType == 'Waiver') {
                            endDate = startDate;
                          }
                        });
                      }
                    },
                  ),
                  if (bal != null) ...[
                    const SizedBox(height: 6),
                    Row(
                      mainAxisAlignment: MainAxisAlignment.spaceBetween,
                      children: [
                        const Text(
                          'Available Balance:',
                          style: TextStyle(
                            fontSize: 12,
                            color: AppTheme.textSecondary,
                          ),
                        ),
                        Text(
                          '${bal.$1} / ${bal.$2} days',
                          style: const TextStyle(
                            fontSize: 12.5,
                            fontWeight: FontWeight.w700,
                            color: Color(0xFF059669),
                          ),
                        ),
                      ],
                    ),
                  ],
                  const SizedBox(height: 12),
                  Row(
                    children: [
                      Expanded(
                        child: InkWell(
                          onTap: () async {
                            final picked = await showDatePicker(
                              context: ctx,
                              initialDate: startDate,
                              firstDate: DateTime(2024),
                              lastDate: DateTime(2032),
                            );
                            if (picked != null) {
                              setDialogState(() {
                                startDate = picked;
                                if (isWaiver || endDate.isBefore(startDate)) {
                                  endDate = startDate;
                                }
                              });
                            }
                          },
                          borderRadius: BorderRadius.circular(12),
                          child: InputDecorator(
                            decoration: const InputDecoration(
                              labelText: 'START DATE',
                              suffixIcon: Icon(
                                Icons.calendar_today_outlined,
                                size: 17,
                              ),
                            ),
                            child: Text(
                              DateFormat('dd-MM-yyyy').format(startDate),
                              style: const TextStyle(fontSize: 13.5),
                            ),
                          ),
                        ),
                      ),
                      const SizedBox(width: 10),
                      Expanded(
                        child: InkWell(
                          onTap: isWaiver
                              ? null
                              : () async {
                                  final picked = await showDatePicker(
                                    context: ctx,
                                    initialDate: endDate,
                                    firstDate: startDate,
                                    lastDate: DateTime(2032),
                                  );
                                  if (picked != null) {
                                    setDialogState(() => endDate = picked);
                                  }
                                },
                          borderRadius: BorderRadius.circular(12),
                          child: InputDecorator(
                            decoration: const InputDecoration(
                              labelText: 'END DATE',
                              suffixIcon: Icon(
                                Icons.calendar_today_outlined,
                                size: 17,
                              ),
                            ),
                            child: Text(
                              DateFormat('dd-MM-yyyy').format(endDate),
                              style: const TextStyle(fontSize: 13.5),
                            ),
                          ),
                        ),
                      ),
                    ],
                  ),
                  if (!isWaiver) ...[
                    const SizedBox(height: 10),
                    Row(
                      children: [
                        Expanded(
                          child: DropdownButtonFormField<String>(
                            initialValue: startSession,
                            isExpanded: true,
                            decoration: const InputDecoration(
                              contentPadding: EdgeInsets.symmetric(
                                horizontal: 12,
                                vertical: 10,
                              ),
                            ),
                            items: const [
                              DropdownMenuItem(
                                value: 'Full Day',
                                child: Text('Full Day'),
                              ),
                              DropdownMenuItem(
                                value: 'Session 1',
                                child: Text('Session 1'),
                              ),
                              DropdownMenuItem(
                                value: 'Session 2',
                                child: Text('Session 2'),
                              ),
                            ],
                            onChanged: (v) {
                              if (v != null) {
                                setDialogState(() => startSession = v);
                              }
                            },
                          ),
                        ),
                        const SizedBox(width: 10),
                        Expanded(
                          child: DropdownButtonFormField<String>(
                            initialValue: endSession,
                            isExpanded: true,
                            decoration: const InputDecoration(
                              contentPadding: EdgeInsets.symmetric(
                                horizontal: 12,
                                vertical: 10,
                              ),
                            ),
                            items: const [
                              DropdownMenuItem(
                                value: 'Full Day',
                                child: Text('Full Day'),
                              ),
                              DropdownMenuItem(
                                value: 'Session 1',
                                child: Text('Session 1'),
                              ),
                              DropdownMenuItem(
                                value: 'Session 2',
                                child: Text('Session 2'),
                              ),
                            ],
                            onChanged: (v) {
                              if (v != null) setDialogState(() => endSession = v);
                            },
                          ),
                        ),
                      ],
                    ),
                  ],
                  if (isComp) ...[
                    const SizedBox(height: 12),
                    InkWell(
                      onTap: () async {
                        final picked = await showDatePicker(
                          context: ctx,
                          initialDate: compForDate ?? startDate,
                          firstDate: DateTime(2024),
                          lastDate: DateTime(2032),
                        );
                        if (picked != null) {
                          setDialogState(() => compForDate = picked);
                        }
                      },
                      borderRadius: BorderRadius.circular(12),
                      child: InputDecorator(
                        decoration: const InputDecoration(
                          labelText: 'WORKED ON DATE (COMP-OFF)',
                          suffixIcon: Icon(Icons.calendar_today_outlined, size: 17),
                        ),
                        child: Text(
                          compForDate != null
                              ? DateFormat('dd-MM-yyyy').format(compForDate!)
                              : 'Select worked date',
                          style: const TextStyle(fontSize: 13.5),
                        ),
                      ),
                    ),
                  ],
                  if (isComp || isWaiver) ...[
                    const SizedBox(height: 10),
                    Row(
                      children: [
                        Expanded(
                          child: InkWell(
                            onTap: () async {
                              final picked = await showTimePicker(
                                context: ctx,
                                initialTime: startTime,
                              );
                              if (picked != null) {
                                setDialogState(() => startTime = picked);
                              }
                            },
                            child: InputDecorator(
                              decoration: const InputDecoration(
                                labelText: 'START TIME *',
                                suffixIcon: Icon(Icons.access_time, size: 17),
                              ),
                              child: Text(fmtTime(startTime)),
                            ),
                          ),
                        ),
                        const SizedBox(width: 10),
                        Expanded(
                          child: InkWell(
                            onTap: () async {
                              final picked = await showTimePicker(
                                context: ctx,
                                initialTime: endTime,
                              );
                              if (picked != null) {
                                setDialogState(() => endTime = picked);
                              }
                            },
                            child: InputDecorator(
                              decoration: const InputDecoration(
                                labelText: 'END TIME *',
                                suffixIcon: Icon(Icons.access_time, size: 17),
                              ),
                              child: Text(fmtTime(endTime)),
                            ),
                          ),
                        ),
                      ],
                    ),
                  ],
                  if (isSick) ...[
                    const SizedBox(height: 12),
                    TextField(
                      controller: attachmentCtrl,
                      onChanged: (_) {
                        if (validationError != null) {
                          setDialogState(() => validationError = null);
                        }
                      },
                      decoration: const InputDecoration(
                        labelText: 'MEDICAL CERTIFICATE / ATTACHMENT URL *',
                        hintText: 'Required for Sick Leave (URL or doc ref)',
                        prefixIcon: Icon(Icons.attach_file_rounded, size: 18),
                      ),
                    ),
                  ],
                  const SizedBox(height: 12),
                  TextField(
                    controller: reasonCtrl,
                    onChanged: (_) {
                      if (validationError != null) {
                        setDialogState(() => validationError = null);
                      }
                    },
                    decoration: const InputDecoration(
                      labelText: 'REASON *',
                      hintText: 'Brief reason for your leave...',
                    ),
                    maxLines: 3,
                  ),
                  if (validationError != null) ...[
                    const SizedBox(height: 8),
                    Text(
                      validationError!,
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
                          onPressed: () => Navigator.pop(ctx, false),
                          style: OutlinedButton.styleFrom(
                            padding: const EdgeInsets.symmetric(vertical: 14),
                            shape: RoundedRectangleBorder(
                              borderRadius: BorderRadius.circular(12),
                            ),
                          ),
                          child: const Text('CANCEL'),
                        ),
                      ),
                      const SizedBox(width: 10),
                      Expanded(
                        flex: 2,
                        child: FilledButton(
                          onPressed: () {
                            if (isSick && attachmentCtrl.text.trim().isEmpty) {
                              setDialogState(() {
                                validationError =
                                    'Medical certificate / attachment is required for Sick Leave.';
                              });
                              return;
                            }
                            if (reasonCtrl.text.trim().isEmpty) {
                              setDialogState(() {
                                validationError = 'Please enter a reason for your leave.';
                              });
                              return;
                            }
                            Navigator.pop(ctx, true);
                          },
                          style: FilledButton.styleFrom(
                            backgroundColor: const Color(0xFF334155),
                            padding: const EdgeInsets.symmetric(vertical: 14),
                          ),
                          child: const Text('SUBMIT REQUEST'),
                        ),
                      ),
                    ],
                  ),
                ],
              ),
            ),
          ),
        );
      },
    ),
  );

  final reason = reasonCtrl.text.trim();
  final attachment = attachmentCtrl.text.trim();
  reasonCtrl.dispose();
  attachmentCtrl.dispose();

  if (submitted == true) {
    return {
      'leaveType': leaveType,
      'startDate': DateFormat('yyyy-MM-dd').format(startDate),
      'endDate': DateFormat('yyyy-MM-dd').format(endDate),
      'startSession': leaveType == 'Waiver' ? 'Full Day' : startSession,
      'endSession': leaveType == 'Waiver' ? 'Full Day' : endSession,
      'reason': reason,
      if (attachment.isNotEmpty) 'attachmentUrl': attachment,
      if (leaveType == 'Waiver') ...{
        'startTime': '${fmtTime(startTime)}:00',
        'endTime': '${fmtTime(endTime)}:00',
      },
      if (leaveType == 'Compensatory Leave') ...{
        if (compForDate != null)
          'compensatoryForDate': DateFormat('yyyy-MM-dd').format(compForDate!),
        'compensatoryStartTime': '${fmtTime(startTime)}:00',
        'compensatoryEndTime': '${fmtTime(endTime)}:00',
      },
    };
  }
  return null;
}
