import 'package:flutter/foundation.dart' show kDebugMode, kIsWeb;

class ApiConfig {
  static const String _envBaseUrl = String.fromEnvironment('API_BASE_URL');

  /// Default base URL:
  /// - Local debug runs (`flutter run`): local backend (`localhost:3000/api` on web, `10.0.2.2:3000/api` on Android emulator)
  /// - Release builds (`flutter build apk --release`): hosted server (`https://internal.crudexcontrols.com/api`)
  /// Can also be overridden at build time with `--dart-define=API_BASE_URL=...`.
  static String get defaultBaseUrl {
    if (_envBaseUrl.isNotEmpty) return _envBaseUrl;
    if (kDebugMode) {
      return kIsWeb ? 'http://localhost:3000/api' : 'http://10.0.2.2:3000/api';
    }
    return 'https://internal.crudexcontrols.com/api';
  }

  // Auth
  static const String login = '/auth/login';
  static const String logout = '/auth/logout';
  static const String me = '/auth/me';
  static const String refresh = '/auth/refresh';

  // HR Dashboard & TeamOffice (mounted under /api/hr in backend hrRoutes.js)
  static const String hrDashboardMetrics = '/hr/dashboard/metrics';
  static const String teamOfficeMonthlyAttendance = '/hr/teamoffice/attendance/monthly';
  static const String myTeamOfficeMonthlyAttendance = '/hr/teamoffice/attendance/my-monthly';
  static const String teamOfficeLivePunches = '/hr/teamoffice/attendance/live';
  static const String teamOfficeEmployees = '/hr/teamoffice/masters/employees';

  // Attendance
  static const String attendance = '/hr/attendance';
  static const String attendanceMetrics = '/hr/attendance/metrics';
  static const String attendanceMuster = '/hr/attendance/muster';
  static const String clockIn = '/hr/attendance/clock-in';
  static const String clockOut = '/hr/attendance/clock-out';
  static const String holidays = '/hr/holidays';
  static String holidayById(dynamic id) => '/hr/holidays/$id';

  // Leaves
  static const String leaveSummary = '/leaves/summary';
  static const String leaveBalances = '/leaves/balances';
  static const String myLeaveHistory = '/leaves/my-history';
  static const String applyLeave = '/leaves/apply';
  static const String allLeaveRequests = '/leaves/requests/all';
  static String updateLeaveStatus(dynamic id) => '/leaves/requests/$id/status';
  static String cancelLeave(dynamic id) => '/leaves/requests/$id/cancel';

  // Regularizations & Permissions
  static const String regularizations = '/hr/regularizations';
  static const String myRegularizations = '/hr/regularizations/my';
  static String startJourney(dynamic id) =>
      '/hr/regularizations/$id/start-journey';
  static String addJourneyBreadcrumb(dynamic id) =>
      '/hr/regularizations/$id/breadcrumb';
  static String endJourney(dynamic id) => '/hr/regularizations/$id/end-journey';
  static String updateRegularizationStatus(dynamic id) =>
      '/hr/regularizations/$id/status';
  static String deleteRegularization(dynamic id) => '/hr/regularizations/$id';

  // Employees
  static const String employees = '/hr/employees';
  static const String hrMetadata = '/hr/metadata';

  // Payroll
  static const String payrolls = '/hr/payrolls';

  // Closures (PMS Closures inside Attendance section)
  static const String pmsClosures = '/pms/closures';
  static const String pmsClosureMetrics = '/pms/closures/metrics';
  static String pmsClosureById(dynamic id) => '/pms/closures/$id';
  static const String pmsProjects = '/pms/projects';
  static const String pmsTasks = '/pms/tasks';
}
