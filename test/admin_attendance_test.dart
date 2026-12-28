import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hr_mobile_app/config/api_config.dart';
import 'package:hr_mobile_app/providers/auth_provider.dart';
import 'package:hr_mobile_app/screens/attendance_screen.dart';
import 'package:hr_mobile_app/screens/home_shell.dart';
import 'package:hr_mobile_app/services/api_client.dart';
import 'package:hr_mobile_app/theme/app_theme.dart';
import 'package:hr_mobile_app/widgets/admin_attendance_view.dart';
import 'package:provider/provider.dart';

class _FakeApiClient extends ApiClient {
  @override
  Future<dynamic> get(
    String endpoint, {
    Map<String, String>? queryParams,
  }) async {
    if (endpoint == ApiConfig.hrMetadata) {
      return {
        'companies': ['Acme Corp', 'Beta Labs'],
        'departments': ['Hardware', 'Software', 'Production'],
      };
    }
    if (endpoint == ApiConfig.teamOfficeEmployees) {
      return [
        {
          'empcode': '716',
          'full_name': 'Om Dhokane',
          'company_name': 'Acme Corp',
          'department_name': 'Hardware',
        },
        {
          'empcode': '652',
          'full_name': 'Aditya Gohil',
          'company_name': 'Acme Corp',
          'department_name': 'Software',
        },
        {
          'empcode': '717',
          'full_name': 'Rehan',
          'company_name': 'Beta Labs',
          'department_name': 'Production',
        },
      ];
    }
    if (endpoint == ApiConfig.teamOfficeMonthlyAttendance) {
      final start = queryParams?['start_date'] ?? '';
      final end = queryParams?['end_date'] ?? '';
      // Daily logs query for Dec 26
      if (start == '2026-12-26' && end == '2026-12-26') {
        return [
          {
            'empcode': '716',
            'full_name': 'Om Dhokane',
            'company_name': 'Acme Corp',
            'department_name': 'Hardware',
            'date_str': '2026-12-26',
            'status': 'Late',
            'in_time': '10:44',
            'out_time': '',
            'work_time': '00:00',
            'late_time': '01:59',
            'early_time': '00:00',
            'break_time': '00:00',
            'ot_time': '00:00',
          },
          {
            'empcode': '717',
            'full_name': 'Rehan',
            'company_name': 'Beta Labs',
            'department_name': 'Production',
            'date_str': '2026-12-26',
            'status': 'Late',
            'in_time': '09:34',
            'out_time': '18:00',
            'work_time': '08:26',
            'late_time': '00:43',
            'early_time': '00:00',
            'break_time': '00:30',
            'ot_time': '00:00',
          },
        ];
      }
      // Monthly muster records
      return [
        {
          'empcode': '652',
          'full_name': 'Aditya Gohil',
          'company_name': 'Acme Corp',
          'department_name': 'Software',
          'date_str': '2026-12-21',
          'status': 'Late',
          'in_time': '09:19',
          'late_time': '00:34',
        },
        {
          'empcode': '652',
          'full_name': 'Aditya Gohil',
          'company_name': 'Acme Corp',
          'department_name': 'Software',
          'date_str': '2026-12-24',
          'status': 'Half Day',
          'in_time': '13:15',
          'late_time': '00:00',
        },
        {
          'empcode': '716',
          'full_name': 'Om Dhokane',
          'company_name': 'Acme Corp',
          'department_name': 'Hardware',
          'date_str': '2026-12-26',
          'status': 'Late',
          'in_time': '10:44',
          'late_time': '01:59',
        },
        {
          'empcode': '717',
          'full_name': 'Rehan',
          'company_name': 'Beta Labs',
          'department_name': 'Production',
          'date_str': '2026-12-25',
          'status': 'Present',
          'in_time': '08:50',
          'late_time': '00:00',
        },
      ];
    }
    if (endpoint == ApiConfig.myTeamOfficeMonthlyAttendance) {
      return [
        {
          'empcode': '620',
          'full_name': 'Shalini',
          'department_name': 'Design',
          'date_str': '2026-12-28',
          'status': 'Late',
          'in_time': '08:47',
          'out_time': '',
          'work_time': '00:00',
          'late_time': '00:02',
          'early_time': '00:00',
        },
        {
          'empcode': '620',
          'full_name': 'Shalini',
          'department_name': 'Design',
          'date_str': '2026-12-26',
          'status': 'Half Day',
          'in_time': '19:35',
          'out_time': '',
          'work_time': '00:00',
          'late_time': '10:50',
        },
        {
          'empcode': '620',
          'full_name': 'Shalini',
          'department_name': 'Design',
          'date_str': '2026-12-19',
          'status': 'Present',
          'in_time': '08:41',
          'out_time': '18:34',
          'work_time': '09:53',
          'late_time': '00:00',
        },
      ];
    }
    if (endpoint == ApiConfig.attendance) {
      return [];
    }
    return [];
  }
}

class _StubAuthProvider extends AuthProvider {
  final bool _admin;
  _StubAuthProvider(this._admin);

  @override
  bool get isHrOrAdmin => _admin;

  @override
  String get userName => _admin ? 'Admin User' : 'Shalini';
}

void main() {
  testWidgets('AdminAttendanceView renders Muster, Daily Logs, and Daily Log Detail',
      (WidgetTester tester) async {
    tester.view.physicalSize = const Size(430, 900);
    tester.view.devicePixelRatio = 1.0;
    addTearDown(tester.view.resetPhysicalSize);

    await tester.pumpWidget(
      MaterialApp(
        theme: AppTheme.lightTheme,
        home: Scaffold(
          body: AdminAttendanceView(
            apiClient: _FakeApiClient(),
            initialDate: DateTime(2026, 12, 26),
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();

    // Header & Muster controls
    expect(find.text('Attendance Overview'), findsOneWidget);
    expect(find.text('December 2026'), findsOneWidget);
    expect(find.text('All Companies'), findsOneWidget);
    expect(find.text('All Departments'), findsOneWidget);
    expect(find.text('Aditya Gohil'), findsOneWidget);
    expect(find.text('Om Dhokane'), findsOneWidget);
    expect(find.text('LT'), findsWidgets);
    expect(find.text('HD'), findsWidgets);

    // Switch to Daily Logs tab
    await tester.tap(find.text('Daily Logs'));
    await tester.pumpAndSettle();

    expect(find.text('Export Excel'), findsOneWidget);
    expect(find.text('26/12/2026'), findsOneWidget);
    expect(find.text('716'), findsOneWidget);
    expect(find.text('Om Dhokane'), findsOneWidget);
    expect(find.text('10:44 AM'), findsOneWidget);
    expect(find.text('01:59'), findsOneWidget);

    // Search filters down to Rehan (code 717)
    await tester.enterText(
      find.byType(TextField),
      'Rehan',
    );
    await tester.pumpAndSettle();
    expect(find.text('717'), findsOneWidget);
    expect(find.text('Om Dhokane'), findsNothing);

    // Clear search and open Daily Log Detail for Om Dhokane
    await tester.enterText(find.byType(TextField), '');
    await tester.pumpAndSettle();
    await tester.tap(find.text('Om Dhokane'));
    await tester.pumpAndSettle();

    expect(find.text('Daily Log Detail'), findsOneWidget);
    expect(find.text('Code: 716  |  Dept: Hardware'), findsOneWidget);
    expect(find.text('26 Dec 2026'), findsOneWidget);
    expect(find.text('Clock In'), findsWidgets);
    expect(find.text('Clock Out'), findsOneWidget);
    expect(find.text('Work Hours'), findsOneWidget);
    expect(find.text('Break'), findsOneWidget);
    expect(find.text('OT'), findsOneWidget);

    await tester.tap(find.text('Close'));
    await tester.pumpAndSettle();
    expect(find.text('Daily Log Detail'), findsNothing);
  });

  testWidgets(
      'AttendanceScreen RBAC routes admin to Attendance Overview and non-admin to My Attendance',
      (WidgetTester tester) async {
    tester.view.physicalSize = const Size(430, 900);
    tester.view.devicePixelRatio = 1.0;
    addTearDown(tester.view.resetPhysicalSize);

    await tester.pumpWidget(
      ChangeNotifierProvider<AuthProvider>.value(
        value: _StubAuthProvider(true),
        child: MaterialApp(
          theme: AppTheme.lightTheme,
          home: Scaffold(
            body: AttendanceScreen(
              apiClient: _FakeApiClient(),
              initialDate: DateTime(2026, 12, 28),
            ),
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();
    expect(find.text('Attendance Overview'), findsOneWidget);

    await tester.pumpWidget(
      ChangeNotifierProvider<AuthProvider>.value(
        value: _StubAuthProvider(false),
        child: MaterialApp(
          theme: AppTheme.lightTheme,
          home: Scaffold(
            body: AttendanceScreen(
              apiClient: _FakeApiClient(),
              initialDate: DateTime(2026, 12, 28),
            ),
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();
    expect(find.text('My Attendance'), findsOneWidget);
    expect(find.text('Daily Punch Log'), findsOneWidget);
    expect(find.text('Calendar View'), findsOneWidget);
    expect(find.text('Mon, 28 Dec, 2026'), findsOneWidget);
    expect(find.text('08:47 AM'), findsOneWidget);
    expect(find.text('00:02'), findsOneWidget);

    // Tap day card to open Daily Log Detail bottom sheet
    await tester.tap(find.text('Mon, 28 Dec, 2026'));
    await tester.pumpAndSettle();
    expect(find.text('Daily Log Detail'), findsOneWidget);
    await tester.tap(find.text('Close'));
    await tester.pumpAndSettle();

    // Switch to Calendar View
    await tester.tap(find.text('Calendar View'));
    await tester.pumpAndSettle();
    expect(find.text('SUN'), findsOneWidget);
    expect(find.text('LATE'), findsWidgets);
    expect(find.text('HD'), findsWidgets);
  });

  testWidgets('HomeShell bottom bar adapts by RBAC (Employees for Admin vs More for Employee)',
      (WidgetTester tester) async {
    await tester.pumpWidget(
      ChangeNotifierProvider<AuthProvider>.value(
        value: _StubAuthProvider(true),
        child: MaterialApp(
          theme: AppTheme.lightTheme,
          home: const HomeShell(),
        ),
      ),
    );
    await tester.pump();
    expect(find.text('Employees'), findsOneWidget);
    expect(find.text('More'), findsNothing);

    await tester.pumpWidget(
      ChangeNotifierProvider<AuthProvider>.value(
        value: _StubAuthProvider(false),
        child: MaterialApp(
          theme: AppTheme.lightTheme,
          home: const HomeShell(),
        ),
      ),
    );
    await tester.pump();
    expect(find.text('More'), findsOneWidget);
    expect(find.text('Employees'), findsNothing);
  });
}
