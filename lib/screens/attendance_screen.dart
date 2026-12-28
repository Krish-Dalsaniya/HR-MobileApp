import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../providers/auth_provider.dart';
import '../services/api_client.dart';
import '../widgets/admin_attendance_view.dart';
import '../widgets/employee_attendance_view.dart';

class AttendanceScreen extends StatelessWidget {
  final ApiClient? apiClient;
  final DateTime? initialDate;

  const AttendanceScreen({
    super.key,
    this.apiClient,
    this.initialDate,
  });

  @override
  Widget build(BuildContext context) {
    final isHrOrAdmin = context.watch<AuthProvider>().isHrOrAdmin;
    if (isHrOrAdmin) {
      return AdminAttendanceView(
        apiClient: apiClient,
        initialDate: initialDate,
      );
    }
    return EmployeeAttendanceView(
      apiClient: apiClient,
      initialDate: initialDate,
    );
  }
}
