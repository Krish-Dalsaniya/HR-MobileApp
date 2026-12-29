import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hr_mobile_app/config/api_config.dart';
import 'package:hr_mobile_app/providers/auth_provider.dart';
import 'package:hr_mobile_app/screens/leaves_screen.dart';
import 'package:hr_mobile_app/services/api_client.dart';
import 'package:hr_mobile_app/theme/app_theme.dart';
import 'package:provider/provider.dart';

class _FakeLeaveApiClient extends ApiClient {
  String? lastUpdatedStatusUrl;
  Map<String, dynamic>? lastUpdatedStatusBody;

  @override
  Future<dynamic> get(
    String endpoint, {
    Map<String, String>? queryParams,
  }) async {
    if (endpoint == ApiConfig.allLeaveRequests ||
        endpoint == ApiConfig.myLeaveHistory) {
      return [
        {
          'id': 1,
          'employee_code': '652',
          'employee_name': 'Aditya Gohil',
          'department_name': 'Software',
          'leave_type': 'Sick Leave',
          'start_date': '2026-11-18',
          'end_date': '2026-11-21',
          'days_count': 4,
          'reason': 'Gone home for medical test',
          'status': 'Approved',
          'created_at': '2026-12-19',
        },
        {
          'id': 2,
          'employee_code': '610',
          'employee_name': 'Hetvi Patel',
          'department_name': 'HR',
          'leave_type': 'LOP (Loss Of Pay)',
          'start_date': '2026-12-25',
          'end_date': '2026-12-25',
          'days_count': 1,
          'reason': 'Going to surat for shopping',
          'status': 'Pending',
          'created_at': '2026-12-20',
        },
        {
          'id': 3,
          'employee_code': '693',
          'employee_name': 'Naresh',
          'department_name': 'Software',
          'leave_type': 'Paid Leave',
          'start_date': '2026-12-04',
          'end_date': '2026-12-04',
          'days_count': 1,
          'reason': 'Personal work',
          'status': 'Approved',
          'created_at': '2026-12-01',
        },
        {
          'id': 4,
          'employee_code': '652',
          'employee_name': 'Aditya Gohil',
          'department_name': 'Software',
          'leave_type': 'Paid Leave',
          'start_date': '2026-12-17',
          'end_date': '2026-12-17',
          'days_count': 1,
          'reason': 'Health was not well',
          'status': 'Approved',
          'created_at': '2026-12-16',
        },
      ];
    }
    if (endpoint == ApiConfig.regularizations ||
        endpoint == ApiConfig.myRegularizations) {
      return [
        {
          'id': 99,
          'employee_code': '652',
          'employee_name': 'Aditya Gohil',
          'department_name': 'Software',
          'request_type': 'Waiver',
          'attendance_date': '2026-12-04',
          'reason': 'Forgot punch',
          'status': 'Approved',
        },
      ];
    }
    if (endpoint == ApiConfig.employees) {
      return [
        {
          'empcode': '652',
          'full_name': 'Aditya Gohil',
          'department_name': 'Software',
        },
        {
          'empcode': '610',
          'full_name': 'Hetvi Patel',
          'department_name': 'HR',
        },
        {
          'empcode': '693',
          'full_name': 'Naresh',
          'department_name': 'Software',
        },
      ];
    }
    if (endpoint == ApiConfig.holidays) {
      return [];
    }
    if (endpoint == ApiConfig.leaveBalances) {
      return [];
    }
    return [];
  }

  @override
  Future<dynamic> put(String endpoint, {Map<String, dynamic>? body}) async {
    lastUpdatedStatusUrl = endpoint;
    lastUpdatedStatusBody = body;
    return {'ok': true};
  }
}

class _StubAdminAuth extends AuthProvider {
  @override
  bool get isHrOrAdmin => true;

  @override
  String get userName => 'Aditya Gohil';
}

class _StubEmployeeAuth extends AuthProvider {
  @override
  bool get isHrOrAdmin => false;

  @override
  String get userName => 'Shalini';
}

void main() {
  testWidgets(
      'LeavesScreen renders Approvals, Leave Details, Company Calendar, and Employee Leave',
      (WidgetTester tester) async {
    tester.view.physicalSize = const Size(430, 920);
    tester.view.devicePixelRatio = 1.0;
    addTearDown(tester.view.resetPhysicalSize);

    final fakeApi = _FakeLeaveApiClient();

    await tester.pumpWidget(
      ChangeNotifierProvider<AuthProvider>.value(
        value: _StubAdminAuth(),
        child: MaterialApp(
          theme: AppTheme.lightTheme,
          home: Scaffold(
            body: LeavesScreen(
              apiClient: fakeApi,
              initialDate: DateTime(2026, 12, 28),
            ),
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();

    // Header & 3 tabs
    expect(find.text('Leave Management'), findsOneWidget);
    expect(find.text('All Employees'), findsOneWidget);
    expect(find.text('All Leave Types'), findsOneWidget);
    expect(find.text('All Statuses'), findsOneWidget);
    expect(find.text('Date Filter'), findsOneWidget);

    // Leave cards in Team Leave Approvals
    expect(find.text('Aditya Gohil'), findsWidgets);
    expect(find.text('Hetvi Patel'), findsOneWidget);

    // Open Leave Details for Aditya Gohil (Sick Leave)
    await tester.tap(find.text('Sick Leave • Gone home for medical test'));
    await tester.pumpAndSettle();

    expect(find.text('Leave Details'), findsOneWidget);
    expect(find.text('Employee Code: 652'), findsOneWidget);
    expect(find.text('Department: Software'), findsOneWidget);
    expect(find.text('18 Nov 2026'), findsOneWidget);
    expect(find.text('21 Nov 2026'), findsOneWidget);
    expect(find.text('4 Days'), findsOneWidget);
    expect(find.text('19 Dec 2026'), findsOneWidget);

    await tester.tap(find.byIcon(Icons.close_rounded));
    await tester.pumpAndSettle();

    // Open pending request (Hetvi Patel) and Approve
    await tester.tap(find.text('Hetvi Patel'));
    await tester.pumpAndSettle();
    expect(find.text('Approve'), findsOneWidget);
    expect(find.text('Reject'), findsOneWidget);
    await tester.tap(find.text('Approve'));
    await tester.pumpAndSettle();

    expect(fakeApi.lastUpdatedStatusUrl, '/leaves/requests/2/status');
    expect(fakeApi.lastUpdatedStatusBody, {'status': 'Approved'});

    // Switch to Company Calendar
    await tester.tap(find.text('Company\nCalendar'));
    await tester.pumpAndSettle();

    expect(find.text('December 2026'), findsOneWidget);
    expect(find.text('Regularization'), findsNothing);
    expect(find.text('View Leave List for 28 Dec 2026'), findsOneWidget);

    // Tap day 4 to open Leaves on 4 Dec 2026 bottom sheet (only Naresh Paid Leave, no Waiver)
    await tester.tap(find.text('4').first);
    await tester.pumpAndSettle();

    expect(find.text('Leaves on 4 Dec 2026'), findsOneWidget);
    expect(find.text('Dept: Software'), findsOneWidget);
    expect(find.text('Forgot punch'), findsNothing);

    // Close bottom sheet
    await tester.tap(find.byIcon(Icons.close_rounded));
    await tester.pumpAndSettle();

    // Switch to Employee Leave tab
    await tester.tap(find.text('Employee\nLeave'));
    await tester.pumpAndSettle();

    expect(find.text('My Leaves'), findsOneWidget);
    expect(find.text('Apply for Leave'), findsOneWidget);
    expect(find.text('Aditya Gohil — Leave Balance (2026)'), findsOneWidget);
    expect(find.text('Paid Leave'), findsOneWidget);
    expect(find.text('Sick Leave'), findsOneWidget);
    expect(find.text('Waiver'), findsNothing);
    expect(find.text('WVR'), findsNothing);

    // Drill down into Paid Leave (PL)
    await tester.tap(find.text('Paid Leave'));
    await tester.pumpAndSettle();

    expect(find.text('Paid Leave (PL)'), findsWidgets);
    expect(find.text('Leave balance for 2026'), findsOneWidget);
    expect(find.text('Leave History'), findsOneWidget);
    expect(find.text('Health was not well'), findsOneWidget);
  });

  testWidgets(
      'LeavesScreen non-admin renders Employee Portal with entitlements, applications, and Apply for Leave',
      (WidgetTester tester) async {
    tester.view.physicalSize = const Size(430, 920);
    tester.view.devicePixelRatio = 1.0;
    addTearDown(tester.view.resetPhysicalSize);

    final fakeApi = _FakeLeaveApiClient();

    await tester.pumpWidget(
      ChangeNotifierProvider<AuthProvider>.value(
        value: _StubEmployeeAuth(),
        child: MaterialApp(
          theme: AppTheme.lightTheme,
          home: Scaffold(
            body: LeavesScreen(
              apiClient: fakeApi,
              initialDate: DateTime(2026, 12, 28),
            ),
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.text('EMPLOYEE PORTAL'), findsOneWidget);
    expect(find.text('APPLY FOR LEAVE'), findsOneWidget);
    expect(find.text('MY LEAVE ENTITLEMENTS & BALANCES'), findsOneWidget);
    expect(find.text('Paid Leave'), findsOneWidget);
    expect(find.text('Sick Leave'), findsOneWidget);
    expect(find.text('Waiver'), findsNothing);
    expect(find.text('Forgot punch'), findsNothing);
    expect(find.text('MY LEAVE APPLICATIONS (4)'), findsOneWidget);

    // Open Apply for Leave bottom sheet
    await tester.tap(find.text('APPLY FOR LEAVE'));
    await tester.pumpAndSettle();
    expect(find.text('Available Balance:'), findsOneWidget);
    expect(find.text('Full Day'), findsNWidgets(2));
    expect(find.text('SUBMIT REQUEST'), findsOneWidget);

    // Verify Waiver is not in the Leave Type dropdown, then select Sick Leave
    await tester.tap(find.text('Paid Leave').last);
    await tester.pumpAndSettle();
    expect(find.text('Waiver'), findsNothing);
    await tester.tap(find.text('Sick Leave').last);
    await tester.pumpAndSettle();

    expect(
      find.text('MEDICAL CERTIFICATE / ATTACHMENT URL *'),
      findsOneWidget,
    );

    await tester.tap(find.text('SUBMIT REQUEST'));
    await tester.pumpAndSettle();
    expect(
      find.text('Medical certificate / attachment is required for Sick Leave.'),
      findsOneWidget,
    );
  });
}
