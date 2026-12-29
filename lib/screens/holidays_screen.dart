import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import 'package:provider/provider.dart';
import '../config/api_config.dart';
import '../models/attendance_models.dart';
import '../models/holiday_models.dart';
import '../providers/auth_provider.dart';
import '../services/api_client.dart';
import '../theme/app_theme.dart';
import '../widgets/mobile_sheet_picker.dart';

class HolidaysScreen extends StatefulWidget {
  final ApiClient? apiClient;
  final int? initialYear;

  const HolidaysScreen({
    super.key,
    this.apiClient,
    this.initialYear,
  });

  @override
  State<HolidaysScreen> createState() => _HolidaysScreenState();
}

class _HolidaysScreenState extends State<HolidaysScreen> {
  late final ApiClient _api;
  late int _selectedYear;
  HolidayType? _typeFilter;

  bool _isLoading = true;
  String? _error;
  List<HolidayRecord> _holidays = [];

  @override
  void initState() {
    super.initState();
    _api = widget.apiClient ?? ApiClient();
    _selectedYear = widget.initialYear ?? DateTime.now().year;
    _loadHolidays();
  }

  List<int> get _yearOptions {
    final current = DateTime.now().year;
    return List<int>.generate(5, (i) => current - 2 + i);
  }

  Future<void> _loadHolidays() async {
    setState(() {
      _isLoading = true;
      _error = null;
    });

    try {
      final res = await _api.get(
        ApiConfig.holidays,
        queryParams: {'year': '$_selectedYear'},
      );
      if (!mounted) return;

      final rows = extractMapList(res, ['data', 'holidays', 'rows']);
      final parsed = rows.map(HolidayRecord.fromMap).toList()
        ..sort((a, b) => a.dateIso.compareTo(b.dateIso));

      setState(() {
        _holidays = parsed;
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

  Future<void> _openHolidayForm({HolidayRecord? existing}) async {
    final saved = await showModalBottomSheet<bool>(
      context: context,
      isScrollControlled: true,
      backgroundColor: Colors.transparent,
      builder: (_) => _HolidayFormSheet(
        api: _api,
        selectedYear: _selectedYear,
        existing: existing,
      ),
    );

    if (saved == true && mounted) {
      final isEdit = existing != null;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: Text(
            isEdit
                ? 'Holiday updated successfully!'
                : 'Holiday added successfully!',
          ),
          backgroundColor: const Color(0xFF059669),
        ),
      );
      await _loadHolidays();
    }
  }

  Future<void> _confirmDeleteHoliday(HolidayRecord holiday) async {
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('Are you sure?'),
        content: Text('You want to delete "${holiday.name}"?'),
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
            child: const Text('Yes, delete it!'),
          ),
        ],
      ),
    );

    if (confirmed != true) return;

    try {
      await _api.delete(ApiConfig.holidayById(holiday.id));
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(
            content: Text('Holiday deleted successfully'),
            backgroundColor: Color(0xFF059669),
          ),
        );
      }
      await _loadHolidays();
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
    final isManager = context.watch<AuthProvider>().isHrOrAdmin;

    final filtered = _holidays.where((h) {
      if (_typeFilter != null && h.type != _typeFilter) return false;
      return true;
    }).toList();

    final grouped = <String, List<HolidayRecord>>{};
    for (final h in filtered) {
      grouped.putIfAbsent(h.monthYearUpper, () => []).add(h);
    }

    return RefreshIndicator(
      onRefresh: _loadHolidays,
      child: ListView(
        padding: const EdgeInsets.fromLTRB(16, 14, 16, 28),
        children: [
          // Header Card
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
                  Icons.calendar_month_rounded,
                  size: 24,
                  color: Color(0xFF4F46E5),
                ),
              ),
              const SizedBox(width: 12),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    const Text(
                      'Company Holidays',
                      style: TextStyle(
                        fontSize: 20,
                        fontWeight: FontWeight.w800,
                        color: AppTheme.textPrimary,
                        letterSpacing: -0.3,
                      ),
                    ),
                    const SizedBox(height: 2),
                    Text(
                      isManager
                          ? "Manage the company's official holiday roaster"
                          : "View the company's official holiday roaster",
                      style: const TextStyle(
                        fontSize: 12.5,
                        color: AppTheme.textSecondary,
                      ),
                    ),
                  ],
                ),
              ),
              const SizedBox(width: 8),
              // Year Selector Pill
              InkWell(
                onTap: () => showMobileOptionSheet<int>(
                  context: context,
                  title: 'Select Year',
                  includeAllOption: false,
                  selectedValue: _selectedYear,
                  options: _yearOptions
                      .map((y) => MobileOption<int?>(value: y, label: '$y'))
                      .toList(),
                  onSelected: (val) {
                    final nextYear = val ?? DateTime.now().year;
                    if (nextYear != _selectedYear) {
                      setState(() => _selectedYear = nextYear);
                      _loadHolidays();
                    }
                  },
                ),
                borderRadius: BorderRadius.circular(12),
                child: Container(
                  padding: const EdgeInsets.symmetric(
                    horizontal: 12,
                    vertical: 9,
                  ),
                  decoration: BoxDecoration(
                    color: Colors.white,
                    borderRadius: BorderRadius.circular(12),
                    border: Border.all(color: AppTheme.borderColor),
                  ),
                  child: Row(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      Text(
                        '$_selectedYear',
                        style: const TextStyle(
                          fontSize: 13.5,
                          fontWeight: FontWeight.w800,
                          color: AppTheme.textPrimary,
                        ),
                      ),
                      const SizedBox(width: 4),
                      const Icon(
                        Icons.keyboard_arrow_down_rounded,
                        size: 18,
                        color: AppTheme.textSecondary,
                      ),
                    ],
                  ),
                ),
              ),
            ],
          ),
          const SizedBox(height: 14),

          if (isManager) ...[
            SizedBox(
              width: double.infinity,
              child: FilledButton.icon(
                onPressed: () => _openHolidayForm(),
                icon: const Icon(Icons.add_rounded, size: 18),
                label: const Text('Add Holiday'),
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
          ],

          // Type filter chips
          SingleChildScrollView(
            scrollDirection: Axis.horizontal,
            child: Row(
              children: [
                _TypeFilterChip(
                  label: 'All (${_holidays.length})',
                  active: _typeFilter == null,
                  onTap: () => setState(() => _typeFilter = null),
                ),
                const SizedBox(width: 8),
                ...HolidayType.values.map((t) {
                  final count = _holidays.where((h) => h.type == t).length;
                  return Padding(
                    padding: const EdgeInsets.only(right: 8),
                    child: _TypeFilterChip(
                      label: '${t.apiValue} ($count)',
                      active: _typeFilter == t,
                      activeColor: t.accentColor,
                      onTap: () => setState(() {
                        _typeFilter = _typeFilter == t ? null : t;
                      }),
                    ),
                  );
                }),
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
            Card(
              child: Padding(
                padding: const EdgeInsets.all(20),
                child: Column(
                  children: [
                    Text(_error!, textAlign: TextAlign.center),
                    const SizedBox(height: 12),
                    OutlinedButton.icon(
                      onPressed: _loadHolidays,
                      icon: const Icon(Icons.refresh_rounded, size: 16),
                      label: const Text('Retry'),
                    ),
                  ],
                ),
              ),
            )
          else if (filtered.isEmpty)
            Card(
              child: Padding(
                padding: const EdgeInsets.all(28),
                child: Center(
                  child: Text(
                    'No holidays defined for $_selectedYear.',
                    textAlign: TextAlign.center,
                    style: const TextStyle(color: AppTheme.textSecondary),
                  ),
                ),
              ),
            )
          else
            ...grouped.entries.map((entry) {
              final monthYear = entry.key;
              final monthHolidays = entry.value;
              return Padding(
                padding: const EdgeInsets.only(bottom: 16),
                child: Container(
                  decoration: BoxDecoration(
                    color: Colors.white,
                    borderRadius: BorderRadius.circular(16),
                    border: Border.all(color: AppTheme.borderColor),
                    boxShadow: [
                      BoxShadow(
                        color: Colors.black.withValues(alpha: 0.03),
                        blurRadius: 10,
                        offset: const Offset(0, 3),
                      ),
                    ],
                  ),
                  clipBehavior: Clip.antiAlias,
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      // Dark Month Header Bar (matches HolidaysList.jsx #1f2937)
                      Container(
                        color: const Color(0xFF1F2937),
                        padding: const EdgeInsets.symmetric(
                          horizontal: 16,
                          vertical: 11,
                        ),
                        child: Text(
                          monthYear,
                          textAlign: TextAlign.center,
                          style: const TextStyle(
                            color: Colors.white,
                            fontSize: 12,
                            fontWeight: FontWeight.w800,
                            letterSpacing: 2.2,
                          ),
                        ),
                      ),
                      // Holidays inside month
                      Padding(
                        padding: const EdgeInsets.all(14),
                        child: Column(
                          children: List.generate(monthHolidays.length, (idx) {
                            final h = monthHolidays[idx];
                            final isLast = idx == monthHolidays.length - 1;
                            return Container(
                              padding: EdgeInsets.only(bottom: isLast ? 0 : 12),
                              margin: EdgeInsets.only(bottom: isLast ? 0 : 12),
                              decoration: BoxDecoration(
                                border: isLast
                                    ? null
                                    : const Border(
                                        bottom: BorderSide(
                                          color: Color(0xFFF1F5F9),
                                        ),
                                      ),
                              ),
                              child: Row(
                                children: [
                                  Container(
                                    width: 46,
                                    height: 46,
                                    decoration: BoxDecoration(
                                      color: h.type.bgColor,
                                      borderRadius: BorderRadius.circular(10),
                                    ),
                                    child: Column(
                                      mainAxisAlignment:
                                          MainAxisAlignment.center,
                                      children: [
                                        Text(
                                          h.weekdayShort,
                                          style: TextStyle(
                                            fontSize: 10,
                                            fontWeight: FontWeight.w700,
                                            color: h.type.accentColor,
                                            height: 1.1,
                                          ),
                                        ),
                                        const SizedBox(height: 2),
                                        Text(
                                          h.dayPadded,
                                          style: TextStyle(
                                            fontSize: 15,
                                            fontWeight: FontWeight.w900,
                                            color: h.type.accentColor,
                                            height: 1.0,
                                          ),
                                        ),
                                      ],
                                    ),
                                  ),
                                  const SizedBox(width: 14),
                                  Expanded(
                                    child: Column(
                                      crossAxisAlignment:
                                          CrossAxisAlignment.start,
                                      children: [
                                        Text(
                                          h.name,
                                          maxLines: 2,
                                          overflow: TextOverflow.ellipsis,
                                          style: const TextStyle(
                                            fontSize: 13.5,
                                            fontWeight: FontWeight.w700,
                                            color: Color(0xFF0F172A),
                                          ),
                                        ),
                                        const SizedBox(height: 2),
                                        Text(
                                          h.type.apiValue,
                                          style: const TextStyle(
                                            fontSize: 10,
                                            fontWeight: FontWeight.w800,
                                            color: Color(0xFF94A3B8),
                                            letterSpacing: 0.8,
                                          ),
                                        ),
                                      ],
                                    ),
                                  ),
                                  if (isManager) ...[
                                    IconButton(
                                      tooltip: 'Edit Holiday',
                                      onPressed: () =>
                                          _openHolidayForm(existing: h),
                                      icon: const Icon(
                                        Icons.edit_outlined,
                                        size: 18,
                                        color: Color(0xFF6366F1),
                                      ),
                                      style: IconButton.styleFrom(
                                        backgroundColor:
                                            const Color(0xFFEEF2FF),
                                        padding: const EdgeInsets.all(8),
                                        minimumSize: const Size(34, 34),
                                      ),
                                    ),
                                    const SizedBox(width: 6),
                                    IconButton(
                                      tooltip: 'Delete Holiday',
                                      onPressed: () => _confirmDeleteHoliday(h),
                                      icon: const Icon(
                                        Icons.delete_outline_rounded,
                                        size: 18,
                                        color: Color(0xFFF43F5E),
                                      ),
                                      style: IconButton.styleFrom(
                                        backgroundColor:
                                            const Color(0xFFFFF1F2),
                                        padding: const EdgeInsets.all(8),
                                        minimumSize: const Size(34, 34),
                                      ),
                                    ),
                                  ],
                                ],
                              ),
                            );
                          }),
                        ),
                      ),
                    ],
                  ),
                ),
              );
            }),
        ],
      ),
    );
  }
}

class _TypeFilterChip extends StatelessWidget {
  final String label;
  final bool active;
  final Color activeColor;
  final VoidCallback onTap;

  const _TypeFilterChip({
    required this.label,
    required this.active,
    this.activeColor = const Color(0xFF334155),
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
          color: active ? activeColor : Colors.white,
          borderRadius: BorderRadius.circular(20),
          border: Border.all(
            color: active ? activeColor : AppTheme.borderColor,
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


class _HolidayFormSheet extends StatefulWidget {
  final ApiClient api;
  final int selectedYear;
  final HolidayRecord? existing;

  const _HolidayFormSheet({
    required this.api,
    required this.selectedYear,
    this.existing,
  });

  @override
  State<_HolidayFormSheet> createState() => _HolidayFormSheetState();
}

class _HolidayFormSheetState extends State<_HolidayFormSheet> {
  late final TextEditingController _nameCtrl;
  late DateTime _pickedDate;
  late HolidayType _selectedType;
  String? _formError;
  bool _submitting = false;

  bool get _isEdit => widget.existing != null;

  @override
  void initState() {
    super.initState();
    _nameCtrl = TextEditingController(text: widget.existing?.name ?? '');
    final now = DateTime.now();
    _pickedDate =
        widget.existing?.date ?? DateTime(widget.selectedYear, now.month, now.day);
    _selectedType = widget.existing?.type ?? HolidayType.national;
  }

  @override
  void dispose() {
    _nameCtrl.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    final name = _nameCtrl.text.trim();
    if (name.isEmpty) {
      setState(() => _formError = 'Please enter holiday name.');
      return;
    }

    setState(() => _submitting = true);
    final body = {
      'name': name,
      'date': DateFormat('yyyy-MM-dd').format(_pickedDate),
      'type': _selectedType.apiValue,
    };
    try {
      if (_isEdit) {
        await widget.api.put(
          ApiConfig.holidayById(widget.existing!.id),
          body: body,
        );
      } else {
        await widget.api.post(
          ApiConfig.holidays,
          body: body,
        );
      }
      if (mounted) Navigator.pop(context, true);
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
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          _isEdit ? 'Edit Holiday' : 'Add Holiday',
                          style: const TextStyle(
                            fontSize: 17,
                            fontWeight: FontWeight.w800,
                            color: AppTheme.textPrimary,
                          ),
                        ),
                        const SizedBox(height: 2),
                        Text(
                          _isEdit
                              ? 'Update company off day details'
                              : 'Add a company off day to the ${widget.selectedYear} roaster',
                          style: const TextStyle(
                            fontSize: 12,
                            color: AppTheme.textSecondary,
                          ),
                        ),
                      ],
                    ),
                  ),
                  IconButton(
                    onPressed: () => Navigator.pop(context, false),
                    icon: const Icon(Icons.close_rounded),
                  ),
                ],
              ),
              const Divider(height: 1, color: AppTheme.borderColor),
              const SizedBox(height: 14),
              TextField(
                controller: _nameCtrl,
                onChanged: (_) {
                  if (_formError != null) {
                    setState(() => _formError = null);
                  }
                },
                decoration: const InputDecoration(
                  labelText: 'Holiday Name *',
                  hintText: 'e.g. Diwali, Christmas',
                ),
              ),
              const SizedBox(height: 12),
              InkWell(
                onTap: () async {
                  final picked = await showDatePicker(
                    context: context,
                    initialDate: _pickedDate,
                    firstDate: DateTime(2020),
                    lastDate: DateTime(2032),
                  );
                  if (picked != null) {
                    setState(() {
                      _pickedDate = picked;
                      _formError = null;
                    });
                  }
                },
                borderRadius: BorderRadius.circular(12),
                child: InputDecorator(
                  decoration: const InputDecoration(
                    labelText: 'Date *',
                    suffixIcon: Icon(
                      Icons.calendar_today_outlined,
                      size: 17,
                    ),
                  ),
                  child: Text(
                    DateFormat('dd-MM-yyyy').format(_pickedDate),
                    style: const TextStyle(fontSize: 13.5),
                  ),
                ),
              ),
              const SizedBox(height: 12),
              const Text(
                'Type',
                style: TextStyle(
                  fontSize: 12.5,
                  fontWeight: FontWeight.w700,
                  color: AppTheme.textPrimary,
                ),
              ),
              const SizedBox(height: 8),
              Row(
                children: HolidayType.values.map((t) {
                  final active = _selectedType == t;
                  return Expanded(
                    child: Padding(
                      padding: const EdgeInsets.only(right: 6),
                      child: ChoiceChip(
                        label: SizedBox(
                          width: double.infinity,
                          child: Text(
                            t.apiValue,
                            textAlign: TextAlign.center,
                          ),
                        ),
                        showCheckmark: false,
                        selected: active,
                        selectedColor: const Color(0xFF334155),
                        backgroundColor: Colors.white,
                        labelStyle: TextStyle(
                          fontSize: 11,
                          fontWeight: FontWeight.w800,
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
                        onSelected: (_) => setState(() => _selectedType = t),
                      ),
                    ),
                  );
                }).toList(),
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
                      onPressed:
                          _submitting ? null : () => Navigator.pop(context, false),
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
                          : Text(_isEdit ? 'Update' : 'Add'),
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
