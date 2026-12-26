import 'dart:convert';

/// Error thrown for failed `/api/*` responses, carrying the server's
/// `{ok:false, error:{code,message}}` envelope in a user-safe way.
class ApiException implements Exception {
  final int statusCode;
  final String code;
  final String message;

  const ApiException({
    required this.statusCode,
    required this.code,
    required this.message,
  });

  @override
  String toString() => message;
}

/// Safely extracts a human-readable message from a response body. Never
/// returns `[object Object]` or raw JSON — only strings from known fields.
ApiException apiExceptionFrom(
  int statusCode,
  String body, {
  String fallback = 'Request failed. Please try again.',
}) {
  Map<String, dynamic>? map;
  try {
    final decoded = jsonDecode(body);
    if (decoded is Map<String, dynamic>) map = decoded;
  } catch (_) {
    // Non-JSON body — ignore.
  }

  String? message;
  String? code;

  final err = map?['error'];
  if (err is Map) {
    final m = err['message'];
    if (m is String && m.trim().isNotEmpty) message = m.trim();
    final c = err['code'];
    if (c is String && c.trim().isNotEmpty) code = c.trim();
  } else if (err is String && err.trim().isNotEmpty) {
    message = err.trim();
  }

  if (message == null) {
    final m = map?['message'];
    if (m is String && m.trim().isNotEmpty) message = m.trim();
  }

  if (message == null) {
    if (statusCode == 401) {
      message = 'Your session expired. Please sign in again.';
    } else if (statusCode == 403) {
      message = 'You do not have permission to do that.';
    } else if (statusCode == 404) {
      message = 'Not found.';
    } else if (statusCode == 429) {
      message = 'Too many requests. Please slow down and try again.';
    } else if (statusCode >= 500) {
      message = 'Server error. Please try again shortly.';
    } else {
      message = fallback;
    }
  }

  return ApiException(
    statusCode: statusCode,
    code: code ?? 'request_failed',
    message: message,
  );
}

/// Normalizes any thrown object into a user-safe error string.
String friendlyError(Object error, {String fallback = 'Something went wrong.'}) {
  if (error is ApiException) return error.message;
  final s = error.toString();
  if (s.startsWith('Exception: ')) {
    final rest = s.substring('Exception: '.length).trim();
    if (rest.isNotEmpty && rest != 'null') return rest;
  }
  if (s.startsWith('Bad state: ')) {
    final rest = s.substring('Bad state: '.length).trim();
    if (rest.isNotEmpty) return rest;
  }
  if (error is Map) return fallback;
  if (s.startsWith('{') || s.startsWith('[')) return fallback;
  return s.isNotEmpty && !s.startsWith('Instance of') ? s : fallback;
}
