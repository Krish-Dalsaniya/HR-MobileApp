class ApiConfig {
  /// Default base URL pointing to the production/internal server.
  /// Can be overridden at runtime on the Login screen.
  static String get defaultBaseUrl => 'https://internal.crudexcontrols.com/api';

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

  // Leaves
  static const String leaveSummary = '/leaves/summary';
  static const String leaveBalances = '/leaves/balances';
  static const String myLeaveHistory = '/leaves/my-history';
  static const String applyLeave = '/leaves/apply';
  static const String allLeaveRequests = '/leaves/requests/all';
  static String updateLeaveStatus(dynamic id) => '/leaves/requests/$id/status';
  static String cancelLeave(dynamic id) => '/leaves/requests/$id/cancel';

  // Regularizations
  static const String regularizations = '/hr/regularizations';
  static const String myRegularizations = '/hr/regularizations/my';

  // Employees
  static const String employees = '/hr/employees';
  static const String hrMetadata = '/hr/metadata';

  // Payroll
  static const String payrolls = '/hr/payrolls';
}
