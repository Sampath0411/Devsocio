import 'dart:convert';
import 'package:firebase_auth/firebase_auth.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:http/http.dart' as http;

import '../core/env.dart';
import 'api_error.dart';
import 'firebase_providers.dart';

/// Client for the server-trusted credit endpoint (Vercel /api/credits).
/// All credit earning and spending goes through here — never mutated
/// client-side — exactly like the web app. Each call sends the Firebase ID
/// token for verification.
class CreditsApi {
  final FirebaseAuth _auth;
  CreditsApi(this._auth);

  Future<Map<String, dynamic>> _post(Map<String, dynamic> body) async {
    final user = _auth.currentUser;
    if (user == null) {
      throw const ApiException(
        statusCode: 401,
        code: 'unauthenticated',
        message: 'Please sign in to continue.',
      );
    }
    final token = await user.getIdToken();
    if (token == null || token.isEmpty) {
      throw const ApiException(
        statusCode: 401,
        code: 'unauthenticated',
        message: 'Your session expired. Please sign in again.',
      );
    }
    late http.Response res;
    try {
      res = await http
          .post(
            Uri.parse(Env.creditsUrl),
            headers: {
              'Content-Type': 'application/json',
              'Authorization': 'Bearer $token',
            },
            body: jsonEncode(body),
          )
          .timeout(const Duration(seconds: 25));
    } catch (_) {
      throw const ApiException(
        statusCode: 0,
        code: 'network_error',
        message: 'Network error — check your connection and try again.',
      );
    }
    Map<String, dynamic>? json;
    try {
      final decoded = jsonDecode(res.body);
      if (decoded is Map<String, dynamic>) json = decoded;
    } catch (_) {
      // handled below
    }
    if (res.statusCode != 200 || json == null || json['ok'] == false) {
      throw apiExceptionFrom(
        res.statusCode == 200 ? 500 : res.statusCode,
        res.body,
        fallback: 'Credit request failed. Please try again.',
      );
    }
    return json;
  }

  Future<Map<String, dynamic>> dailyLogin() => _post({'action': 'daily_login'});
  Future<Map<String, dynamic>> profileComplete() =>
      _post({'action': 'profile_complete'});
  Future<Map<String, dynamic>> referralSignup() =>
      _post({'action': 'referral_signup'});
  Future<Map<String, dynamic>> postReward() => _post({'action': 'post_reward'});
  Future<Map<String, dynamic>> post10Likes(String postId) =>
      _post({'action': 'post_10_likes', 'postId': postId});
  Future<Map<String, dynamic>> post50Likes(String postId) =>
      _post({'action': 'post_50_likes', 'postId': postId});

  /// Invest 50 credits in an idea. Server debits credits and increments the
  /// idea's `invested` counter atomically.
  ///
  /// Response: `{ok:true, credits, awarded:-50, spendKey, ideaId, invested}`.
  Future<Map<String, dynamic>> investIdea(
    String ideaId, {
    String? idempotencyKey,
  }) =>
      _post({
        'action': 'invest_idea',
        'ideaId': ideaId,
        if (idempotencyKey != null && idempotencyKey.isNotEmpty)
          'idempotencyKey': idempotencyKey,
      });

  /// Accept a collab request; server marks the conversation accepted and
  /// awards the one-time bonus. Response: `{ok:true, credits, awarded, ...}`.
  Future<Map<String, dynamic>> acceptCollab(String cid) =>
      _post({'action': 'accept_collab', 'cid': cid});

  /// Redeem a credit-shop reward server-side.
  ///
  /// `spendKey` is one of: `redeem_featured`, `redeem_profile_boost`,
  /// `redeem_verified_badge`, `redeem_ai_persona`, `redeem_extra_credits`,
  /// `redeem_theme`, `redeem_top_dev`.
  /// Response: `{ok:true, credits, awarded, spendKey, ...effect}`.
  Future<Map<String, dynamic>> spend({
    required String spendKey,
    String? targetId,
    String? idempotencyKey,
  }) =>
      _post({
        'action': 'spend',
        'spendKey': spendKey,
        if (targetId != null && targetId.isNotEmpty) 'targetId': targetId,
        if (idempotencyKey != null && idempotencyKey.isNotEmpty)
          'idempotencyKey': idempotencyKey,
      });

  /// Best-effort wrapper — non-critical reward calls never block UX.
  Future<Map<String, dynamic>?> tryCall(
      Future<Map<String, dynamic>> Function() fn) async {
    try {
      return await fn();
    } catch (_) {
      return null;
    }
  }
}

final creditsApiProvider =
    Provider<CreditsApi>((ref) => CreditsApi(ref.watch(firebaseAuthProvider)));

/// Client for the admin-only mutation endpoint (/api/adminCredits).
/// The server verifies the `admin: true` custom claim, protects the owner
/// account and writes an audit-log entry for every change.
class AdminApi {
  final FirebaseAuth _auth;
  AdminApi(this._auth);

  Future<Map<String, dynamic>> _post(Map<String, dynamic> body) async {
    final user = _auth.currentUser;
    if (user == null) {
      throw const ApiException(
        statusCode: 401,
        code: 'unauthenticated',
        message: 'Please sign in to continue.',
      );
    }
    final token = await user.getIdToken();
    if (token == null || token.isEmpty) {
      throw const ApiException(
        statusCode: 401,
        code: 'unauthenticated',
        message: 'Your session expired. Please sign in again.',
      );
    }
    late http.Response res;
    try {
      res = await http
          .post(
            Uri.parse(Env.adminCreditsUrl),
            headers: {
              'Content-Type': 'application/json',
              'Authorization': 'Bearer $token',
            },
            body: jsonEncode(body),
          )
          .timeout(const Duration(seconds: 25));
    } catch (_) {
      throw const ApiException(
        statusCode: 0,
        code: 'network_error',
        message: 'Network error — check your connection and try again.',
      );
    }
    Map<String, dynamic>? json;
    try {
      final decoded = jsonDecode(res.body);
      if (decoded is Map<String, dynamic>) json = decoded;
    } catch (_) {
      // handled below
    }
    if (res.statusCode != 200 || json == null || json['ok'] == false) {
      throw apiExceptionFrom(
        res.statusCode == 200 ? 500 : res.statusCode,
        res.body,
        fallback: 'Admin request failed. Please try again.',
      );
    }
    return json;
  }

  Future<void> setUserFlag(String uid, String field, bool value,
          {String? reason}) =>
      _post({
        'action': 'setUserFlag',
        'uid': uid,
        'field': field,
        'value': value,
        if (reason != null && reason.isNotEmpty) 'reason': reason,
      });

  Future<void> changeCredits(String uid, int delta, {String? reason}) =>
      _post({
        'action': 'changeCredits',
        'uid': uid,
        'delta': delta,
        if (reason != null && reason.isNotEmpty) 'reason': reason,
      });

  Future<void> setCredits(String uid, int value, {String? reason}) => _post({
        'action': 'setCredits',
        'uid': uid,
        'value': value,
        if (reason != null && reason.isNotEmpty) 'reason': reason,
      });
}

final adminApiProvider =
    Provider<AdminApi>((ref) => AdminApi(ref.watch(firebaseAuthProvider)));
