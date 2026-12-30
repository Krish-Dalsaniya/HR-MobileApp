import 'package:flutter/material.dart';
import '../config/api_config.dart';
import '../services/api_client.dart';

class AuthProvider extends ChangeNotifier {
  final ApiClient _api = ApiClient();

  Map<String, dynamic>? _user;
  bool _isLoading = false;
  bool _isInitialized = false;
  String? _error;

  Map<String, dynamic>? get user => _user;
  bool get isLoading => _isLoading;
  bool get isInitialized => _isInitialized;
  bool get isAuthenticated => _user != null;
  String? get error => _error;

  String get userName => _user?['full_name']?.toString() ?? _user?['email']?.toString() ?? 'Employee';
  String get userEmail => _user?['email']?.toString() ?? '';
  String get userRole => _user?['role_name']?.toString() ?? 'User';
  int? get employeeId => _user?['employee_id'] is int ? _user!['employee_id'] as int : null;

  bool get isHrOrAdmin {
    final role = userRole.toLowerCase();
    return role == 'admin' || role == 'superadmin' || role == 'hr';
  }

  Future<void> init() async {
    final token = await _api.getToken();
    if (token != null && token.isNotEmpty) {
      try {
        final data = await _api.get(ApiConfig.me);
        if (data is Map<String, dynamic>) {
          _user = data['user'] is Map<String, dynamic> ? data['user'] : data;
        }
      } catch (_) {
        await _api.clearToken();
        _user = null;
      }
    }
    _isInitialized = true;
    notifyListeners();
  }

  Future<bool> login(String email, String password, {String? serverUrl}) async {
    _isLoading = true;
    _error = null;
    notifyListeners();

    try {
      if (serverUrl != null && serverUrl.trim().isNotEmpty) {
        await _api.setBaseUrl(serverUrl.trim());
      }
      final data = await _api.post(
        ApiConfig.login,
        body: {
          'email': email.trim(),
          'password': password,
          'rememberMe': true,
        },
      );

      if (data is Map<String, dynamic>) {
        final token = data['accessToken']?.toString() ?? data['token']?.toString();
        if (token != null && token.isNotEmpty) {
          await _api.saveToken(token);
        }
        _user = data['user'] is Map<String, dynamic> ? data['user'] : data;
      }
      _isLoading = false;
      notifyListeners();
      return true;
    } catch (e) {
      _error = e.toString();
      _isLoading = false;
      notifyListeners();
      return false;
    }
  }

  Future<void> logout() async {
    try {
      await _api.post(ApiConfig.logout);
    } catch (_) {}
    await _api.clearToken();
    _user = null;
    notifyListeners();
  }
}
