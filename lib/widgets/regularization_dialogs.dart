import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import '../models/regularization_models.dart';
import '../services/location_service.dart';
import '../theme/app_theme.dart';
import 'journey_map_sheet.dart';
import 'mobile_sheet_picker.dart';

typedef RegularizationStatusCallback = Future<void> Function(
  RegularizationRecord record,
  String status,
  String remarks,
);

typedef RegularizationDeleteCallback = Future<void> Function(
  RegularizationRecord record,
);

typedef RegularizationJourneyCallback = Future<void> Function(
  RegularizationRecord record,
);

Future<void> showRegularizationDetailSheet(
  BuildContext context, {
  required RegularizationRecord record,
  required bool isManager,
  required bool canWithdraw,
  RegularizationStatusCallback? onStatusAction,
  RegularizationDeleteCallback? onWithdraw,
  RegularizationJourneyCallback? onStartJourney,
  RegularizationJourneyCallback? onEndJourney,
}) {
  return showModalBottomSheet<void>(
    context: context,
    isScrollControlled: true,
    backgroundColor: Colors.transparent,
    builder: (_) => _RegularizationDetailSheet(
      record: record,
      isManager: isManager,
      canWithdraw: canWithdraw,
      onStatusAction: onStatusAction,
      onWithdraw: onWithdraw,
      onStartJourney: onStartJourney,
      onEndJourney: onEndJourney,
    ),
  );
}

class _RegularizationDetailSheet extends StatefulWidget {
  final RegularizationRecord record;
  final bool isManager;
  final bool canWithdraw;
  final RegularizationStatusCallback? onStatusAction;
  final RegularizationDeleteCallback? onWithdraw;
  final RegularizationJourneyCallback? onStartJourney;
  final RegularizationJourneyCallback? onEndJourney;

  const _RegularizationDetailSheet({
    required this.record,
    required this.isManager,
    required this.canWithdraw,
    this.onStatusAction,
    this.onWithdraw,
    this.onStartJourney,
    this.onEndJourney,
  });

  @override
  State<_RegularizationDetailSheet> createState() =>
      _RegularizationDetailSheetState();
}

class _RegularizationDetailSheetState
    extends State<_RegularizationDetailSheet> {
  final _remarksCtrl = TextEditingController();
  bool _submitting = false;

  @override
  void dispose() {
    _remarksCtrl.dispose();
    super.dispose();
  }

  Future<void> _submitAction(String status) async {
    if (widget.onStatusAction == null) return;
    setState(() => _submitting = true);
    try {
      await widget.onStatusAction!(
        widget.record,
        status,
        _remarksCtrl.text.trim(),
      );
      if (mounted) Navigator.of(context).pop();
    } finally {
      if (mounted) setState(() => _submitting = false);
    }
  }

  Future<void> _submitWithdraw() async {
    if (widget.onWithdraw == null) return;
    setState(() => _submitting = true);
    try {
      await widget.onWithdraw!(widget.record);
      if (mounted) Navigator.of(context).pop();
    } finally {
      if (mounted) setState(() => _submitting = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final r = widget.record;
    final badgeText = r.isOutOfOffice ? r.journeyStatus : r.status;
    final Color statusBg;
    final Color statusFg;
    if (r.isOutOfOffice) {
      final js = r.journeyStatus.toLowerCase();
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
      statusBg = r.isApproved
          ? const Color(0xFFDCFCE7)
          : r.isRejected
              ? const Color(0xFFFFE4E6)
              : const Color(0xFFFEF3C7);
      statusFg = r.isApproved
          ? const Color(0xFF15803D)
          : r.isRejected
              ? const Color(0xFFE11D48)
              : const Color(0xFFB45309);
    }

    final showApprovalControls =
        widget.isManager && r.isPending && !r.isOutOfOffice;
    final bottomInset = MediaQuery.of(context).viewInsets.bottom;

    return Container(
      padding: EdgeInsets.only(bottom: bottomInset),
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
            Padding(
              padding: const EdgeInsets.fromLTRB(10, 8, 16, 6),
              child: Row(
                children: [
                  IconButton(
                    onPressed: () => Navigator.of(context).pop(),
                    icon: const Icon(Icons.close_rounded),
                  ),
                  const Expanded(
                    child: Text(
                      'Request Details',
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
                padding: const EdgeInsets.all(16),
                child: Column(
                  children: [
                    // Employee Header Card
                    Container(
                      padding: const EdgeInsets.all(14),
                      decoration: BoxDecoration(
                        color: const Color(0xFFF8FAFC),
                        borderRadius: BorderRadius.circular(16),
                        border: Border.all(color: AppTheme.borderColor),
                      ),
                      child: Row(
                        children: [
                          CircleAvatar(
                            radius: 22,
                            backgroundColor: r.type.bgColor,
                            child: Text(
                              r.initials,
                              style: TextStyle(
                                fontSize: 14,
                                fontWeight: FontWeight.w800,
                                color: r.type.textColor,
                              ),
                            ),
                          ),
                          const SizedBox(width: 12),
                          Expanded(
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                Text(
                                  r.employeeName,
                                  style: const TextStyle(
                                    fontSize: 16,
                                    fontWeight: FontWeight.w700,
                                    color: AppTheme.textPrimary,
                                  ),
                                ),
                                if (r.employeeEmail.isNotEmpty)
                                  Text(
                                    r.employeeEmail,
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
                    ),
                    const SizedBox(height: 12),

                    // Type & Status Banner
                    Container(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 14,
                        vertical: 11,
                      ),
                      decoration: BoxDecoration(
                        color: r.type.bgColor.withValues(alpha: 0.45),
                        borderRadius: BorderRadius.circular(14),
                      ),
                      child: Row(
                        children: [
                          Container(
                            padding: const EdgeInsets.symmetric(
                              horizontal: 9,
                              vertical: 4,
                            ),
                            decoration: BoxDecoration(
                              color: r.type.bgColor,
                              borderRadius: BorderRadius.circular(8),
                            ),
                            child: Text(
                              r.type.apiValue.toUpperCase(),
                              style: TextStyle(
                                fontSize: 11,
                                fontWeight: FontWeight.w800,
                                color: r.type.textColor,
                              ),
                            ),
                          ),
                          const Spacer(),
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
                              badgeText.toUpperCase(),
                              style: TextStyle(
                                fontSize: 11,
                                fontWeight: FontWeight.w800,
                                color: statusFg,
                              ),
                            ),
                          ),
                        ],
                      ),
                    ),
                    const SizedBox(height: 12),

                    // Details Card (type-specific labels & fields)
                    Container(
                      decoration: BoxDecoration(
                        color: Colors.white,
                        borderRadius: BorderRadius.circular(16),
                        border: Border.all(color: AppTheme.borderColor),
                      ),
                      child: Column(
                        children: [
                          if (r.isOnDuty &&
                              r.endDateIso != null &&
                              r.endDateIso!.isNotEmpty &&
                              r.endDateIso != r.requestDateIso) ...[
                            _InfoRow(
                              label: 'From Date',
                              value: _fmtDisplayDate(r.requestDateIso),
                            ),
                            const _RowDivider(),
                            _InfoRow(
                              label: 'To Date',
                              value: _fmtDisplayDate(r.endDateIso!),
                            ),
                          ] else
                            _InfoRow(
                              label: 'Date',
                              value: _fmtDisplayDate(r.requestDateIso),
                            ),
                          const _RowDivider(),
                          _InfoRow(
                            label: r.isOnDuty ? 'From - To Time' : 'Time',
                            value: r.timeRangeLabel,
                          ),
                          const _RowDivider(),
                          _InfoRow(
                            label: 'No. of Hours',
                            value: r.totalHoursLabel,
                          ),
                          if (r.isOutOfOffice) ...[
                            const _RowDivider(),
                            _InfoRow(
                              label: 'Journey Status',
                              value: r.journeyStatus,
                              valueColor: r.isInProgressJourney
                                  ? const Color(0xFF1D4ED8)
                                  : r.journeyStatus == 'Auto-Ended'
                                      ? const Color(0xFFB45309)
                                      : const Color(0xFF0F766E),
                            ),
                            if (r.startDestination.isNotEmpty) ...[
                              const _RowDivider(),
                              _InfoRow(
                                label: 'Start Destination',
                                value: r.startDestination,
                              ),
                            ],
                            if (r.finalDestination.isNotEmpty) ...[
                              const _RowDivider(),
                              _InfoRow(
                                label: 'Final Destination',
                                value: r.finalDestination,
                              ),
                            ],
                            if (r.startAddress.isNotEmpty) ...[
                              const _RowDivider(),
                              _InfoRow(
                                label: 'Start GPS',
                                value: r.startAddress,
                              ),
                            ],
                            if (r.endAddress.isNotEmpty) ...[
                              const _RowDivider(),
                              _InfoRow(
                                label: 'End GPS',
                                value: r.endAddress,
                              ),
                            ],
                            if (r.distanceKm != null) ...[
                              const _RowDivider(),
                              _InfoRow(
                                label: 'Distance',
                                value: '${r.distanceKm!.toStringAsFixed(2)} km',
                              ),
                            ],
                          ],
                          const _RowDivider(),
                          Padding(
                            padding: const EdgeInsets.symmetric(
                              horizontal: 14,
                              vertical: 12,
                            ),
                            child: Row(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                SizedBox(
                                  width: 106,
                                  child: Text(
                                    r.isOutOfOffice ? 'Purpose' : 'Reason',
                                    style: const TextStyle(
                                      fontSize: 13,
                                      color: AppTheme.textSecondary,
                                    ),
                                  ),
                                ),
                                Expanded(
                                  child: Text(
                                    r.reason,
                                    textAlign: TextAlign.right,
                                    style: const TextStyle(
                                      fontSize: 13.5,
                                      fontWeight: FontWeight.w600,
                                      color: AppTheme.textPrimary,
                                    ),
                                  ),
                                ),
                              ],
                            ),
                          ),
                          if (r.isOutOfOffice && r.assignedBy.isNotEmpty) ...[
                            const _RowDivider(),
                            _InfoRow(
                              label: 'Assigned By',
                              value: r.assignedBy,
                            ),
                          ],
                          if (r.submittedIso.isNotEmpty) ...[
                            const _RowDivider(),
                            _InfoRow(
                              label: 'Submitted On',
                              value: r.formattedSubmittedDate,
                            ),
                          ],
                          if (r.rejectionReason.isNotEmpty) ...[
                            const _RowDivider(),
                            _InfoRow(
                              label: 'Note',
                              value: r.rejectionReason,
                              valueColor: r.isRejected
                                  ? const Color(0xFFE11D48)
                                  : const Color(0xFF059669),
                            ),
                          ],
                          if (r.reviewedByName.isNotEmpty) ...[
                            const _RowDivider(),
                            _InfoRow(
                              label: 'Reviewed By',
                              value: r.reviewedByName,
                            ),
                          ],
                        ],
                      ),
                    ),

                    if (r.isOutOfOffice && r.hasGpsCoordinates) ...[
                      const SizedBox(height: 12),
                      SizedBox(
                        width: double.infinity,
                        child: OutlinedButton.icon(
                          onPressed: () =>
                              showJourneyMapSheet(context, record: r),
                          icon: const Icon(Icons.map_outlined, size: 18),
                          label: const Text('View Route Map'),
                          style: OutlinedButton.styleFrom(
                            foregroundColor: const Color(0xFF0F766E),
                            side: const BorderSide(color: Color(0xFF99F6E4)),
                            padding: const EdgeInsets.symmetric(vertical: 12),
                            shape: RoundedRectangleBorder(
                              borderRadius: BorderRadius.circular(12),
                            ),
                          ),
                        ),
                      ),
                    ],

                    if (r.isPlannedJourney && widget.onStartJourney != null) ...[
                      const SizedBox(height: 12),
                      SizedBox(
                        width: double.infinity,
                        child: FilledButton.icon(
                          onPressed: _submitting
                              ? null
                              : () async {
                                  setState(() => _submitting = true);
                                  try {
                                    await widget.onStartJourney!(r);
                                    if (mounted) Navigator.of(context).pop();
                                  } finally {
                                    if (mounted) setState(() => _submitting = false);
                                  }
                                },
                          icon: const Icon(Icons.play_arrow_rounded, size: 20),
                          label: Text(_submitting ? 'Capturing GPS...' : 'Start Journey (Capture GPS)'),
                          style: FilledButton.styleFrom(
                            backgroundColor: const Color(0xFF0F766E),
                            padding: const EdgeInsets.symmetric(vertical: 14),
                            shape: RoundedRectangleBorder(
                              borderRadius: BorderRadius.circular(12),
                            ),
                          ),
                        ),
                      ),
                    ],

                    if (r.isInProgressJourney && widget.onEndJourney != null) ...[
                      const SizedBox(height: 12),
                      SizedBox(
                        width: double.infinity,
                        child: FilledButton.icon(
                          onPressed: _submitting
                              ? null
                              : () async {
                                  setState(() => _submitting = true);
                                  try {
                                    await widget.onEndJourney!(r);
                                    if (mounted) Navigator.of(context).pop();
                                  } finally {
                                    if (mounted) setState(() => _submitting = false);
                                  }
                                },
                          icon: const Icon(Icons.stop_circle_outlined, size: 20),
                          label: Text(_submitting ? 'Capturing GPS...' : 'End Journey (Capture GPS)'),
                          style: FilledButton.styleFrom(
                            backgroundColor: const Color(0xFFE11D48),
                            padding: const EdgeInsets.symmetric(vertical: 14),
                            shape: RoundedRectangleBorder(
                              borderRadius: BorderRadius.circular(12),
                            ),
                          ),
                        ),
                      ),
                    ],

                    if (showApprovalControls) ...[
                      const SizedBox(height: 12),
                      TextField(
                        controller: _remarksCtrl,
                        decoration: const InputDecoration(
                          labelText: 'Remarks (Optional)',
                          hintText: 'Enter remarks...',
                        ),
                        maxLines: 2,
                      ),
                      const SizedBox(height: 12),
                      Row(
                        children: [
                          Expanded(
                            child: OutlinedButton.icon(
                              onPressed: _submitting
                                  ? null
                                  : () => _submitAction('Rejected'),
                              icon: const Icon(Icons.close_rounded, size: 18),
                              label: const Text('Reject'),
                              style: OutlinedButton.styleFrom(
                                foregroundColor: const Color(0xFFE11D48),
                                side: const BorderSide(
                                  color: Color(0xFFFDA4AF),
                                ),
                                padding:
                                    const EdgeInsets.symmetric(vertical: 13),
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
                                  : () => _submitAction('Approved'),
                              icon: const Icon(Icons.check_rounded, size: 18),
                              label: const Text('Accept'),
                              style: FilledButton.styleFrom(
                                backgroundColor: const Color(0xFF059669),
                                padding:
                                    const EdgeInsets.symmetric(vertical: 13),
                                shape: RoundedRectangleBorder(
                                  borderRadius: BorderRadius.circular(12),
                                ),
                              ),
                            ),
                          ),
                        ],
                      ),
                    ],

                    if (widget.canWithdraw && widget.onWithdraw != null) ...[
                      const SizedBox(height: 10),
                      SizedBox(
                        width: double.infinity,
                        child: OutlinedButton.icon(
                          onPressed: _submitting ? null : _submitWithdraw,
                          icon: const Icon(Icons.delete_outline_rounded, size: 18),
                          label: Text(r.isPending ? 'Withdraw Request' : 'Delete Request'),
                          style: OutlinedButton.styleFrom(
                            foregroundColor: const Color(0xFFE11D48),
                            side: const BorderSide(color: Color(0xFFFDA4AF)),
                            padding: const EdgeInsets.symmetric(vertical: 12),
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
          ],
        ),
      ),
    );
  }

  String _fmtDisplayDate(String iso) {
    final d = DateTime.tryParse(iso);
    if (d == null) return iso.isNotEmpty ? iso : '-';
    return DateFormat('d MMM yyyy').format(d);
  }
}

class _RowDivider extends StatelessWidget {
  const _RowDivider();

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

class _InfoRow extends StatelessWidget {
  final String label;
  final String value;
  final Color? valueColor;

  const _InfoRow({
    required this.label,
    required this.value,
    this.valueColor,
  });

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          SizedBox(
            width: 120,
            child: Text(
              label,
              style: const TextStyle(
                fontSize: 13,
                color: AppTheme.textSecondary,
              ),
            ),
          ),
          const SizedBox(width: 12),
          Expanded(
            child: Text(
              value,
              textAlign: TextAlign.right,
              style: TextStyle(
                fontSize: 13.5,
                fontWeight: FontWeight.w700,
                color: valueColor ?? AppTheme.textPrimary,
              ),
            ),
          ),
        ],
      ),
    );
  }
}

Future<Map<String, dynamic>?> showApplyRegularizationSheet(
  BuildContext context, {
  RegularizationType initialType = RegularizationType.onDuty,
  List<RegularizationType> availableTypes = const [
    RegularizationType.onDuty,
    RegularizationType.waiver,
    RegularizationType.regularization,
  ],
  List<String> employeeNames = const [],
}) async {
  final types = availableTypes.isNotEmpty
      ? availableTypes
      : const [
          RegularizationType.onDuty,
          RegularizationType.waiver,
          RegularizationType.regularization,
        ];
  RegularizationType selectedType =
      types.contains(initialType) ? initialType : types.first;
  DateTime requestDate = DateTime.now();
  DateTime endDate = DateTime.now();
  TimeOfDay timeFrom = const TimeOfDay(hour: 9, minute: 0);
  TimeOfDay timeTo = const TimeOfDay(hour: 10, minute: 0);
  final reasonCtrl = TextEditingController();
  final assignedByCtrl = TextEditingController();
  final startDestCtrl = TextEditingController();
  final finalDestCtrl = TextEditingController();
  bool capturingStartGps = false;
  String? validationError;

  String fmtTime(TimeOfDay t) =>
      '${t.hour.toString().padLeft(2, '0')}:${t.minute.toString().padLeft(2, '0')}';

  final submitted = await showModalBottomSheet<bool>(
    context: context,
    isScrollControlled: true,
    backgroundColor: Colors.transparent,
    builder: (ctx) => StatefulBuilder(
      builder: (ctx, setSheetState) {
        final bottomInset = MediaQuery.of(ctx).viewInsets.bottom;
        final isOnDuty = selectedType == RegularizationType.onDuty;
        final isOutOfOffice = selectedType == RegularizationType.outOfOffice;
        final diffMins =
            (timeTo.hour * 60 + timeTo.minute) -
            (timeFrom.hour * 60 + timeFrom.minute);
        final oooExceedsLimit = isOutOfOffice && diffMins > 240;

        return Container(
          padding: EdgeInsets.only(bottom: bottomInset),
          constraints: BoxConstraints(
            maxHeight: MediaQuery.of(ctx).size.height * 0.9,
          ),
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
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            const Text(
                              'Apply Regularization / Permission',
                              style: TextStyle(
                                fontSize: 17,
                                fontWeight: FontWeight.w800,
                                color: AppTheme.textPrimary,
                              ),
                            ),
                            const SizedBox(height: 2),
                            Text(
                              types.length == 1 &&
                                      types.first ==
                                          RegularizationType.outOfOffice
                                  ? 'Submit an Out of Office permission request'
                                  : 'On Duty, Waiver, or Regularization request',
                              style: const TextStyle(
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
                  const Text(
                    'Request Type',
                    style: TextStyle(
                      fontSize: 12.5,
                      fontWeight: FontWeight.w700,
                      color: AppTheme.textPrimary,
                    ),
                  ),
                  const SizedBox(height: 8),
                  Wrap(
                    spacing: 8,
                    runSpacing: 8,
                    children: types.map((t) {
                      final active = selectedType == t;
                      return ChoiceChip(
                        label: Text(t.apiValue),
                        selected: active,
                        selectedColor: const Color(0xFF334155),
                        backgroundColor: Colors.white,
                        labelStyle: TextStyle(
                          fontSize: 12,
                          fontWeight: FontWeight.w700,
                          color: active ? Colors.white : AppTheme.textPrimary,
                        ),
                        shape: RoundedRectangleBorder(
                          borderRadius: BorderRadius.circular(12),
                          side: BorderSide(
                            color: active
                                ? const Color(0xFF334155)
                                : AppTheme.borderColor,
                          ),
                        ),
                        onSelected: (_) {
                          setSheetState(() {
                            selectedType = t;
                            validationError = null;
                          });
                        },
                      );
                    }).toList(),
                  ),
                  const SizedBox(height: 14),

                  // Date(s) & Times (hidden for Out of Office — calculated from Start/End Journey)
                  if (!isOutOfOffice) ...[
                  if (isOnDuty)
                    Row(
                      children: [
                        Expanded(
                          child: InkWell(
                            onTap: () async {
                              final picked = await showDatePicker(
                                context: ctx,
                                initialDate: requestDate,
                                firstDate: DateTime(2024),
                                lastDate: DateTime(2032),
                              );
                              if (picked != null) {
                                setSheetState(() {
                                  requestDate = picked;
                                  if (endDate.isBefore(requestDate)) {
                                    endDate = requestDate;
                                  }
                                });
                              }
                            },
                            child: InputDecorator(
                              decoration: const InputDecoration(
                                labelText: 'From Date',
                                suffixIcon: Icon(
                                  Icons.calendar_today_outlined,
                                  size: 17,
                                ),
                              ),
                              child: Text(
                                DateFormat('dd-MM-yyyy').format(requestDate),
                              ),
                            ),
                          ),
                        ),
                        const SizedBox(width: 10),
                        Expanded(
                          child: InkWell(
                            onTap: () async {
                              final picked = await showDatePicker(
                                context: ctx,
                                initialDate: endDate,
                                firstDate: requestDate,
                                lastDate: DateTime(2032),
                              );
                              if (picked != null) {
                                setSheetState(() => endDate = picked);
                              }
                            },
                            child: InputDecorator(
                              decoration: const InputDecoration(
                                labelText: 'To Date',
                                suffixIcon: Icon(
                                  Icons.calendar_today_outlined,
                                  size: 17,
                                ),
                              ),
                              child: Text(
                                DateFormat('dd-MM-yyyy').format(endDate),
                              ),
                            ),
                          ),
                        ),
                      ],
                    )
                  else
                    InkWell(
                      onTap: () async {
                        final picked = await showDatePicker(
                          context: ctx,
                          initialDate: requestDate,
                          firstDate: DateTime(2024),
                          lastDate: DateTime(2032),
                        );
                        if (picked != null) {
                          setSheetState(() => requestDate = picked);
                        }
                      },
                      child: InputDecorator(
                        decoration: const InputDecoration(
                          labelText: 'Date',
                          suffixIcon: Icon(
                            Icons.calendar_today_outlined,
                            size: 17,
                          ),
                        ),
                        child: Text(
                          DateFormat('dd-MM-yyyy').format(requestDate),
                        ),
                      ),
                    ),
                  const SizedBox(height: 12),

                  // Times
                  Row(
                    children: [
                      Expanded(
                        child: InkWell(
                          onTap: () async {
                            final picked = await showTimePicker(
                              context: ctx,
                              initialTime: timeFrom,
                            );
                            if (picked != null) {
                              setSheetState(() {
                                timeFrom = picked;
                                validationError = null;
                              });
                            }
                          },
                          child: InputDecorator(
                            decoration: InputDecoration(
                              labelText: isOnDuty ? 'From Time' : 'Time From',
                              suffixIcon: const Icon(Icons.access_time, size: 17),
                            ),
                            child: Text(fmtTime(timeFrom)),
                          ),
                        ),
                      ),
                      const SizedBox(width: 10),
                      Expanded(
                        child: InkWell(
                          onTap: () async {
                            final picked = await showTimePicker(
                              context: ctx,
                              initialTime: timeTo,
                            );
                            if (picked != null) {
                              setSheetState(() {
                                timeTo = picked;
                                validationError = null;
                              });
                            }
                          },
                          child: InputDecorator(
                            decoration: InputDecoration(
                              labelText: isOnDuty ? 'To Time' : 'Time To',
                              suffixIcon: const Icon(Icons.access_time, size: 17),
                            ),
                            child: Text(fmtTime(timeTo)),
                          ),
                        ),
                      ),
                    ],
                  ),
                  ],

                  if (isOutOfOffice) ...[
                    TextField(
                      controller: startDestCtrl,
                      onChanged: (_) {
                        if (validationError != null) {
                          setSheetState(() => validationError = null);
                        }
                      },
                      decoration: InputDecoration(
                        labelText: 'Start Destination *',
                        hintText: 'e.g. Crudex Office',
                        suffixIcon: IconButton(
                          tooltip: 'Use current GPS location',
                          onPressed: capturingStartGps
                              ? null
                              : () async {
                                  setSheetState(() => capturingStartGps = true);
                                  try {
                                    final loc = await LocationService
                                        .captureCurrentLocation();
                                    startDestCtrl.text = loc.address;
                                  } catch (e) {
                                    setSheetState(
                                        () => validationError = e.toString());
                                  } finally {
                                    setSheetState(
                                        () => capturingStartGps = false);
                                  }
                                },
                          icon: capturingStartGps
                              ? const SizedBox(
                                  width: 16,
                                  height: 16,
                                  child: CircularProgressIndicator(
                                      strokeWidth: 2),
                                )
                              : const Icon(Icons.my_location_rounded,
                                  size: 18),
                        ),
                      ),
                    ),
                    const SizedBox(height: 12),
                    TextField(
                      controller: finalDestCtrl,
                      onChanged: (_) {
                        if (validationError != null) {
                          setSheetState(() => validationError = null);
                        }
                      },
                      decoration: const InputDecoration(
                        labelText: 'Final Destination *',
                        hintText: 'e.g. HDFC Bank / Client Site',
                      ),
                    ),
                  ],

                  if (oooExceedsLimit) ...[
                    const SizedBox(height: 10),
                    Container(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 12,
                        vertical: 9,
                      ),
                      decoration: BoxDecoration(
                        color: const Color(0xFFFEF3C7),
                        borderRadius: BorderRadius.circular(12),
                        border: Border.all(color: const Color(0xFFFCD34D)),
                      ),
                      child: const Text(
                        'Warning: Only 4 hours is allowed for Out of Office.',
                        style: TextStyle(
                          fontSize: 12,
                          fontWeight: FontWeight.w700,
                          color: Color(0xFFB45309),
                        ),
                      ),
                    ),
                  ],

                  const SizedBox(height: 12),
                  TextField(
                    controller: reasonCtrl,
                    onChanged: (_) {
                      if (validationError != null) {
                        setSheetState(() => validationError = null);
                      }
                    },
                    decoration: InputDecoration(
                      labelText: isOutOfOffice ? 'Purpose *' : 'Reason *',
                      hintText: isOutOfOffice
                          ? 'Enter purpose for Out of Office...'
                          : 'Enter reason for request...',
                    ),
                    maxLines: 2,
                  ),

                  if (isOutOfOffice) ...[
                    const SizedBox(height: 12),
                    if (employeeNames.isNotEmpty)
                      InkWell(
                        onTap: () => showMobileOptionSheet<String>(
                          context: ctx,
                          title: 'Assigned By',
                          includeAllOption: false,
                          selectedValue: assignedByCtrl.text.trim().isEmpty
                              ? null
                              : assignedByCtrl.text.trim(),
                          options: employeeNames
                              .map((n) => MobileOption<String>(value: n, label: n))
                              .toList(),
                          onSelected: (val) {
                            if (ctx.mounted) {
                              setSheetState(() {
                                assignedByCtrl.text = val ?? '';
                              });
                            }
                          },
                        ),
                        child: InputDecorator(
                          decoration: const InputDecoration(
                            labelText: 'Assigned By',
                            suffixIcon: Icon(Icons.keyboard_arrow_down_rounded),
                          ),
                          child: Text(
                            assignedByCtrl.text.trim().isEmpty
                                ? 'Select employee...'
                                : assignedByCtrl.text.trim(),
                            style: TextStyle(
                              color: assignedByCtrl.text.trim().isEmpty
                                  ? AppTheme.textSecondary
                                  : AppTheme.textPrimary,
                            ),
                          ),
                        ),
                      )
                    else
                      TextField(
                        controller: assignedByCtrl,
                        decoration: const InputDecoration(
                          labelText: 'Assigned By',
                          hintText: 'Enter assigned by name...',
                        ),
                      ),
                  ],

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
                          child: const Text('Cancel'),
                        ),
                      ),
                      const SizedBox(width: 10),
                      Expanded(
                        flex: 2,
                        child: FilledButton(
                          onPressed: () {
                            if (isOutOfOffice) {
                              if (startDestCtrl.text.trim().isEmpty) {
                                setSheetState(() {
                                  validationError =
                                      'Please enter Start Destination.';
                                });
                                return;
                              }
                              if (finalDestCtrl.text.trim().isEmpty) {
                                setSheetState(() {
                                  validationError =
                                      'Please enter Final Destination.';
                                });
                                return;
                              }
                            }
                            if (reasonCtrl.text.trim().isEmpty) {
                              setSheetState(() {
                                validationError = isOutOfOffice
                                    ? 'Please enter a purpose.'
                                    : 'Please enter a reason.';
                              });
                              return;
                            }
                            if (!isOutOfOffice && diffMins <= 0) {
                              setSheetState(() {
                                validationError =
                                    'To Time must be after From Time.';
                              });
                              return;
                            }
                            Navigator.pop(ctx, true);
                          },
                          style: FilledButton.styleFrom(
                            backgroundColor: const Color(0xFF334155),
                            padding: const EdgeInsets.symmetric(vertical: 14),
                          ),
                          child: const Text('Submit Request'),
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
  final assignedBy = assignedByCtrl.text.trim();
  final startDest = startDestCtrl.text.trim();
  final finalDest = finalDestCtrl.text.trim();
  Future.delayed(const Duration(milliseconds: 400), () {
    reasonCtrl.dispose();
    assignedByCtrl.dispose();
    startDestCtrl.dispose();
    finalDestCtrl.dispose();
  });

  if (submitted == true) {
    if (selectedType == RegularizationType.outOfOffice) {
      return {
        'request_type': selectedType.apiValue,
        'start_destination': startDest,
        'final_destination': finalDest,
        'reason': reason,
        if (assignedBy.isNotEmpty) 'assigned_by': assignedBy,
      };
    }
    return {
      'request_type': selectedType.apiValue,
      'request_date': DateFormat('yyyy-MM-dd').format(requestDate),
      'end_date': selectedType == RegularizationType.onDuty
          ? DateFormat('yyyy-MM-dd').format(endDate)
          : null,
      'time_from': fmtTime(timeFrom),
      'time_to': fmtTime(timeTo),
      'reason': reason,
    };
  }
  return null;
}
