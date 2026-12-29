import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../providers/auth_provider.dart';
import '../services/api_client.dart';
import '../theme/app_theme.dart';
import '../widgets/admin_attendance_view.dart';
import '../widgets/employee_attendance_view.dart';
import 'closures_screen.dart';

enum AttendanceSubSection { attendanceLogs, closure }

class AttendanceScreen extends StatefulWidget {
  final ApiClient? apiClient;
  final DateTime? initialDate;
  final AttendanceSubSection initialSection;

  const AttendanceScreen({
    super.key,
    this.apiClient,
    this.initialDate,
    this.initialSection = AttendanceSubSection.attendanceLogs,
  });

  @override
  State<AttendanceScreen> createState() => _AttendanceScreenState();
}

class _AttendanceScreenState extends State<AttendanceScreen> {
  late AttendanceSubSection _section;

  @override
  void initState() {
    super.initState();
    _section = widget.initialSection;
  }

  @override
  Widget build(BuildContext context) {
    final isHrOrAdmin = context.watch<AuthProvider>().isHrOrAdmin;

    return Column(
      children: [
        Padding(
          padding: const EdgeInsets.fromLTRB(16, 12, 16, 2),
          child: Container(
            padding: const EdgeInsets.all(4),
            decoration: BoxDecoration(
              color: Colors.white,
              borderRadius: BorderRadius.circular(24),
              border: Border.all(color: AppTheme.borderColor),
            ),
            child: Row(
              children: [
                Expanded(
                  child: _AttendanceSectionTab(
                    label: 'Attendance Logs',
                    icon: Icons.access_time_rounded,
                    active: _section == AttendanceSubSection.attendanceLogs,
                    onTap: () => setState(
                      () => _section = AttendanceSubSection.attendanceLogs,
                    ),
                  ),
                ),
                Expanded(
                  child: _AttendanceSectionTab(
                    label: 'Closure',
                    icon: Icons.check_box_outlined,
                    active: _section == AttendanceSubSection.closure,
                    onTap: () => setState(
                      () => _section = AttendanceSubSection.closure,
                    ),
                  ),
                ),
              ],
            ),
          ),
        ),
        Expanded(
          child: _section == AttendanceSubSection.closure
              ? ClosuresScreen(
                  apiClient: widget.apiClient,
                  initialDate: widget.initialDate,
                )
              : (isHrOrAdmin
                  ? AdminAttendanceView(
                      apiClient: widget.apiClient,
                      initialDate: widget.initialDate,
                    )
                  : EmployeeAttendanceView(
                      apiClient: widget.apiClient,
                      initialDate: widget.initialDate,
                    )),
        ),
      ],
    );
  }
}

class _AttendanceSectionTab extends StatelessWidget {
  final String label;
  final IconData icon;
  final bool active;
  final VoidCallback onTap;

  const _AttendanceSectionTab({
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
        padding: const EdgeInsets.symmetric(vertical: 9, horizontal: 10),
        decoration: BoxDecoration(
          color: active ? const Color(0xFF334155) : Colors.transparent,
          borderRadius: BorderRadius.circular(20),
        ),
        child: Row(
          mainAxisAlignment: MainAxisAlignment.center,
          children: [
            Icon(
              icon,
              size: 16,
              color: active ? Colors.white : const Color(0xFF334155),
            ),
            const SizedBox(width: 6),
            Flexible(
              child: Text(
                label,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: TextStyle(
                  fontSize: 12.5,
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
