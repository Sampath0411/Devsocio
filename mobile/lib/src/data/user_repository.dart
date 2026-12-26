import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../models/app_user.dart';
import 'credits_api.dart';
import 'firebase_providers.dart';
import 'social_api.dart';

/// Profile fields the signed-in owner may write from the client.
/// Privilege and counter fields (credits, followersCount, followingCount,
/// postsCount, verified, founder, moderator, banned, topDev, premiumTheme,
/// referredBy, referral*, postReward*, profileBonusPaid, ...) are NOT allowed.
const kEditableProfileFields = <String>{
  'displayName',
  'displayNameLower',
  'username',
  'usernameLower',
  'bio',
  'avatar',
  'coverUrl',
  'banner',
  'techStack',
  'links',
  'projects',
  'openToCollab',
  'lookingForCofounder',
  'devLevel',
  'updatedAt',
  'lastLoginAt',
  'lastActiveAt',
  'onboardingDone',
  'provider',
  'fcmToken',
  'preferences',
};

/// Preferences persisted under `users/{uid}.preferences`.
const kEditablePreferenceKeys = <String>{
  'showOnline',
  'allowDMs',
  'publicProfile',
  'emailNotifs',
};

/// Privilege fields the admin endpoint (/api/adminCredits) may change.
const _kAdminFlagFields = <String>{
  'verified',
  'moderator',
  'banned',
};

class UserRepository {
  final FirebaseFirestore _db;
  final SocialApi _social;
  final AdminApi _admin;
  UserRepository(this._db, this._social, this._admin);

  CollectionReference<Map<String, dynamic>> get _users =>
      _db.collection('users');

  Stream<AppUser?> watchProfile(String uid) =>
      _users.doc(uid).snapshots().map((s) =>
          s.exists ? AppUser.fromMap({'uid': uid, ...?s.data()}) : null);

  Stream<List<AppUser>> watchUsers({int max = 200}) =>
      _users.limit(max).snapshots().map((s) =>
          s.docs.map((d) => AppUser.fromMap({'uid': d.id, ...d.data()})).toList());

  Future<AppUser?> fetchByUsername(String username) async {
    final clean = username.trim();
    // Prefer canonical lowercase-indexed query, fall back to legacy `username`.
    final lowerSnap = await _users
        .where('usernameLower', isEqualTo: clean.toLowerCase())
        .limit(1)
        .get();
    if (lowerSnap.docs.isNotEmpty) {
      final d = lowerSnap.docs.first;
      return AppUser.fromMap({'uid': d.id, ...d.data()});
    }
    final snap =
        await _users.where('username', isEqualTo: clean).limit(1).get();
    if (snap.docs.isEmpty) return null;
    final d = snap.docs.first;
    return AppUser.fromMap({'uid': d.id, ...d.data()});
  }

  Future<AppUser?> fetchByUid(String uid) async {
    final d = await _users.doc(uid).get();
    return d.exists ? AppUser.fromMap({'uid': uid, ...?d.data()}) : null;
  }

  /// Whitelist-filtered profile update. Unknown/protected keys are dropped so
  /// a non-admin can never write credits, counters, or privilege flags.
  Future<void> updateProfile(String uid, Map<String, dynamic> fields) async {
    final clean = <String, dynamic>{};
    for (final entry in fields.entries) {
      final key = entry.key;
      if (key == 'preferences') {
        if (entry.value is Map) {
          clean['preferences'] = Map<String, dynamic>.from(entry.value as Map);
        }
        continue;
      }
      if (!kEditableProfileFields.contains(key)) continue;
      clean[key] = entry.value;
    }
    if (clean.isEmpty) return;

    // Keep lowercase mirrors in sync whenever name fields change.
    if (clean.containsKey('displayName') &&
        !clean.containsKey('displayNameLower')) {
      clean['displayNameLower'] =
          (clean['displayName']?.toString() ?? '').trim().toLowerCase();
    }
    if (clean.containsKey('username') && !clean.containsKey('usernameLower')) {
      clean['usernameLower'] =
          (clean['username']?.toString() ?? '').trim().toLowerCase();
    }
    clean['updatedAt'] = FieldValue.serverTimestamp();
    await _users.doc(uid).update(clean);
  }

  /// Merge a single key into the `preferences` map atomically.
  Future<void> setPreference(String uid, String key, bool value) async {
    if (!kEditablePreferenceKeys.contains(key)) {
      throw ArgumentError.value(key, 'key', 'Unsupported preference');
    }
    final ref = _users.doc(uid);
    await _db.runTransaction((tx) async {
      final snap = await tx.get(ref);
      final data = snap.data() ?? const <String, dynamic>{};
      final current = data['preferences'] is Map
          ? Map<String, dynamic>.from(data['preferences'] as Map)
          : <String, dynamic>{};
      current[key] = value;
      tx.update(ref, {
        'preferences': current,
        'updatedAt': FieldValue.serverTimestamp(),
      });
    });
  }

  Future<void> touchPresence(String uid) =>
      updateProfile(uid, {'lastActiveAt': FieldValue.serverTimestamp()});

  Future<void> markOnboardingDone(String uid) =>
      updateProfile(uid, {'onboardingDone': true});

  // --- Admin-only mutations (claims-gated; server rules also enforce admin) ---

  /// Admin-only: flip a privilege badge/flag on another user. Routed through
  /// the server endpoint so the admin claim is verified server-side, the owner
  /// account is protected and the change is recorded in the audit log.
  Future<void> adminSetFlag(String uid, String field, bool value,
      {String? reason}) async {
    if (!_kAdminFlagFields.contains(field)) {
      throw ArgumentError.value(field, 'field', 'Unsupported admin flag');
    }
    await _admin.setUserFlag(uid, field, value, reason: reason);
  }

  /// Admin-only: adjust another user's credit balance via the server.
  Future<void> adminAdjustCredits(String uid, int delta, {String? reason}) =>
      _admin.changeCredits(uid, delta, reason: reason);

  /// Admin-only: set another user's credit balance via the server.
  Future<void> adminSetCredits(String uid, int value, {String? reason}) =>
      _admin.setCredits(uid, value < 0 ? 0 : value, reason: reason);

  // --- Followers / following lists ---
  Future<List<String>> followingUids(String uid) async {
    final snap = await _users.doc(uid).collection('following').get();
    return snap.docs.map((d) => d.id).toList();
  }

  Future<List<String>> followerUids(String uid) async {
    final snap = await _db
        .collectionGroup('following')
        .where('uid', isEqualTo: uid)
        .get();
    return snap.docs
        .map((d) => d.reference.parent.parent?.id)
        .whereType<String>()
        .toList();
  }

  Future<List<AppUser>> usersByUids(List<String> uids) async {
    final out = <AppUser>[];
    for (final uid in uids) {
      final u = await fetchByUid(uid);
      if (u != null) out.add(u);
    }
    return out;
  }

  // --- Follows (server-authoritative via /api/social) ---
  /// Follow/unfollow [targetUid] through the server, which updates the follow
  /// edge and both counters transactionally. Returns the authoritative counts.
  Future<SocialFollowResult> setFollow(String targetUid, bool following) =>
      _social.follow(targetUid, following);

  Stream<Set<String>> watchMyFollowing(String uid) => _users
      .doc(uid)
      .collection('following')
      .snapshots()
      .map((s) => s.docs.map((d) => d.id).toSet());

  // --- Saves ---
  Future<void> setSave(String uid, String postId, bool saved) async {
    final ref = _users.doc(uid).collection('saves').doc(postId);
    if (saved) {
      await ref.set({'postId': postId, 'createdAt': FieldValue.serverTimestamp()});
    } else {
      await ref.delete();
    }
  }

  Stream<Set<String>> watchMySaves(String uid) => _users
      .doc(uid)
      .collection('saves')
      .snapshots()
      .map((s) => s.docs.map((d) => d.id).toSet());
}

final userRepositoryProvider = Provider<UserRepository>((ref) => UserRepository(
      ref.watch(firestoreProvider),
      ref.watch(socialApiProvider),
      ref.watch(adminApiProvider),
    ));

/// The signed-in user's live Firestore profile (null when signed out / no doc).
final currentUserProvider = StreamProvider<AppUser?>((ref) {
  final auth = ref.watch(authStateProvider).value;
  if (auth == null) return Stream.value(null);
  return ref.watch(userRepositoryProvider).watchProfile(auth.uid);
});

/// All users (Explore, leaderboard, admin, suggestions).
final usersProvider = StreamProvider<List<AppUser>>((ref) {
  final auth = ref.watch(authStateProvider).value;
  if (auth == null) return Stream.value(const []);
  return ref.watch(userRepositoryProvider).watchUsers();
});

final myFollowingProvider = StreamProvider<Set<String>>((ref) {
  final auth = ref.watch(authStateProvider).value;
  if (auth == null) return Stream.value(const {});
  return ref.watch(userRepositoryProvider).watchMyFollowing(auth.uid);
});

final mySavesProvider = StreamProvider<Set<String>>((ref) {
  final auth = ref.watch(authStateProvider).value;
  if (auth == null) return Stream.value(const {});
  return ref.watch(userRepositoryProvider).watchMySaves(auth.uid);
});
