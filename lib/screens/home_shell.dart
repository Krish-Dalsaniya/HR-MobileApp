import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../providers/auth_provider.dart';
import '../theme/app_theme.dart';
import 'attendance_screen.dart';
import 'dashboard_screen.dart';
import 'employees_screen.dart';
import 'leaves_screen.dart';
import 'more_screen.dart';
import 'payroll_screen.dart';

class HomeShell extends StatefulWidget {
  const HomeShell({super.key});

  @override
  State<HomeShell> createState() => _HomeShellState();
}

class _HomeShellState extends State<HomeShell> {
  int _currentIndex = 0;
  int _alertCount = 0;

  List<String> _titlesFor(bool isHrOrAdmin) => [
        'HR',
        'Attendance',
        'Leaves',
        isHrOrAdmin ? 'Employees' : 'More',
      ];

  void _openSubPage(String title, Widget page) {
    Navigator.of(context).push(
      MaterialPageRoute(
        builder: (_) => Scaffold(
          appBar: AppBar(title: Text(title)),
          body: page,
        ),
      ),
    );
  }

  void _openCenterMenuSheet() {
    final auth = context.read<AuthProvider>();
    showModalBottomSheet(
      context: context,
      isScrollControlled: true,
      backgroundColor: Colors.transparent,
      builder: (ctx) {
        return Container(
          decoration: const BoxDecoration(
            color: Colors.white,
            borderRadius: BorderRadius.vertical(top: Radius.circular(24)),
          ),
          padding: const EdgeInsets.fromLTRB(20, 12, 20, 28),
          child: SafeArea(
            top: false,
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                Container(
                  width: 40,
                  height: 4,
                  decoration: BoxDecoration(
                    color: const Color(0xFFCBD5E1),
                    borderRadius: BorderRadius.circular(2),
                  ),
                ),
                const SizedBox(height: 16),
                Row(
                  children: [
                    Container(
                      padding: const EdgeInsets.all(8),
                      decoration: BoxDecoration(
                        color: const Color(0xFFFEE2E2),
                        borderRadius: BorderRadius.circular(10),
                      ),
                      child: const _RedBentoIcon(size: 20),
                    ),
                    const SizedBox(width: 12),
                    const Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            'HR Modules & Settings',
                            style: TextStyle(
                              fontSize: 16,
                              fontWeight: FontWeight.w800,
                              color: AppTheme.textPrimary,
                            ),
                          ),
                          Text(
                            'Quick access to all HR tools',
                            style: TextStyle(
                              fontSize: 12,
                              color: AppTheme.textSecondary,
                            ),
                          ),
                        ],
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 18),
                GridView.count(
                  crossAxisCount: 3,
                  shrinkWrap: true,
                  physics: const NeverScrollableScrollPhysics(),
                  mainAxisSpacing: 12,
                  crossAxisSpacing: 12,
                  childAspectRatio: 1.05,
                  children: [
                    _QuickMenuTile(
                      icon: Icons.event_note_rounded,
                      label: 'Leaves',
                      color: const Color(0xFFE11D48),
                      bg: const Color(0xFFFFF1F2),
                      onTap: () {
                        Navigator.pop(ctx);
                        setState(() => _currentIndex = 2);
                      },
                    ),
                    if (auth.isHrOrAdmin)
                      _QuickMenuTile(
                        icon: Icons.group_add_rounded,
                        label: 'On-Board',
                        color: const Color(0xFF059669),
                        bg: const Color(0xFFECFDF5),
                        onTap: () {
                          Navigator.pop(ctx);
                          _openSubPage(
                            'Employee Directory',
                            const EmployeesScreen(),
                          );
                        },
                      ),
                    _QuickMenuTile(
                      icon: Icons.payments_rounded,
                      label: 'Pay-Roll',
                      color: const Color(0xFF2563EB),
                      bg: const Color(0xFFEFF6FF),
                      onTap: () {
                        Navigator.pop(ctx);
                        _openSubPage('Pay-Roll', const PayrollScreen());
                      },
                    ),
                    if (auth.isHrOrAdmin)
                      _QuickMenuTile(
                        icon: Icons.person_search_rounded,
                        label: 'Recruitment',
                        color: const Color(0xFF7C3AED),
                        bg: const Color(0xFFF5F3FF),
                        onTap: () {
                          Navigator.pop(ctx);
                          _openSubPage('Recruitment', const EmployeesScreen());
                        },
                      ),
                    _QuickMenuTile(
                      icon: Icons.school_rounded,
                      label: 'LMS',
                      color: const Color(0xFFD97706),
                      bg: const Color(0xFFFFFBEB),
                      onTap: () {
                        Navigator.pop(ctx);
                        ScaffoldMessenger.of(context).showSnackBar(
                          const SnackBar(
                              content: Text('LMS module synced with HR portal')),
                        );
                      },
                    ),
                    _QuickMenuTile(
                      icon: Icons.access_time_filled_rounded,
                      label: 'Attendance',
                      color: const Color(0xFF0D9488),
                      bg: const Color(0xFFF0FDFA),
                      onTap: () {
                        Navigator.pop(ctx);
                        setState(() => _currentIndex = 1);
                      },
                    ),
                  ],
                ),
                const SizedBox(height: 16),
                const Divider(height: 1),
                const SizedBox(height: 8),
                ListTile(
                  shape: RoundedRectangleBorder(
                      borderRadius: BorderRadius.circular(12)),
                  leading: Icon(Icons.logout_rounded, color: Colors.red.shade600),
                  title: Text(
                    'Sign Out (${auth.userName})',
                    style: TextStyle(
                      color: Colors.red.shade600,
                      fontWeight: FontWeight.w600,
                    ),
                  ),
                  onTap: () {
                    Navigator.pop(ctx);
                    auth.logout();
                  },
                ),
              ],
            ),
          ),
        );
      },
    );
  }

  @override
  Widget build(BuildContext context) {
    final auth = context.watch<AuthProvider>();
    final isManager = auth.isHrOrAdmin;
    final titles = _titlesFor(isManager);

    final screens = [
      DashboardScreen(
        onAlertCountChanged: (count) {
          if (mounted && count != _alertCount) {
            setState(() => _alertCount = count);
          }
        },
        onOpenLeaves: () => setState(() => _currentIndex = 2),
        onOpenAttendance: () => setState(() => _currentIndex = 1),
      ),
      const AttendanceScreen(),
      const LeavesScreen(),
      isManager ? const EmployeesScreen() : const MoreScreen(),
    ];

    return Scaffold(
      appBar: AppBar(
        centerTitle: true,
        title: Text(
          titles[_currentIndex],
          style: const TextStyle(
            fontSize: 18,
            fontWeight: FontWeight.w800,
            color: Color(0xFF0F172A),
          ),
        ),
        actions: [
          Padding(
            padding: const EdgeInsets.only(right: 12),
            child: IconButton(
              tooltip: 'Pending Alerts',
              onPressed: () => setState(() => _currentIndex = 2),
              icon: Badge(
                isLabelVisible: _alertCount > 0,
                backgroundColor: const Color(0xFFEF4444),
                label: Text(
                  '$_alertCount',
                  style: const TextStyle(
                      fontSize: 10, fontWeight: FontWeight.bold),
                ),
                child: const Icon(Icons.notifications_none_rounded, size: 26),
              ),
            ),
          ),
        ],
      ),
      drawer: Drawer(
        child: SafeArea(
          child: Column(
            children: [
              UserAccountsDrawerHeader(
                decoration: const BoxDecoration(
                  gradient: LinearGradient(
                    colors: [Color(0xFF0F172A), Color(0xFF1E3A8A)],
                  ),
                ),
                accountName: Text(auth.userName),
                accountEmail: Text(auth.userRole),
                currentAccountPicture: CircleAvatar(
                  backgroundColor: Colors.white,
                  child: Text(
                    auth.userName.isNotEmpty
                        ? auth.userName[0].toUpperCase()
                        : 'U',
                    style: const TextStyle(
                      fontWeight: FontWeight.bold,
                      fontSize: 20,
                      color: Color(0xFF1E3A8A),
                    ),
                  ),
                ),
              ),
              ListTile(
                leading: const Icon(Icons.dashboard_rounded),
                title: const Text('Dashboard'),
                onTap: () {
                  Navigator.pop(context);
                  setState(() => _currentIndex = 0);
                },
              ),
              ListTile(
                leading: const Icon(Icons.access_time_rounded),
                title: const Text('Attendance'),
                onTap: () {
                  Navigator.pop(context);
                  setState(() => _currentIndex = 1);
                },
              ),
              ListTile(
                leading: const Icon(Icons.event_note_rounded),
                title: const Text('Leaves'),
                onTap: () {
                  Navigator.pop(context);
                  setState(() => _currentIndex = 2);
                },
              ),
              ListTile(
                leading: const Icon(Icons.receipt_long_rounded),
                title: const Text('Pay-Roll'),
                onTap: () {
                  Navigator.pop(context);
                  _openSubPage('Pay-Roll', const PayrollScreen());
                },
              ),
              if (isManager)
                ListTile(
                  leading: const Icon(Icons.people_rounded),
                  title: const Text('Employees'),
                  onTap: () {
                    Navigator.pop(context);
                    setState(() => _currentIndex = 3);
                  },
                ),
              const Spacer(),
              const Divider(height: 1),
              ListTile(
                leading: Icon(Icons.logout_rounded, color: Colors.red.shade600),
                title: Text('Sign Out',
                    style: TextStyle(color: Colors.red.shade600)),
                onTap: () {
                  Navigator.pop(context);
                  auth.logout();
                },
              ),
            ],
          ),
        ),
      ),
      body: screens[_currentIndex],
      bottomNavigationBar: _CustomFooterBar(
        currentIndex: _currentIndex,
        isHrOrAdmin: isManager,
        onSelectTab: (idx) => setState(() => _currentIndex = idx),
        onTapCenterMenu: _openCenterMenuSheet,
      ),
    );
  }
}

class _CustomFooterBar extends StatelessWidget {
  final int currentIndex;
  final bool isHrOrAdmin;
  final ValueChanged<int> onSelectTab;
  final VoidCallback onTapCenterMenu;

  const _CustomFooterBar({
    required this.currentIndex,
    required this.isHrOrAdmin,
    required this.onSelectTab,
    required this.onTapCenterMenu,
  });

  @override
  Widget build(BuildContext context) {
    final bottomInset = MediaQuery.of(context).padding.bottom;

    return SizedBox(
      height: 82 + bottomInset,
      child: Stack(
        clipBehavior: Clip.none,
        alignment: Alignment.bottomCenter,
        children: [
          // Main white curved bar
          Container(
            height: 66 + bottomInset,
            padding: EdgeInsets.only(bottom: bottomInset),
            decoration: BoxDecoration(
              color: Colors.white,
              borderRadius: const BorderRadius.vertical(top: Radius.circular(22)),
              boxShadow: [
                BoxShadow(
                  color: Colors.black.withValues(alpha: 0.07),
                  blurRadius: 16,
                  offset: const Offset(0, -4),
                ),
              ],
            ),
            child: Row(
              children: [
                Expanded(
                  child: _FooterTabItem(
                    icon: Icons.home_outlined,
                    activeIcon: Icons.home_rounded,
                    label: 'Dashboard',
                    isActive: currentIndex == 0,
                    onTap: () => onSelectTab(0),
                  ),
                ),
                Expanded(
                  child: _FooterTabItem(
                    icon: Icons.access_time_outlined,
                    activeIcon: Icons.access_time_filled,
                    label: 'Attendance',
                    isActive: currentIndex == 1,
                    onTap: () => onSelectTab(1),
                  ),
                ),
                const SizedBox(width: 76), // Space for center floating button
                Expanded(
                  child: _FooterTabItem(
                    icon: Icons.event_available_outlined,
                    activeIcon: Icons.event_available_rounded,
                    label: 'Leaves',
                    isActive: currentIndex == 2,
                    onTap: () => onSelectTab(2),
                  ),
                ),
                Expanded(
                  child: _FooterTabItem(
                    icon: isHrOrAdmin
                        ? Icons.people_outline_rounded
                        : Icons.grid_view_rounded,
                    activeIcon: isHrOrAdmin
                        ? Icons.people_rounded
                        : Icons.grid_view_rounded,
                    label: isHrOrAdmin ? 'Employees' : 'More',
                    isActive: currentIndex == 3,
                    onTap: () => onSelectTab(3),
                  ),
                ),
              ],
            ),
          ),

          // Center elevated circular button with soft halo & red grid icon
          Positioned(
            top: 0,
            child: GestureDetector(
              onTap: onTapCenterMenu,
              child: Container(
                width: 64,
                height: 64,
                decoration: BoxDecoration(
                  shape: BoxShape.circle,
                  color: const Color(0xFFF1F5F9),
                  border: Border.all(color: Colors.white, width: 4),
                  boxShadow: [
                    BoxShadow(
                      color: Colors.black.withValues(alpha: 0.12),
                      blurRadius: 12,
                      offset: const Offset(0, 4),
                    ),
                  ],
                ),
                child: const Center(
                  child: _RedBentoIcon(size: 28),
                ),
              ),
            ),
          ),
        ],
      ),
    );
  }
}

class _FooterTabItem extends StatelessWidget {
  final IconData icon;
  final IconData activeIcon;
  final String label;
  final bool isActive;
  final VoidCallback onTap;

  const _FooterTabItem({
    required this.icon,
    required this.activeIcon,
    required this.label,
    required this.isActive,
    required this.onTap,
  });

  static const _activeColor = Color(0xFF1E6F4E);
  static const _inactiveColor = Color(0xFF475569);

  @override
  Widget build(BuildContext context) {
    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(12),
      child: Column(
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          Icon(
            isActive ? activeIcon : icon,
            size: 23,
            color: isActive ? _activeColor : _inactiveColor,
          ),
          const SizedBox(height: 3),
          Text(
            label,
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
            style: TextStyle(
              fontSize: 11,
              fontWeight: isActive ? FontWeight.w700 : FontWeight.w500,
              color: isActive ? _activeColor : _inactiveColor,
            ),
          ),
          const SizedBox(height: 4),
          AnimatedContainer(
            duration: const Duration(milliseconds: 200),
            height: 3,
            width: isActive ? 30 : 0,
            decoration: BoxDecoration(
              color: _activeColor,
              borderRadius: BorderRadius.circular(2),
            ),
          ),
        ],
      ),
    );
  }
}

class _RedBentoIcon extends StatelessWidget {
  final double size;

  const _RedBentoIcon({this.size = 26});

  @override
  Widget build(BuildContext context) {
    const red = Color(0xFFEF231A);
    final gap = size * 0.11;
    final boxW = (size - gap) / 2;

    return SizedBox(
      width: size,
      height: size,
      child: Row(
        mainAxisAlignment: MainAxisAlignment.spaceBetween,
        children: [
          Column(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              Container(
                width: boxW,
                height: size * 0.36,
                decoration: BoxDecoration(
                  color: red,
                  borderRadius: BorderRadius.circular(3),
                ),
              ),
              Container(
                width: boxW,
                height: size * 0.52,
                decoration: BoxDecoration(
                  color: red,
                  borderRadius: BorderRadius.circular(3),
                ),
              ),
            ],
          ),
          Column(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              Container(
                width: boxW,
                height: size * 0.52,
                decoration: BoxDecoration(
                  color: red,
                  borderRadius: BorderRadius.circular(3),
                ),
              ),
              Container(
                width: boxW,
                height: size * 0.36,
                decoration: BoxDecoration(
                  color: red,
                  borderRadius: BorderRadius.circular(3),
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }
}

class _QuickMenuTile extends StatelessWidget {
  final IconData icon;
  final String label;
  final Color color;
  final Color bg;
  final VoidCallback onTap;

  const _QuickMenuTile({
    required this.icon,
    required this.label,
    required this.color,
    required this.bg,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(14),
      child: Container(
        decoration: BoxDecoration(
          color: const Color(0xFFF8FAFC),
          borderRadius: BorderRadius.circular(14),
          border: Border.all(color: const Color(0xFFE2E8F0)),
        ),
        padding: const EdgeInsets.all(10),
        child: Column(
          mainAxisAlignment: MainAxisAlignment.center,
          children: [
            Container(
              padding: const EdgeInsets.all(10),
              decoration: BoxDecoration(
                color: bg,
                shape: BoxShape.circle,
              ),
              child: Icon(icon, color: color, size: 22),
            ),
            const SizedBox(height: 8),
            Text(
              label,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: const TextStyle(
                fontSize: 12,
                fontWeight: FontWeight.w600,
                color: AppTheme.textPrimary,
              ),
            ),
          ],
        ),
      ),
    );
  }
}
