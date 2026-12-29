import 'dart:convert';
import 'package:flutter/foundation.dart' show kDebugMode, kIsWeb;
import 'package:http/http.dart' as http;
import 'package:shared_preferences/shared_preferences.dart';
import '../config/api_config.dart';

class ApiException implements Exception {
  final String message;
  final int? statusCode;

  ApiException(this.message, [this.statusCode]);

  @override
  String toString() => message;
}

class ApiClient {
  static const _tokenKey = 'hr_access_token';
  static const _refreshTokenKey = 'hr_refresh_token';
  static const _baseUrlKey = 'hr_base_url';
  static String? _cachedToken;
  static String? _cachedRefreshToken;
  static Future<bool>? _refreshFuture;

  Future<String> getBaseUrl() async {
    final prefs = await SharedPreferences.getInstance();
    final saved = prefs.getString(_baseUrlKey);
    if (saved == null || saved.isEmpty) {
      return ApiConfig.defaultBaseUrl;
    }
    // Prevent stale cached URLs from overriding debug (local) vs release (server) defaults
    final isLocalSaved =
        saved.contains('localhost') || saved.contains('10.0.2.2');
    if (kDebugMode && !isLocalSaved) {
      return ApiConfig.defaultBaseUrl;
    }
    if (!kDebugMode && isLocalSaved) {
      return ApiConfig.defaultBaseUrl;
    }
    // Upgrade stale http://internal.crudexcontrols.com to https:// to avoid redirect stripping Authorization
    if (saved.startsWith('http://internal.crudexcontrols.com')) {
      final upgraded = saved.replaceFirst('http://', 'https://');
      await prefs.setString(_baseUrlKey, upgraded);
      return upgraded;
    }
    return saved;
  }

  Future<void> setBaseUrl(String url) async {
    final prefs = await SharedPreferences.getInstance();
    var normalized = url.endsWith('/') ? url.substring(0, url.length - 1) : url;
    if (normalized.startsWith('http://internal.crudexcontrols.com')) {
      normalized = normalized.replaceFirst('http://', 'https://');
    }
    await prefs.setString(_baseUrlKey, normalized);
  }

  Future<String?> getToken() async {
    if (_cachedToken != null && _cachedToken!.isNotEmpty) {
      return _cachedToken;
    }
    final prefs = await SharedPreferences.getInstance();
    _cachedToken = prefs.getString(_tokenKey);
    return _cachedToken;
  }

  Future<String?> getRefreshToken() async {
    if (_cachedRefreshToken != null && _cachedRefreshToken!.isNotEmpty) {
      return _cachedRefreshToken;
    }
    final prefs = await SharedPreferences.getInstance();
    _cachedRefreshToken = prefs.getString(_refreshTokenKey);
    return _cachedRefreshToken;
  }

  Future<void> saveToken(String token) async {
    _cachedToken = token;
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString(_tokenKey, token);
  }

  Future<void> saveRefreshToken(String token) async {
    _cachedRefreshToken = token;
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString(_refreshTokenKey, token);
  }

  Future<void> clearToken() async {
    _cachedToken = null;
    _cachedRefreshToken = null;
    final prefs = await SharedPreferences.getInstance();
    await prefs.remove(_tokenKey);
    await prefs.remove(_refreshTokenKey);
  }

  Future<Map<String, String>> _headers() async {
    final token = await getToken();
    final refreshToken = await getRefreshToken();
    final cookies = <String>[
      if (token != null && token.isNotEmpty) 'accessToken=$token',
      if (refreshToken != null && refreshToken.isNotEmpty)
        'refreshToken=$refreshToken',
    ];
    return {
      'Content-Type': 'application/json',
      'Accept': 'application/json',
      if (token != null && token.isNotEmpty) 'Authorization': 'Bearer $token',
      // Browsers forbid manual Cookie headers on Web, but mobile/desktop clients need it for cookie-auth backends.
      if (!kIsWeb && cookies.isNotEmpty) 'Cookie': cookies.join('; '),
    };
  }

  Future<void> _captureAuthTokens(http.Response response, dynamic decoded) async {
    if (decoded is Map<String, dynamic>) {
      final data = decoded['data'] is Map<String, dynamic>
          ? decoded['data'] as Map<String, dynamic>
          : decoded;
      final token = data['accessToken']?.toString() ??
          data['token']?.toString() ??
          data['access_token']?.toString();
      if (token != null && token.isNotEmpty) {
        await saveToken(token);
      }
    }

    final setCookie = response.headers['set-cookie'];
    if (setCookie != null && setCookie.isNotEmpty) {
      final accessMatch =
          RegExp(r'accessToken=([^;\s,]+)').firstMatch(setCookie);
      if (accessMatch != null && accessMatch.group(1) != null) {
        final val = accessMatch.group(1)!;
        if (val.isNotEmpty) await saveToken(val);
      }
      final refreshMatch =
          RegExp(r'refreshToken=([^;\s,]+)').firstMatch(setCookie);
      if (refreshMatch != null && refreshMatch.group(1) != null) {
        final val = refreshMatch.group(1)!;
        if (val.isNotEmpty) await saveRefreshToken(val);
      }
    }
  }

  Future<bool> _tryRefreshToken() {
    if (_refreshFuture != null) return _refreshFuture!;
    _refreshFuture = _performRefresh().whenComplete(() {
      _refreshFuture = null;
    });
    return _refreshFuture!;
  }

  Future<bool> _performRefresh() async {
    final refreshToken = await getRefreshToken();
    if (!kIsWeb && (refreshToken == null || refreshToken.isEmpty)) {
      return false;
    }
    try {
      final baseUrl = await getBaseUrl();
      final uri = Uri.parse('$baseUrl${ApiConfig.refresh}');
      final response = await http.post(uri, headers: await _headers());
      if (response.statusCode >= 200 && response.statusCode < 300) {
        final decoded = response.body.isNotEmpty ? jsonDecode(response.body) : {};
        await _captureAuthTokens(response, decoded);
        return true;
      }
    } catch (_) {}
    return false;
  }

  Future<dynamic> _sendWithRetry(
    String endpoint,
    Future<http.Response> Function(Map<String, String> headers) send,
  ) async {
    var response = await send(await _headers());
    if (response.statusCode == 401 &&
        endpoint != ApiConfig.login &&
        endpoint != ApiConfig.refresh) {
      final refreshed = await _tryRefreshToken();
      if (refreshed) {
        response = await send(await _headers());
      }
    }
    return _handleResponse(response);
  }

  Future<dynamic> get(String endpoint, {Map<String, String>? queryParams}) async {
    final baseUrl = await getBaseUrl();
    final uri = Uri.parse('$baseUrl$endpoint').replace(queryParameters: queryParams);
    return _sendWithRetry(endpoint, (h) => http.get(uri, headers: h));
  }

  Future<dynamic> post(String endpoint, {Map<String, dynamic>? body}) async {
    final baseUrl = await getBaseUrl();
    final uri = Uri.parse('$baseUrl$endpoint');
    final encoded = body != null ? jsonEncode(body) : null;
    return _sendWithRetry(
      endpoint,
      (h) => http.post(uri, headers: h, body: encoded),
    );
  }

  Future<dynamic> put(String endpoint, {Map<String, dynamic>? body}) async {
    final baseUrl = await getBaseUrl();
    final uri = Uri.parse('$baseUrl$endpoint');
    final encoded = body != null ? jsonEncode(body) : null;
    return _sendWithRetry(
      endpoint,
      (h) => http.put(uri, headers: h, body: encoded),
    );
  }

  Future<dynamic> patch(String endpoint, {Map<String, dynamic>? body}) async {
    final baseUrl = await getBaseUrl();
    final uri = Uri.parse('$baseUrl$endpoint');
    final encoded = body != null ? jsonEncode(body) : null;
    return _sendWithRetry(
      endpoint,
      (h) => http.patch(uri, headers: h, body: encoded),
    );
  }

  Future<dynamic> delete(String endpoint) async {
    final baseUrl = await getBaseUrl();
    final uri = Uri.parse('$baseUrl$endpoint');
    return _sendWithRetry(endpoint, (h) => http.delete(uri, headers: h));
  }

  Future<dynamic> _handleResponse(http.Response response) async {
    dynamic decoded = {};
    if (response.body.isNotEmpty) {
      try {
        decoded = jsonDecode(response.body);
      } catch (_) {
        throw ApiException(
          'Unexpected server response (${response.statusCode})',
          response.statusCode,
        );
      }
    }
    if (response.statusCode >= 200 && response.statusCode < 300) {
      await _captureAuthTokens(response, decoded);
      if (decoded is Map<String, dynamic> && decoded.containsKey('data')) {
        return decoded['data'];
      }
      return decoded;
    }

    String message = 'Request failed (${response.statusCode})';
    if (decoded is Map<String, dynamic>) {
      final errObj = decoded['error'];
      final nestedMsg = errObj is Map<String, dynamic>
          ? errObj['message']?.toString()
          : errObj?.toString();
      message = decoded['message']?.toString() ?? nestedMsg ?? message;
    }
    throw ApiException(message, response.statusCode);
  }
}
