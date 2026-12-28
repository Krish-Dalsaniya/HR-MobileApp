import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:provider/provider.dart';
import 'package:hr_mobile_app/main.dart';
import 'package:hr_mobile_app/providers/auth_provider.dart';

void main() {
  testWidgets('App renders loading or login screen', (WidgetTester tester) async {
    await tester.pumpWidget(
      ChangeNotifierProvider(
        create: (_) => AuthProvider(),
        child: const HrMobileApp(),
      ),
    );
    expect(find.byType(MaterialApp), findsOneWidget);
  });
}
