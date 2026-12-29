import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hr_mobile_app/config/api_config.dart';
import 'package:hr_mobile_app/providers/auth_provider.dart';
import 'package:hr_mobile_app/screens/holidays_screen.dart';
import 'package:hr_mobile_app/services/api_client.dart';
import 'package:hr_mobile_app/theme/app_theme.dart';
import 'package:provider/provider.dart';

class _FakeHolidayApiClient extends ApiClient {
  String? lastYearQuery;
  Map<String, dynamic>? lastPostBody;
  String? lastPutUrl;
  Map<String, dynamic>? lastPutBody;
  String? lastDeleteUrl;

  final List<Map<String, dynamic>> _items = [
    {
      'holiday_id': 1,
      'name': 'Republic Day',
      'date': '2026-01-26',
      'type': 'NATIONAL',
    },
    {
      'holiday_id': 2,
      'name': 'Holi',
      'date': '2026-03-04',
      'type': 'FESTIVAL',
    },
    {
      'holiday_id': 3,
      'name': 'Foundation Day',
      'date': '2026-08-10',
      'type': 'COMPANY',
    },
  ];

  @override
  Future<dynamic> get(
    String endpoint, {
    Map<String, String>? queryParams,
  }) async {
    if (endpoint == ApiConfig.holidays) {
      lastYearQuery = queryParams?['year'];
      if (lastYearQuery == '2025') {
        return [
          {
            'holiday_id': 9,
            'name': 'Christmas 2025',
            'date': '2025-12-25',
            'type': 'NATIONAL',
          },
        ];
      }
      return List<Map<String, dynamic>>.from(_items);
    }
    return [];
  }

  @override
  Future<dynamic> post(String endpoint, {Map<String, dynamic>? body}) async {
    lastPostBody = body;
    if (body != null) {
      _items.add({
        'holiday_id': 99,
        'name': body['name'],
        'date': body['date'],
        'type': body['type'],
      });
    }
    return {'ok': true};
  }

  @override
  Future<dynamic> put(String endpoint, {Map<String, dynamic>? body}) async {
    lastPutUrl = endpoint;
    lastPutBody = body;
    return {'ok': true};
  }

  @override
  Future<dynamic> delete(String endpoint) async {
    lastDeleteUrl = endpoint;
    _items.removeWhere((e) => endpoint.endsWith('/${e['holiday_id']}'));
    return {'ok': true};
  }
}

class _StubAdminAuth extends AuthProvider {
  @override
  bool get isHrOrAdmin => true;
}

class _StubEmployeeAuth extends AuthProvider {
  @override
  bool get isHrOrAdmin => false;
}

void main() {
  testWidgets(
      'HolidaysScreen displays monthly cards matching web-app and supports HR/Admin CRUD + year switch',
      (WidgetTester tester) async {
    tester.view.physicalSize = const Size(430, 920);
    tester.view.devicePixelRatio = 1.0;
    addTearDown(tester.view.resetPhysicalSize);

    final fakeApi = _FakeHolidayApiClient();

    await tester.pumpWidget(
      ChangeNotifierProvider<AuthProvider>.value(
        value: _StubAdminAuth(),
        child: MaterialApp(
          theme: AppTheme.lightTheme,
          home: Scaffold(
            body: HolidaysScreen(
              apiClient: fakeApi,
              initialYear: 2026,
            ),
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(fakeApi.lastYearQuery, '2026');
    expect(find.text('Company Holidays'), findsOneWidget);
    expect(find.text('JANUARY 2026'), findsOneWidget);
    expect(find.text('MARCH 2026'), findsOneWidget);
    expect(find.text('AUGUST 2026'), findsOneWidget);
    expect(find.text('Republic Day'), findsOneWidget);
    expect(find.text('Holi'), findsOneWidget);
    expect(find.text('Foundation Day'), findsOneWidget);
    expect(find.text('26'), findsOneWidget);
    expect(find.text('04'), findsOneWidget);
    expect(find.text('10'), findsOneWidget);

    // Add Holiday via modal sheet
    await tester.tap(find.text('Add Holiday'));
    await tester.pumpAndSettle();
    await tester.enterText(find.byType(TextField), 'Diwali');
    await tester.tap(find.widgetWithText(ChoiceChip, 'FESTIVAL'));
    await tester.pumpAndSettle();
    await tester.tap(find.widgetWithText(FilledButton, 'Add'));
    await tester.pumpAndSettle();

    expect(fakeApi.lastPostBody?['name'], 'Diwali');
    expect(fakeApi.lastPostBody?['type'], 'FESTIVAL');

    // Edit first holiday
    await tester.tap(find.byTooltip('Edit Holiday').first);
    await tester.pumpAndSettle();
    expect(find.text('Edit Holiday'), findsOneWidget);
    await tester.enterText(find.byType(TextField), 'Republic Day Updated');
    await tester.tap(find.widgetWithText(FilledButton, 'Update'));
    await tester.pumpAndSettle();

    expect(fakeApi.lastPutUrl, '/hr/holidays/1');
    expect(fakeApi.lastPutBody?['name'], 'Republic Day Updated');

    // Delete first holiday
    await tester.tap(find.byTooltip('Delete Holiday').first);
    await tester.pumpAndSettle();
    expect(find.text('Are you sure?'), findsOneWidget);
    await tester.tap(find.text('Yes, delete it!'));
    await tester.pumpAndSettle();

    expect(fakeApi.lastDeleteUrl, '/hr/holidays/1');

    // Switch year to 2025
    await tester.tap(find.text('2026'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('2025'));
    await tester.pumpAndSettle();

    expect(fakeApi.lastYearQuery, '2025');
    expect(find.text('DECEMBER 2025'), findsOneWidget);
    expect(find.text('Christmas 2025'), findsOneWidget);
  });

  testWidgets('HolidaysScreen non-admin is read-only without Add/Edit/Delete',
      (WidgetTester tester) async {
    tester.view.physicalSize = const Size(430, 920);
    tester.view.devicePixelRatio = 1.0;
    addTearDown(tester.view.resetPhysicalSize);

    final fakeApi = _FakeHolidayApiClient();

    await tester.pumpWidget(
      ChangeNotifierProvider<AuthProvider>.value(
        value: _StubEmployeeAuth(),
        child: MaterialApp(
          theme: AppTheme.lightTheme,
          home: Scaffold(
            body: HolidaysScreen(
              apiClient: fakeApi,
              initialYear: 2026,
            ),
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.text('Company Holidays'), findsOneWidget);
    expect(find.text('Republic Day'), findsOneWidget);
    expect(find.text('Add Holiday'), findsNothing);
    expect(find.byTooltip('Edit Holiday'), findsNothing);
    expect(find.byTooltip('Delete Holiday'), findsNothing);
  });
}
