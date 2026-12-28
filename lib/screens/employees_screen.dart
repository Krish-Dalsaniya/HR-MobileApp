import 'package:flutter/material.dart';
import '../config/api_config.dart';
import '../services/api_client.dart';
import '../theme/app_theme.dart';

class EmployeesScreen extends StatefulWidget {
  const EmployeesScreen({super.key});

  @override
  State<EmployeesScreen> createState() => _EmployeesScreenState();
}

class _EmployeesScreenState extends State<EmployeesScreen> {
  final ApiClient _api = ApiClient();
  List<Map<String, dynamic>> _employees = [];
  String _search = '';
  String? _selectedDept;
  bool _isLoading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _loadEmployees();
  }

  Future<void> _loadEmployees() async {
    setState(() {
      _isLoading = true;
      _error = null;
    });
    try {
      final data = await _api.get(ApiConfig.employees);
      final list = data is List
          ? data.whereType<Map<String, dynamic>>().toList()
          : (data is Map && data['employees'] is List
              ? (data['employees'] as List)
                  .whereType<Map<String, dynamic>>()
                  .toList()
              : <Map<String, dynamic>>[]);
      if (mounted) {
        setState(() {
          _employees = list;
          _isLoading = false;
        });
      }
    } catch (e) {
      if (mounted) {
        setState(() {
          _error = e.toString();
          _isLoading = false;
        });
      }
    }
  }

  String _initials(String name) {
    final parts =
        name.trim().split(RegExp(r'\s+')).where((p) => p.isNotEmpty).toList();
    if (parts.isEmpty) return 'E';
    if (parts.length == 1) return parts[0][0].toUpperCase();
    return '${parts[0][0]}${parts[1][0]}'.toUpperCase();
  }

  void _showEmployeeProfile(Map<String, dynamic> emp) {
    final name =
        emp['full_name']?.toString() ?? emp['name']?.toString() ?? 'Employee';
    final code = emp['empcode']?.toString() ??
        emp['employee_code']?.toString() ??
        emp['code']?.toString() ??
        '-';
    final role = emp['designation_name']?.toString() ??
        emp['designation']?.toString() ??
        '-';
    final dept = emp['department_name']?.toString() ??
        emp['department']?.toString() ??
        '-';
    final company = emp['company_name']?.toString() ??
        emp['company']?.toString() ??
        '-';
    final email = emp['email']?.toString() ?? '-';
    final phone =
        emp['phone']?.toString() ?? emp['mobile']?.toString() ?? '-';

    showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      backgroundColor: Colors.transparent,
      builder: (ctx) => Container(
        decoration: const BoxDecoration(
          color: Colors.white,
          borderRadius: BorderRadius.vertical(top: Radius.circular(24)),
        ),
        padding: const EdgeInsets.fromLTRB(20, 10, 20, 24),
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
              CircleAvatar(
                radius: 32,
                backgroundColor: const Color(0xFFDBEAFE),
                child: Text(
                  _initials(name),
                  style: const TextStyle(
                    fontSize: 20,
                    fontWeight: FontWeight.w800,
                    color: AppTheme.primaryColor,
                  ),
                ),
              ),
              const SizedBox(height: 12),
              Text(
                name,
                style: const TextStyle(
                  fontSize: 19,
                  fontWeight: FontWeight.w800,
                  color: AppTheme.textPrimary,
                ),
              ),
              const SizedBox(height: 2),
              Text(
                '$role • $dept',
                style: const TextStyle(
                  fontSize: 13,
                  color: AppTheme.textSecondary,
                ),
              ),
              const SizedBox(height: 16),
              Container(
                decoration: BoxDecoration(
                  color: const Color(0xFFF8FAFC),
                  borderRadius: BorderRadius.circular(16),
                  border: Border.all(color: AppTheme.borderColor),
                ),
                child: Column(
                  children: [
                    _ProfileRow(
                      icon: Icons.badge_outlined,
                      label: 'Employee Code',
                      value: code,
                    ),
                    const Divider(height: 1, indent: 14, endIndent: 14),
                    _ProfileRow(
                      icon: Icons.business_outlined,
                      label: 'Company',
                      value: company,
                    ),
                    const Divider(height: 1, indent: 14, endIndent: 14),
                    _ProfileRow(
                      icon: Icons.email_outlined,
                      label: 'Email',
                      value: email,
                    ),
                    const Divider(height: 1, indent: 14, endIndent: 14),
                    _ProfileRow(
                      icon: Icons.phone_outlined,
                      label: 'Phone',
                      value: phone,
                    ),
                  ],
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final departments = _employees
        .map((e) =>
            (e['department_name'] ?? e['department'] ?? '').toString().trim())
        .where((d) => d.isNotEmpty)
        .toSet()
        .toList()
      ..sort();

    final filtered = _employees.where((emp) {
      final name =
          (emp['full_name'] ?? emp['name'] ?? '').toString().toLowerCase();
      final dept = (emp['department_name'] ?? emp['department'] ?? '').toString();
      final code =
          (emp['empcode'] ?? emp['employee_code'] ?? emp['code'] ?? '')
              .toString()
              .toLowerCase();
      if (_selectedDept != null && dept != _selectedDept) return false;
      final q = _search.trim().toLowerCase();
      if (q.isEmpty) return true;
      return name.contains(q) ||
          dept.toLowerCase().contains(q) ||
          code.contains(q);
    }).toList();

    return Column(
      children: [
        Padding(
          padding: const EdgeInsets.fromLTRB(16, 12, 16, 8),
          child: TextField(
            decoration: InputDecoration(
              hintText: 'Search employees, code, or department...',
              prefixIcon: const Icon(Icons.search_rounded),
              fillColor: Colors.white,
              border: OutlineInputBorder(
                borderRadius: BorderRadius.circular(14),
                borderSide: const BorderSide(color: AppTheme.borderColor),
              ),
              enabledBorder: OutlineInputBorder(
                borderRadius: BorderRadius.circular(14),
                borderSide: const BorderSide(color: AppTheme.borderColor),
              ),
            ),
            onChanged: (v) => setState(() => _search = v),
          ),
        ),
        if (departments.isNotEmpty)
          SizedBox(
            height: 40,
            child: ListView(
              scrollDirection: Axis.horizontal,
              padding: const EdgeInsets.symmetric(horizontal: 16),
              children: [
                _DeptChip(
                  label: 'All (${_employees.length})',
                  active: _selectedDept == null,
                  onTap: () => setState(() => _selectedDept = null),
                ),
                ...departments.map(
                  (d) => Padding(
                    padding: const EdgeInsets.only(left: 8),
                    child: _DeptChip(
                      label: d,
                      active: _selectedDept == d,
                      onTap: () => setState(() => _selectedDept = d),
                    ),
                  ),
                ),
              ],
            ),
          ),
        const SizedBox(height: 6),
        Expanded(
          child: RefreshIndicator(
            onRefresh: _loadEmployees,
            child: _isLoading
                ? const Center(child: CircularProgressIndicator())
                : _error != null
                    ? ListView(
                        padding: const EdgeInsets.all(16),
                        children: [Text('Error: $_error')],
                      )
                    : filtered.isEmpty
                        ? ListView(
                            padding: const EdgeInsets.all(24),
                            children: const [
                              Center(
                                child: Text(
                                  'No employees found',
                                  style: TextStyle(color: AppTheme.textSecondary),
                                ),
                              ),
                            ],
                          )
                        : ListView.builder(
                            padding: const EdgeInsets.fromLTRB(16, 4, 16, 24),
                            itemCount: filtered.length,
                            itemBuilder: (ctx, i) {
                              final emp = filtered[i];
                              final name = emp['full_name']?.toString() ??
                                  emp['name']?.toString() ??
                                  'Employee';
                              final role = emp['designation_name']?.toString() ??
                                  emp['designation']?.toString() ??
                                  '';
                              final dept = emp['department_name']?.toString() ??
                                  emp['department']?.toString() ??
                                  '';
                              final code = emp['empcode']?.toString() ??
                                  emp['employee_code']?.toString() ??
                                  emp['code']?.toString() ??
                                  '';
                              return Padding(
                                padding: const EdgeInsets.only(bottom: 10),
                                child: Material(
                                  color: Colors.white,
                                  borderRadius: BorderRadius.circular(16),
                                  child: InkWell(
                                    onTap: () => _showEmployeeProfile(emp),
                                    borderRadius: BorderRadius.circular(16),
                                    child: Container(
                                      padding: const EdgeInsets.all(14),
                                      decoration: BoxDecoration(
                                        borderRadius: BorderRadius.circular(16),
                                        border: Border.all(
                                            color: AppTheme.borderColor),
                                      ),
                                      child: Row(
                                        children: [
                                          CircleAvatar(
                                            radius: 21,
                                            backgroundColor:
                                                const Color(0xFFDBEAFE),
                                            child: Text(
                                              _initials(name),
                                              style: const TextStyle(
                                                fontSize: 13,
                                                fontWeight: FontWeight.w800,
                                                color: AppTheme.primaryColor,
                                              ),
                                            ),
                                          ),
                                          const SizedBox(width: 12),
                                          Expanded(
                                            child: Column(
                                              crossAxisAlignment:
                                                  CrossAxisAlignment.start,
                                              children: [
                                                Text(
                                                  name,
                                                  maxLines: 1,
                                                  overflow:
                                                      TextOverflow.ellipsis,
                                                  style: const TextStyle(
                                                    fontSize: 15,
                                                    fontWeight: FontWeight.w700,
                                                    color: AppTheme.textPrimary,
                                                  ),
                                                ),
                                                const SizedBox(height: 2),
                                                Text(
                                                  [role, dept]
                                                      .where(
                                                          (s) => s.isNotEmpty)
                                                      .join(' • '),
                                                  maxLines: 1,
                                                  overflow:
                                                      TextOverflow.ellipsis,
                                                  style: const TextStyle(
                                                    fontSize: 12.5,
                                                    color:
                                                        AppTheme.textSecondary,
                                                  ),
                                                ),
                                              ],
                                            ),
                                          ),
                                          if (code.isNotEmpty)
                                            Container(
                                              padding:
                                                  const EdgeInsets.symmetric(
                                                horizontal: 8,
                                                vertical: 3,
                                              ),
                                              decoration: BoxDecoration(
                                                color: const Color(0xFFF1F5F9),
                                                borderRadius:
                                                    BorderRadius.circular(8),
                                              ),
                                              child: Text(
                                                '#$code',
                                                style: const TextStyle(
                                                  fontSize: 11,
                                                  fontWeight: FontWeight.w700,
                                                  color: AppTheme.textSecondary,
                                                ),
                                              ),
                                            ),
                                          const SizedBox(width: 4),
                                          const Icon(
                                            Icons.chevron_right_rounded,
                                            size: 20,
                                            color: Color(0xFF94A3B8),
                                          ),
                                        ],
                                      ),
                                    ),
                                  ),
                                ),
                              );
                            },
                          ),
          ),
        ),
      ],
    );
  }
}

class _DeptChip extends StatelessWidget {
  final String label;
  final bool active;
  final VoidCallback onTap;

  const _DeptChip({
    required this.label,
    required this.active,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(20),
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 8),
        decoration: BoxDecoration(
          color: active ? const Color(0xFF334155) : Colors.white,
          borderRadius: BorderRadius.circular(20),
          border: Border.all(
            color: active ? const Color(0xFF334155) : AppTheme.borderColor,
          ),
        ),
        child: Text(
          label,
          style: TextStyle(
            fontSize: 12.5,
            fontWeight: FontWeight.w700,
            color: active ? Colors.white : AppTheme.textPrimary,
          ),
        ),
      ),
    );
  }
}

class _ProfileRow extends StatelessWidget {
  final IconData icon;
  final String label;
  final String value;

  const _ProfileRow({
    required this.icon,
    required this.label,
    required this.value,
  });

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
      child: Row(
        children: [
          Icon(icon, size: 18, color: AppTheme.textSecondary),
          const SizedBox(width: 12),
          Expanded(
            child: Text(
              label,
              style: const TextStyle(
                fontSize: 13.5,
                color: AppTheme.textSecondary,
              ),
            ),
          ),
          Text(
            value,
            style: const TextStyle(
              fontSize: 13.5,
              fontWeight: FontWeight.w700,
              color: AppTheme.textPrimary,
            ),
          ),
        ],
      ),
    );
  }
}
