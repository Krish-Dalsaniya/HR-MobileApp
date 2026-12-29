import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../providers/auth_provider.dart';
import '../theme/app_theme.dart';
import 'closures_screen.dart';
import 'employees_screen.dart';
import 'holidays_screen.dart';
import 'leaves_screen.dart';
import 'payroll_screen.dart';
import 'regularization_screen.dart';

class MoreScreen extends StatelessWidget {
  const MoreScreen({super.key});

  void _openPage(BuildContext context, String title, Widget page) {
    Navigator.of(context).push(
      MaterialPageRoute(
        builder: (_) => Scaffold(
          appBar: AppBar(title: Text(title)),
          body: page,
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final auth = context.watch<AuthProvider>();

    return ListView(
      padding: const EdgeInsets.all(16),
      children: [
        Card(
          child: ListTile(
            contentPadding: const EdgeInsets.all(16),
            leading: CircleAvatar(
              radius: 24,
              backgroundColor: AppTheme.primaryColor.withValues(alpha: 0.12),
              child: Text(
                auth.userName.isNotEmpty ? auth.userName[0].toUpperCase() : 'U',
                style: const TextStyle(
                  fontSize: 18,
                  fontWeight: FontWeight.bold,
                  color: AppTheme.primaryColor,
                ),
              ),
            ),
            title: Text(
              auth.userName,
              style: const TextStyle(fontWeight: FontWeight.w700),
            ),
            subtitle: Text(auth.userRole),
          ),
        ),
        const SizedBox(height: 16),
        const Text(
          'HR Modules',
          style: TextStyle(
            fontSize: 13,
            fontWeight: FontWeight.w700,
            color: AppTheme.textSecondary,
          ),
        ),
        const SizedBox(height: 8),
        Card(
          child: Column(
            children: [
              ListTile(
                leading: const Icon(Icons.event_note_rounded, color: Color(0xFFE11D48)),
                title: const Text('Leave Management'),
                subtitle: const Text('Apply for leave & view leave history'),
                trailing: const Icon(Icons.chevron_right),
                onTap: () => _openPage(context, 'Leave Management', const LeavesScreen()),
              ),
              const Divider(height: 1),
              ListTile(
                leading: const Icon(Icons.fact_check_outlined, color: Color(0xFF4F46E5)),
                title: const Text('Regularization & Permission'),
                subtitle: const Text('On Duty, Waiver, Regularization & Out of Office'),
                trailing: const Icon(Icons.chevron_right),
                onTap: () => _openPage(
                  context,
                  'Regularization & Permission',
                  const RegularizationScreen(),
                ),
              ),
              const Divider(height: 1),
              ListTile(
                leading: const Icon(Icons.calendar_month_rounded, color: Color(0xFF4F46E5)),
                title: const Text('Company Holidays'),
                subtitle: const Text('View & manage official holiday roaster'),
                trailing: const Icon(Icons.chevron_right),
                onTap: () => _openPage(
                  context,
                  'Company Holidays',
                  const HolidaysScreen(),
                ),
              ),
              const Divider(height: 1),
              ListTile(
                leading: const Icon(Icons.check_box_outlined, color: Color(0xFF059669)),
                title: const Text('Closure Management'),
                subtitle: const Text('Daily work reporting & closure tracking'),
                trailing: const Icon(Icons.chevron_right),
                onTap: () => _openPage(
                  context,
                  'Closure Management',
                  const ClosuresScreen(),
                ),
              ),
              if (auth.isHrOrAdmin) ...[
                const Divider(height: 1),
                ListTile(
                  leading: const Icon(Icons.people_rounded, color: Color(0xFF2563EB)),
                  title: const Text('Employee Directory'),
                  subtitle: const Text('Search employees & departments'),
                  trailing: const Icon(Icons.chevron_right),
                  onTap: () => _openPage(context, 'Employee Directory', const EmployeesScreen()),
                ),
              ],
              const Divider(height: 1),
              ListTile(
                leading: const Icon(Icons.receipt_long_rounded, color: Color(0xFF059669)),
                title: const Text('Payroll & Payslips'),
                subtitle: const Text('View monthly payroll summaries'),
                trailing: const Icon(Icons.chevron_right),
                onTap: () => _openPage(context, 'Payroll & Payslips', const PayrollScreen()),
              ),
            ],
          ),
        ),
        const SizedBox(height: 20),
        Card(
          child: ListTile(
            leading: Icon(Icons.logout_rounded, color: Colors.red.shade600),
            title: Text(
              'Sign Out',
              style: TextStyle(
                color: Colors.red.shade600,
                fontWeight: FontWeight.w600,
              ),
            ),
            onTap: () => context.read<AuthProvider>().logout(),
          ),
        ),
      ],
    );
  }
}
