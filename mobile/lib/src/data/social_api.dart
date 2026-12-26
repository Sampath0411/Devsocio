import 'dart:convert';
import 'package:firebase_auth/firebase_auth.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:http/http.dart' as http;

import '../core/env.dart';
import 'api_error.dart';
import 'firebase_providers.dart';

/// Result of a server-authoritative follow/unfollow call.
class SocialFollowResult {
  final bool following;
  final int followingCount;
  final int followersCount;

  const SocialFollowResult({
    required this.following,
    required this.followingCount,
    required this.followersCount,
  });
}

/// Client for `/api/social` — follow/unfollow and post-count sync are
/// server-authoritative so counters can never drift or be spoofed.
class SocialApi {
  final FirebaseAuth _auth;
  SocialApi(this._auth);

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
            Uri.parse(Env.socialUrl),
            headers: {
              'Content-Type': 'application/json',
              'Authorization': 'Bearer $token',
            },
            body: jsonEncode(body),
          )
          .timeout(const Duration(seconds: 20));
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
        fallback: 'Request failed. Please try again.',
      );
    }
    return json;
  }

  /// Follow or unfollow [targetUid]. The server updates both counters and the
  /// follow edge in one transaction and returns the authoritative counts.
  Future<SocialFollowResult> follow(String targetUid, bool following) async {
    final json = await _post({
      'action': 'follow',
      'targetUid': targetUid,
      'following': following,
    });
    return SocialFollowResult(
      following: json['following'] == true,
      followingCount: ((json['followingCount'] ?? 0) as num).toInt(),
      followersCount: ((json['followersCount'] ?? 0) as num).toInt(),
    );
  }

  /// Recalculates the caller's (or admin-targeted user's) `postsCount` from
  /// the real posts collection. Returns the synced count.
  Future<int> syncPostsCount({String? targetUid}) async {
    final json = await _post({
      'action': 'sync_posts_count',
      if (targetUid != null && targetUid.isNotEmpty) 'targetUid': targetUid,
    });
    return ((json['postsCount'] ?? 0) as num).toInt();
  }

  /// Best-effort count sync after post create/delete — never throws.
  Future<void> trySyncPostsCount({String? targetUid}) async {
    try {
      await syncPostsCount(targetUid: targetUid);
    } catch (_) {
      // Non-critical: leaderboard/counter catches up on the next sync.
    }
  }
}

final socialApiProvider =
    Provider<SocialApi>((ref) => SocialApi(ref.watch(firebaseAuthProvider)));
