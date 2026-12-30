import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hr_mobile_app/config/api_config.dart';
import 'package:hr_mobile_app/providers/auth_provider.dart';
import 'package:hr_mobile_app/screens/regularization_screen.dart';
import 'package:hr_mobile_app/services/api_client.dart';
import 'package:hr_mobile_app/theme/app_theme.dart';
import 'package:provider/provider.dart';

class _FakeRegApiClient extends ApiClient {
  String? lastPatchUrl;
  Map<String, dynamic>? lastPatchBody;

  @override
  Future<dynamic> get(
    String endpoint, {
    Map<String, String>? queryParams,
  }) async {
    if (endpoint == ApiConfig.regularizations ||
        endpoint == ApiConfig.myRegularizations) {
      return [
        {
          'id': 1,
          'employee_name': 'Aditya Gohil',
          'employee_email': 'aditya@company.com',
          'request_type': 'On Duty',
          'request_date': '2026-11-05',
          'end_date': '2026-11-06',
          'time_from': '13:00',
          'time_to': '19:40',
          'reason': 'Going to Leepra for the Production.',
          'status': 'Pending',
          'created_at': '2026-12-25',
        },
        {
          'id': 2,
          'employee_name': 'Krish Dalsaniya',
          'request_type': 'Waiver',
          'request_date': '2026-12-19',
          'time_from': '16:00',
          'time_to': '18:30',
          'reason': 'Going Home',
          'status': 'Approved',
          'created_at': '2026-12-18',
        },
        {
          'id': 3,
          'employee_name': 'Shalini',
          'request_type': 'Out of Office',
          'request_date': '2026-12-22',
          'time_from': '10:00',
          'time_to': '12:00',
          'reason': 'Client site visit',
          'assigned_by': 'Admin User',
          'status': 'Pending',
          'created_at': '2026-12-22',
        },
      ];
    }
    return [];
  }

  @override
  Future<dynamic> patch(String endpoint, {Map<String, dynamic>? body}) async {
    lastPatchUrl = endpoint;
    lastPatchBody = body;
    return {'ok': true};
  }
}

class _StubAdminAuth extends AuthProvider {
  @override
  bool get isHrOrAdmin => true;

  @override
  String get userName => 'Admin User';

  @override
  String get userRole => 'Admin';
}

void main() {
  testWidgets(
      'RegularizationScreen handles On Duty, Waiver, Out of Office details and Apply form differences',
      (WidgetTester tester) async {
    tester.view.physicalSize = const Size(430, 920);
    tester.view.devicePixelRatio = 1.0;
    addTearDown(tester.view.resetPhysicalSize);

    final fakeApi = _FakeRegApiClient();

    await tester.pumpWidget(
      ChangeNotifierProvider<AuthProvider>.value(
        value: _StubAdminAuth(),
        child: MaterialApp(
          theme: AppTheme.lightTheme,
          home: Scaffold(
            body: RegularizationScreen(
              apiClient: fakeApi,
              initialDate: DateTime(2026, 12, 29),
            ),
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.text('Regularization & Permission'), findsOneWidget);
    // Top Team / My Requests toggle should be removed
    expect(find.text('Team'), findsNothing);
    expect(find.text('My Requests'), findsNothing);

    // On Team Requests tab: On Duty & Waiver visible, Out of Office hidden
    expect(find.text('Aditya Gohil'), findsOneWidget);
    expect(find.text('Krish Dalsaniya'), findsOneWidget);
    expect(find.text('Shalini'), findsNothing);
    expect(find.text('6h 40m'), findsOneWidget);
    expect(find.text('2h 30m'), findsOneWidget);

    // Open Apply Request from Team Requests -> Out of Office option is NOT visible
    await tester.tap(find.text('Apply Request'));
    await tester.pumpAndSettle();
    expect(find.text('On Duty'), findsWidgets);
    expect(find.text('Waiver'), findsWidgets);
    expect(find.text('Regularization'), findsOneWidget);
    // Tab label 'Out of Office' is underneath the barrier, verify ChoiceChip does not exist inside sheet
    expect(find.widgetWithText(ChoiceChip, 'Out of Office'), findsNothing);
    expect(find.widgetWithText(ChoiceChip, 'On Duty'), findsOneWidget);
    expect(find.widgetWithText(ChoiceChip, 'Waiver'), findsOneWidget);
    expect(find.widgetWithText(ChoiceChip, 'Regularization'), findsOneWidget);
    await tester.tap(find.byIcon(Icons.close_rounded));
    await tester.pumpAndSettle();

    // Open On Duty details -> multi-day From Date & To Date + Accept/Reject
    await tester.tap(find.text('Aditya Gohil'));
    await tester.pumpAndSettle();
    expect(find.text('Request Details'), findsOneWidget);
    expect(find.text('From Date'), findsOneWidget);
    expect(find.text('To Date'), findsOneWidget);
    expect(find.text('Accept'), findsOneWidget);
    expect(find.text('Reject'), findsOneWidget);

    await tester.tap(find.text('Accept'));
    await tester.pumpAndSettle();
    expect(fakeApi.lastPatchUrl, '/hr/regularizations/1/status');
    expect(fakeApi.lastPatchBody?['status'], 'Approved');

    // Switch to Out of Office tab -> On Duty / Waiver items hidden
    await tester.tap(find.text('Out of Office'));
    await tester.pumpAndSettle();
    expect(find.text('Shalini'), findsOneWidget);
    expect(find.text('Aditya Gohil'), findsNothing);
    expect(find.text('Krish Dalsaniya'), findsNothing);
    expect(find.text('Purpose: Client site visit • By Admin User'), findsOneWidget);

    // Open Out of Office details -> shows Purpose & Assigned By, no Accept/Reject
    await tester.tap(find.text('Shalini'));
    await tester.pumpAndSettle();
    expect(find.text('Purpose'), findsOneWidget);
    expect(find.text('Assigned By'), findsOneWidget);
    expect(find.text('Accept'), findsNothing);
    await tester.tap(find.byIcon(Icons.close_rounded));
    await tester.pumpAndSettle();

    // Open Apply sheet from Out of Office tab -> ONLY Out of Office shown; On Duty/Waiver/Regularization hidden
    await tester.tap(find.text('Apply Request'));
    await tester.pumpAndSettle();
    expect(find.widgetWithText(ChoiceChip, 'Out of Office'), findsOneWidget);
    expect(find.widgetWithText(ChoiceChip, 'On Duty'), findsNothing);
    expect(find.widgetWithText(ChoiceChip, 'Waiver'), findsNothing);
    expect(find.widgetWithText(ChoiceChip, 'Regularization'), findsNothing);
    expect(find.text('Purpose *'), findsOneWidget);
    expect(find.text('Assigned By'), findsOneWidget);
    expect(find.text('Start Destination *'), findsOneWidget);
    expect(find.text('Final Destination *'), findsOneWidget);
    expect(find.text('Date'), findsNothing);
    expect(find.text('From Date'), findsNothing);
  });
}
