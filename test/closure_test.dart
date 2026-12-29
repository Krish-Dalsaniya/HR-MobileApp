import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hr_mobile_app/config/api_config.dart';
import 'package:hr_mobile_app/providers/auth_provider.dart';
import 'package:hr_mobile_app/screens/attendance_screen.dart';
import 'package:hr_mobile_app/screens/closures_screen.dart';
import 'package:hr_mobile_app/services/api_client.dart';
import 'package:hr_mobile_app/theme/app_theme.dart';
import 'package:provider/provider.dart';

class _FakeClosureApiClient extends ApiClient {
  Map<String, dynamic>? lastPostBody;
  String? lastPutUrl;
  Map<String, dynamic>? lastPutBody;

  @override
  Future<dynamic> get(
    String endpoint, {
    Map<String, String>? queryParams,
  }) async {
    if (endpoint == ApiConfig.pmsClosures) {
      return [
        {
          'closure_id': 10,
          'employee_id': 5,
          'employee_name': 'Aditya Gohil',
          'closure_date': '2026-12-28',
          'total_hours': 8,
          'status': 'Submitted',
          'created_at_ist': '2026-12-28 19:15:00',
          'items': [
            {
              'item_id': 101,
              'teamoffice_project_id': 12,
              'project_name': 'Crudex HRMS',
              'project_phase': 'Development',
              'task_description': '<p>Built mobile attendance module</p>',
              'hours_spent': 8,
            },
          ],
        },
        {
          'closure_id': 11,
          'employee_id': 6,
          'employee_name': 'Shalini',
          'closure_date': '2026-12-27',
          'total_hours': 6.5,
          'status': 'Approved',
          'created_at_ist': '2026-12-28 11:30:00',
          'items': [
            {
              'item_id': 102,
              'teamoffice_project_id': 15,
              'project_name': 'UI Revamp',
              'project_phase': 'Design',
              'task_description': '<p>Completed dashboard wireframes</p>',
              'hours_spent': 6.5,
            },
          ],
        },
      ];
    }
    if (endpoint == ApiConfig.pmsClosureMetrics) {
      return {
        'todaysClosures': 1,
        'totalClosures': 2,
        'pendingReview': 1,
        'approved': 1,
      };
    }
    if (endpoint == ApiConfig.pmsClosures ||
        endpoint == ApiConfig.pmsClosureById(10)) {
      return {
        'closure_id': 10,
        'employee_id': 5,
        'employee_name': 'Aditya Gohil',
        'closure_date': '2026-12-28',
        'total_hours': 8,
        'status': 'Submitted',
        'created_at_ist': '2026-12-28 19:15:00',
        'items': [
          {
            'item_id': 101,
            'teamoffice_project_id': 12,
            'project_name': 'Crudex HRMS',
            'project_phase': 'Development',
            'task_description': '<p>Built mobile attendance module</p>',
            'hours_spent': 8,
          },
        ],
      };
    }
    if (endpoint == ApiConfig.pmsProjects) {
      return [
        {'id': 12, 'project_name': 'Crudex HRMS', 'project_code': 'HR-01'},
      ];
    }
    return [];
  }

  @override
  Future<dynamic> post(String endpoint, {Map<String, dynamic>? body}) async {
    lastPostBody = body;
    return {'closure_id': 20};
  }

  @override
  Future<dynamic> put(String endpoint, {Map<String, dynamic>? body}) async {
    lastPutUrl = endpoint;
    lastPutBody = body;
    return {'ok': true};
  }
}

class _StubAdminAuth extends AuthProvider {
  @override
  bool get isHrOrAdmin => true;

  @override
  String get userName => 'Admin User';
}

void main() {
  testWidgets(
      'AttendanceScreen switches to Closure tab and supports details, approval, and Add Closure',
      (WidgetTester tester) async {
    tester.view.physicalSize = const Size(430, 920);
    tester.view.devicePixelRatio = 1.0;
    addTearDown(tester.view.resetPhysicalSize);

    final fakeApi = _FakeClosureApiClient();

    await tester.pumpWidget(
      ChangeNotifierProvider<AuthProvider>.value(
        value: _StubAdminAuth(),
        child: MaterialApp(
          theme: AppTheme.lightTheme,
          home: Scaffold(
            body: AttendanceScreen(
              apiClient: fakeApi,
              initialDate: DateTime(2026, 12, 29),
            ),
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();

    // Default sub-tab is Attendance Logs
    expect(find.text('Attendance Overview'), findsOneWidget);
    expect(find.text('Closure'), findsOneWidget);

    // Switch to Closure inside Attendance section
    await tester.tap(find.text('Closure'));
    await tester.pumpAndSettle();

    expect(find.text('Closure Management'), findsOneWidget);
    expect(find.text("Today's Closures"), findsOneWidget);
    expect(find.text('Total Closures'), findsOneWidget);
    expect(find.text('Pending Review'), findsOneWidget);
    expect(find.text('Aditya Gohil'), findsOneWidget);
    expect(find.text('Shalini'), findsOneWidget);
    expect(find.text('IN TIME'), findsOneWidget);
    expect(find.text('LATE (WAIVED 1/3)'), findsOneWidget);

    // Open Aditya Gohil closure details & Approve
    await tester.tap(find.text('Aditya Gohil'));
    await tester.pumpAndSettle();

    expect(find.text('Closure Details'), findsOneWidget);
    expect(find.text('Built mobile attendance module'), findsOneWidget);
    expect(find.text('Approve Closure'), findsOneWidget);

    await tester.tap(find.text('Approve Closure'));
    await tester.pumpAndSettle();
    expect(fakeApi.lastPutUrl, '/pms/closures/10');
    expect(fakeApi.lastPutBody, {'status': 'Approved'});

    // Open Add Closure form and submit a new closure
    await tester.tap(find.text('Add Closure'));
    await tester.pumpAndSettle();

    await tester.tap(find.text('Select Project...'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Crudex HRMS (HR-01)'));
    await tester.pumpAndSettle();

    await tester.enterText(
      find.widgetWithText(TextField, 'Task Description *'),
      'Tested mobile closure flow',
    );
    await tester.enterText(
      find.widgetWithText(TextField, 'Hours Spent *'),
      '4.5',
    );
    await tester.tap(find.text('Submit Closure'));
    await tester.pumpAndSettle();

    expect(fakeApi.lastPostBody?['status'], 'Submitted');
    final items = fakeApi.lastPostBody?['items'] as List?;
    expect(items?.first['project_id'], 'to:12');
    expect(items?.first['hours_spent'], 4.5);
  });

  testWidgets('ClosuresScreen renders standalone cleanly', (WidgetTester tester) async {
    tester.view.physicalSize = const Size(430, 920);
    tester.view.devicePixelRatio = 1.0;
    addTearDown(tester.view.resetPhysicalSize);

    await tester.pumpWidget(
      ChangeNotifierProvider<AuthProvider>.value(
        value: _StubAdminAuth(),
        child: MaterialApp(
          theme: AppTheme.lightTheme,
          home: Scaffold(
            body: ClosuresScreen(
              apiClient: _FakeClosureApiClient(),
              initialDate: DateTime(2026, 12, 29),
            ),
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.text('Closure Management'), findsOneWidget);
    expect(find.text('8 hrs'), findsOneWidget);
    expect(find.text('6.5 hrs'), findsOneWidget);
  });
}
