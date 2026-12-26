import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:firebase_auth/firebase_auth.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:google_sign_in/google_sign_in.dart';

import '../../core/constants.dart';
import 'firebase_providers.dart';

String _avatarFor(String seed) =>
    'https://api.dicebear.com/7.x/pixel-art/svg?seed=${Uri.encodeComponent(seed)}&backgroundColor=6c63ff';

/// Derive a valid fallback username (3–24 chars, letters/digits/underscores),
/// mirroring `defaultUsername` in web `src/lib/auth.js` so Firestore rules
/// (`username` 3–32 chars, lowercase mirror) accept the create.
String _defaultUsername(User user) {
  final email = user.email ?? '';
  final raw = (email.isNotEmpty ? email : user.uid).split('@').first;
  var cleaned = raw.replaceAll(RegExp(r'[^a-zA-Z0-9_]'), '_');
  cleaned = cleaned.replaceAll(RegExp(r'^_+|_+$'), '');
  var base = cleaned.length > 20 ? cleaned.substring(0, 20) : cleaned;
  if (base.isEmpty) base = 'dev';
  if (base.length < 3) base = '${base}dev';
  return base.length > 24 ? base.substring(0, 24) : base;
}

String _providerOf(User user) {
  final id = user.providerData.isNotEmpty
      ? user.providerData.first.providerId
      : '';
  if (id.contains('google')) return 'google';
  if (id.contains('github')) return 'github';
  return 'email';
}

/// Thrown for validation failures with a user-facing message.
class AuthValidationException implements Exception {
  final String message;
  const AuthValidationException(this.message);
  @override
  String toString() => message;
}

/// Username rules (same as web `validateUsername`): 3–24 chars,
/// letters/numbers/underscore, must start and end alphanumeric, not all digits.
/// Returns an error message or null when valid.
String? validateUsername(String username) {
  final u = username.trim();
  if (u.isEmpty) return 'Username is required';
  if (u.length < 3) return 'Username must be at least 3 characters';
  if (u.length > 24) return 'Username must be at most 24 characters';
  final re = RegExp(r'^[a-zA-Z0-9][a-zA-Z0-9_]*[a-zA-Z0-9]$');
  if (!re.hasMatch(u)) {
    return 'Username: letters, numbers, underscores only. Must start/end with letter or number.';
  }
  if (RegExp(r'^\d+$').hasMatch(u)) return 'Username cannot be only numbers';
  return null;
}

/// Returns an error message for display names, or null when valid.
String? validateDisplayName(String displayName) {
  final d = displayName.trim();
  if (d.isEmpty) return 'Display name is required';
  if (d.length > 50) return 'Display name must be at most 50 characters';
  return null;
}

/// Normalizes a referral code/username: strips a leading '@' and lowercases.
String? normalizeReferredBy(String? raw) {
  if (raw == null) return null;
  var v = raw.trim();
  while (v.startsWith('@')) {
    v = v.substring(1);
  }
  v = v.toLowerCase();
  return v.isEmpty ? null : v;
}

class AuthRepository {
  final FirebaseAuth _auth;
  final FirebaseFirestore _db;
  AuthRepository(this._auth, this._db);

  User? get currentUser => _auth.currentUser;

  /// Mirrors web defaultProfile(): the users/{uid} doc written on first
  /// sign-in. Contains ONLY client-safe fields with safe defaults — privilege
  /// fields (moderator/admin) are never written by the client.
  Map<String, dynamic> _defaultProfile(User user, Map<String, dynamic> extra) {
    final email = (user.email ?? '').toLowerCase();
    final base = _defaultUsername(user);
    final username = ((extra['username'] as String?) ?? base).trim();
    final rawDisplayName =
        ((extra['displayName'] as String?) ?? user.displayName ?? base).trim();
    final displayName = rawDisplayName.length > 80
        ? rawDisplayName.substring(0, 80)
        : (rawDisplayName.isEmpty ? base : rawDisplayName);
    final rawBio = (extra['bio'] as String?) ??
        'New on DevSocio — building things in public.';
    final bio = rawBio.length > 500 ? rawBio.substring(0, 500) : rawBio;
    final isOwner = user.uid == kOwnerUid;
    return {
      'uid': user.uid,
      'username': username,
      'usernameLower': username.toLowerCase(),
      'displayName': displayName,
      'displayNameLower': displayName.toLowerCase(),
      'email': email,
      'avatar': user.photoURL ?? _avatarFor(username),
      'bio': bio,
      'coverUrl': '',
      'banner': '',
      'devLevel': extra['devLevel'] ?? 'Builder',
      'techStack': extra['techStack'] ?? ['React'],
      'provider': _providerOf(user),
      'referredBy': normalizeReferredBy(extra['referredBy'] as String?),
      'credits': 100,
      'followersCount': 0,
      'followingCount': 0,
      'postsCount': 0,
      'openToCollab': true,
      'lookingForCofounder': false,
      'links': <String, dynamic>{},
      'projects': <dynamic>[],
      'verified': isOwner,
      'founder': isOwner,
      if (isOwner) 'moderator': true,
      'topDev': false,
      'premiumTheme': null,
      'banned': false,
      'onboardingDone': false,
      'createdAt': FieldValue.serverTimestamp(),
    };
  }

  /// Case-insensitive username uniqueness check via `usernameLower`.
  Future<void> assertUsernameAvailable(String username) async {
    final lower = username.trim().toLowerCase();
    final snap = await _db
        .collection('users')
        .where('usernameLower', isEqualTo: lower)
        .limit(1)
        .get();
    if (snap.docs.isNotEmpty) {
      throw const AuthValidationException('That username is already taken.');
    }
  }

  /// Create the profile doc if absent; stamp last login. Returns true when a
  /// brand-new profile doc was created.
  ///
  /// Updates only touch whitelisted fields (`lastLoginAt`, `provider`).
  Future<bool> ensureProfile(User user, {Map<String, dynamic>? extra}) async {
    final fallback = _defaultProfile(user, extra ?? const {});
    final ref = _db.collection('users').doc(user.uid);
    final snap = await ref.get();
    if (!snap.exists) {
      await ref.set(fallback);
      return true;
    }
    final patch = <String, dynamic>{'lastLoginAt': FieldValue.serverTimestamp()};
    final data = snap.data() ?? {};
    if (data['provider'] == null) patch['provider'] = _providerOf(user);
    if (user.uid == kOwnerUid) {
      // Re-assert owner protection on every login (rules allow owner only).
      patch.addAll({
        'verified': true,
        'founder': true,
        'moderator': true,
        'banned': false,
      });
    }
    await ref.update(patch);
    return false;
  }

  Future<User> emailSignup({
    required String email,
    required String password,
    required String username,
    required String displayName,
    required String devLevel,
    required List<String> techStack,
    String? referredBy,
  }) async {
    final cleanUsername = username.trim();
    final cleanDisplayName = displayName.trim();
    final usernameErr = validateUsername(cleanUsername);
    if (usernameErr != null) throw AuthValidationException(usernameErr);
    final displayErr = validateDisplayName(cleanDisplayName);
    if (displayErr != null) throw AuthValidationException(displayErr);
    if (password.length < 8) {
      throw const AuthValidationException(
          'Password must be at least 8 characters.');
    }

    // Lowercase uniqueness check BEFORE creating the auth account.
    try {
      await assertUsernameAvailable(cleanUsername);
    } on AuthValidationException {
      rethrow;
    } catch (_) {
      // Network/rules error: continue; backend/duplicate checks still apply.
    }

    final cred = await _auth.createUserWithEmailAndPassword(
        email: email.trim(), password: password);
    final user = cred.user!;
    try {
      await user.updateDisplayName(cleanDisplayName);
      await ensureProfile(user, extra: {
        'username': cleanUsername,
        'displayName': cleanDisplayName,
        'devLevel': devLevel,
        'techStack': techStack,
        'referredBy': normalizeReferredBy(referredBy),
      });
    } catch (e) {
      // Roll back the half-created account so the email/username can be
      // reused and the user is not left signed in without a profile.
      try {
        await user.delete();
      } catch (_) {
        try {
          await _auth.signOut();
        } catch (_) {}
      }
      if (e is FirebaseException &&
          e.code.toLowerCase().contains('permission')) {
        throw const AuthValidationException(
            'Could not create your profile. Please try again.');
      }
      rethrow;
    }
    return user;
  }

  Future<User> emailLogin(
      {required String email, required String password}) async {
    final cred = await _auth.signInWithEmailAndPassword(
        email: email.trim(), password: password);
    await ensureProfile(cred.user!);
    return cred.user!;
  }

  Future<User> googleLogin({Map<String, dynamic>? extra}) async {
    final googleUser = await GoogleSignIn().signIn();
    if (googleUser == null) {
      throw FirebaseAuthException(
          code: 'popup-closed-by-user', message: 'Sign-in cancelled.');
    }
    final googleAuth = await googleUser.authentication;
    final credential = GoogleAuthProvider.credential(
      accessToken: googleAuth.accessToken,
      idToken: googleAuth.idToken,
    );
    final cred = await _auth.signInWithCredential(credential);
    await ensureProfile(cred.user!, extra: extra);
    return cred.user!;
  }

  Future<void> resetPassword(String email) =>
      _auth.sendPasswordResetEmail(email: email.trim());

  Future<void> logout() async {
    try {
      await GoogleSignIn().signOut();
    } catch (_) {/* not signed in via Google — ignore */}
    await _auth.signOut();
  }
}

final authRepositoryProvider = Provider<AuthRepository>((ref) => AuthRepository(
      ref.watch(firebaseAuthProvider),
      ref.watch(firestoreProvider),
    ));

/// Friendly messages for FirebaseAuth error codes (mirrors authErrorMessage).
String authErrorMessage(Object err) {
  if (err is AuthValidationException) return err.message;
  if (err is FirebaseAuthException) {
    final raw = err.code;
    final code = raw.startsWith('auth/') ? raw.substring(5) : raw;
    const map = {
      'invalid-email': 'That email looks invalid.',
      'email-already-in-use': 'An account already exists with that email.',
      'weak-password': 'Password must be at least 8 characters.',
      'invalid-credential': 'Incorrect email or password.',
      'invalid-login-credentials': 'Incorrect email or password.',
      'user-not-found': 'No account found with that email.',
      'wrong-password': 'Incorrect password.',
      'missing-password': 'Please enter your password.',
      'missing-email': 'Please enter your email.',
      'popup-closed-by-user': 'Sign-in was cancelled.',
      'cancelled-popup-request': 'Sign-in was cancelled.',
      'popup-blocked': 'Sign-in popup was blocked. Please try again.',
      'credential-already-in-use': 'This account is already linked.',
      'account-exists-with-different-credential':
          'An account already exists with this email using another sign-in method.',
      'operation-not-allowed': 'This sign-in method isn\'t enabled yet.',
      'unauthorized-domain': 'This domain isn\'t authorized for sign-in.',
      'user-disabled': 'This account has been disabled.',
      'too-many-requests': 'Too many attempts — try again later.',
      'network-request-failed': 'Network error — check your connection.',
      'requires-recent-login': 'Please sign in again to continue.',
    };
    return map[code] ?? err.message ?? 'Something went wrong.';
  }
  if (err is FirebaseException) {
    return err.message ?? 'Something went wrong. Please try again.';
  }
  return 'Something went wrong. Please try again.';
}
