import 'package:firebase_auth/firebase_auth.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../data/firebase_providers.dart';

/// Admin/moderator flags derived ONLY from the Firebase ID token's custom
/// claims (`admin == true`). Never from email, founder badge, or constants.
class AdminClaims {
  final bool isAdmin;
  final bool isModerator;
  const AdminClaims({this.isAdmin = false, this.isModerator = false});

  static const none = AdminClaims();
}

/// Reads (and force-refreshes when possible) the current user's ID token
/// claims. Automatically re-evaluates when auth state changes.
final adminClaimsProvider = FutureProvider<AdminClaims>((ref) async {
  // Re-run whenever the signed-in user changes.
  final authUser = ref.watch(authStateProvider).value;
  if (authUser == null) return AdminClaims.none;

  TokenResult? token;
  try {
    token = await authUser.getIdTokenResult(true);
  } catch (_) {
    // Offline / refresh failure: fall back to the cached token result.
    try {
      token = await authUser.getIdTokenResult();
    } catch (_) {
      return AdminClaims.none;
    }
  }
  final claims = token.claims ?? const <String, dynamic>{};
  final admin = claims['admin'] == true;
  final mod = claims['moderator'] == true;
  return AdminClaims(isAdmin: admin, isModerator: admin || mod);
});

/// Synchronous convenience: true only when token claims say admin.
bool isAdminClaim(WidgetRef ref) =>
    ref.watch(adminClaimsProvider).value?.isAdmin ?? false;
