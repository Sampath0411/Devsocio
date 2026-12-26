import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:firebase_auth/firebase_auth.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../models/app_notification.dart';
import '../models/idea.dart';
import '../models/story.dart';
import 'credits_api.dart';
import 'firebase_providers.dart';

const _dayMs = 24 * 60 * 60 * 1000;
const _notifTypes = {'like', 'follow', 'comment', 'collab', 'mention'};
const _reportTargets = {'post', 'comment', 'user', 'idea', 'story', 'message'};

String _clip(String s, int max) => s.length > max ? s.substring(0, max) : s;

class SocialRepository {
  final FirebaseFirestore _db;
  final CreditsApi _credits;
  SocialRepository(this._db, this._credits);

  // ---------------- Notifications ----------------
  Stream<List<AppNotification>> watchNotifications(String uid) => _db
      .collection('users')
      .doc(uid)
      .collection('notifications')
      .orderBy('createdAt', descending: true)
      .limit(50)
      .snapshots()
      .map((s) =>
          s.docs.map((d) => AppNotification.fromMap(d.id, d.data())).toList());

  Stream<int> watchUnreadCount(String uid) => _db
      .collection('users')
      .doc(uid)
      .collection('notifications')
      .where('read', isEqualTo: false)
      .snapshots()
      .map((s) => s.size);

  /// Create a notification for [targetUid]. Only whitelisted fields are sent;
  /// `actorUid` is always the signed-in caller (rules reject spoofing).
  Future<void> pushNotification(
      String targetUid, Map<String, dynamic> notif) async {
    final me = FirebaseAuth.instance.currentUser;
    if (me == null || targetUid.isEmpty || targetUid == me.uid) return;
    final type = notif['type'];
    if (type is! String || !_notifTypes.contains(type)) return;
    final text = _clip((notif['text'] ?? '').toString().trim(), 280);
    if (text.isEmpty) return;

    final payload = <String, dynamic>{
      'type': type,
      'actorUid': me.uid,
      'text': text,
      'read': false,
      'createdAt': FieldValue.serverTimestamp(),
    };
    if (notif['actor'] is Map) {
      payload['actor'] = Map<String, dynamic>.from(notif['actor'] as Map);
    }
    if (notif['postId'] is String && (notif['postId'] as String).isNotEmpty) {
      payload['postId'] = notif['postId'];
    }
    if (notif['convoId'] is String && (notif['convoId'] as String).isNotEmpty) {
      payload['convoId'] = notif['convoId'];
    }
    try {
      await _db
          .collection('users')
          .doc(targetUid)
          .collection('notifications')
          .add(payload);
    } catch (_) {
      // Best-effort: notifications must never break the primary action.
    }
  }

  Future<void> markAllRead(String uid, List<AppNotification> items) async {
    final unread = items.where((n) => !n.read).toList();
    if (unread.isEmpty) return;
    final batch = _db.batch();
    for (final n in unread) {
      batch.update(
          _db
              .collection('users')
              .doc(uid)
              .collection('notifications')
              .doc(n.id),
          {'read': true});
    }
    await batch.commit().catchError((_) {});
  }

  // ---------------- Ideas ----------------
  Stream<List<Idea>> watchIdeas() => _db
      .collection('ideas')
      .orderBy('createdAt', descending: true)
      .limit(50)
      .snapshots()
      .map((s) => s.docs.map((d) => Idea.fromMap(d.id, d.data())).toList());

  Future<String> createIdea(Map<String, dynamic> idea) async {
    final authorUid = (idea['authorUid'] ?? '').toString();
    if (authorUid.isEmpty) throw ArgumentError('Missing author');
    final body = (idea['body'] ?? idea['description'] ?? '').toString().trim();
    if (body.isEmpty) throw ArgumentError('Idea body is required');
    if (body.length >= 4000) {
      throw ArgumentError('Idea is too long (max 4000 characters)');
    }
    final rawTitle = (idea['title'] ?? '').toString().trim();
    final derived = body.length > 80 ? body.substring(0, 80) : body;
    final title = _clip(rawTitle.isEmpty ? derived : rawTitle, 119);
    if (title.isEmpty) throw ArgumentError('Idea title is required');

    final data = <String, dynamic>{
      'authorUid': authorUid,
      'title': title,
      'body': body,
      'invested': 0,
      'comments': 0,
      'createdAt': FieldValue.serverTimestamp(),
    };
    if (idea['author'] is Map) {
      data['author'] = Map<String, dynamic>.from(idea['author'] as Map);
    }
    if (idea['tags'] is List) {
      data['tags'] = (idea['tags'] as List).whereType<String>().take(10).toList();
    }
    if (idea['aiScore'] is num) {
      data['aiScore'] = (idea['aiScore'] as num).toDouble().clamp(0, 10);
    }
    for (final key in const ['strengths', 'weaknesses', 'competitors']) {
      if (idea[key] is List) {
        data[key] = (idea[key] as List)
            .whereType<String>()
            .map((s) => _clip(s, 300))
            .take(5)
            .toList();
      }
    }
    final ref = await _db.collection('ideas').add(data);
    return ref.id;
  }

  Future<void> deleteIdea(String ideaId) =>
      _db.collection('ideas').doc(ideaId).delete();

  /// Invest 50 credits in an idea via the server endpoint. The server debits
  /// credits and increments `invested` atomically (clients can't write it).
  /// Throws [ApiException] with a friendly message on insufficient funds etc.
  Future<Map<String, dynamic>> investInIdea(String ideaId,
      {String? idempotencyKey}) {
    return _credits.investIdea(ideaId, idempotencyKey: idempotencyKey);
  }

  // ---------------- Stories ----------------
  Future<String> createStory(Map<String, dynamic> story) async {
    final authorUid = (story['authorUid'] ?? '').toString();
    if (authorUid.isEmpty) throw ArgumentError('Missing author');
    final text = (story['text'] ?? story['content'] ?? '').toString().trim();
    if (text.isEmpty) throw ArgumentError('Story text is required');
    if (text.length > 500) {
      throw ArgumentError('Story is too long (max 500 characters)');
    }
    String? imageUrl;
    final rawImage = story['imageUrl'];
    if (rawImage is String &&
        rawImage.trim().startsWith('https://') &&
        rawImage.trim().length <= 600) {
      imageUrl = rawImage.trim();
    }
    final data = <String, dynamic>{
      'authorUid': authorUid,
      'text': text,
      'imageUrl': imageUrl,
      'reactions': <String, dynamic>{},
      'viewers': <String>[],
      'createdAt': FieldValue.serverTimestamp(),
    };
    if (story['author'] is Map) {
      data['author'] = Map<String, dynamic>.from(story['author'] as Map);
    }
    if (story['background'] is String &&
        (story['background'] as String).length <= 64) {
      data['background'] = story['background'];
    }
    final ref = await _db.collection('stories').add(data);
    return ref.id;
  }

  /// Live stories from the last 24h (filtered client-side, no index needed).
  Stream<List<Story>> watchStories() => _db
      .collection('stories')
      .orderBy('createdAt', descending: true)
      .limit(100)
      .snapshots()
      .map((s) {
        final cutoff = DateTime.now().millisecondsSinceEpoch - _dayMs;
        return s.docs
            .map((d) => Story.fromMap(d.id, d.data()))
            .where((st) =>
                (st.createdAtDate?.millisecondsSinceEpoch ??
                    DateTime.now().millisecondsSinceEpoch) >=
                cutoff)
            .toList();
      });

  Future<void> reactToStory(String storyId, String emoji, String uid) {
    final safeEmoji = _clip(emoji.trim(), 32);
    if (safeEmoji.isEmpty) return Future.value();
    return _db
        .collection('stories')
        .doc(storyId)
        .update({'reactions.$uid': safeEmoji});
  }

  Future<void> markStoryViewed(String storyId, String uid) => _db
      .collection('stories')
      .doc(storyId)
      .update({'viewers': FieldValue.arrayUnion([uid])}).catchError((_) {});

  // ---------------- Reports & moderation ----------------
  /// File a report. Only the rules-whitelisted fields are written and
  /// `reporterUid` is always the signed-in caller.
  Future<void> reportContent(Map<String, dynamic> report) async {
    final me = FirebaseAuth.instance.currentUser;
    if (me == null) throw StateError('Please sign in to report content.');
    final targetType = report['targetType'];
    if (targetType is! String || !_reportTargets.contains(targetType)) {
      throw ArgumentError('Invalid report target');
    }
    final targetId = _clip((report['targetId'] ?? '').toString().trim(), 200);
    if (targetId.isEmpty) throw ArgumentError('Missing report target');
    final reason = _clip((report['reason'] ?? '').toString().trim(), 499);
    if (reason.isEmpty) throw ArgumentError('Report reason is required');
    final details = _clip((report['details'] ?? '').toString().trim(), 1000);
    await _db.collection('reports').add({
      'reporterUid': me.uid,
      'targetType': targetType,
      'targetId': targetId,
      'reason': reason,
      'details': details,
      'status': 'pending',
      'createdAt': FieldValue.serverTimestamp(),
    });
  }

  Stream<List<Report>> watchReports() => _db
      .collection('reports')
      .orderBy('createdAt', descending: true)
      .limit(100)
      .snapshots()
      .map((s) => s.docs.map((d) => Report.fromMap(d.id, d.data())).toList());

  Future<void> resolveReport(String reportId, String status) =>
      _db.collection('reports').doc(reportId).update({'status': status});

  // ---------------- Errors & digest (admin) ----------------
  Stream<List<AppError>> watchErrors({int max = 100}) => _db
      .collection('errors')
      .orderBy('createdAt', descending: true)
      .limit(max)
      .snapshots()
      .map((s) => s.docs.map((d) => AppError.fromMap(d.id, d.data())).toList());

  Future<void> resolveError(String errorId) =>
      _db.collection('errors').doc(errorId).update({'status': 'resolved'});

  /// Log a client error. Whitelisted + truncated to match the rules contract.
  Future<void> logError(Map<String, dynamic> entry) async {
    final source = _clip((entry['source'] ?? 'app').toString().trim(), 63);
    final message = _clip((entry['message'] ?? '').toString().trim(), 3999);
    if (source.isEmpty || message.isEmpty) return;
    final me = FirebaseAuth.instance.currentUser;
    final payload = <String, dynamic>{
      'source': source,
      'message': message,
      'status': 'open',
      'createdAt': FieldValue.serverTimestamp(),
    };
    if (entry['stack'] != null) {
      payload['stack'] = _clip(entry['stack'].toString(), 7999);
    }
    if (entry['url'] != null) {
      payload['url'] = _clip(entry['url'].toString(), 500);
    }
    if (entry['userAgent'] != null) {
      payload['userAgent'] = _clip(entry['userAgent'].toString(), 300);
    }
    if (me != null) {
      payload['userUid'] = _clip(me.uid, 128);
      if (me.email != null) payload['userEmail'] = _clip(me.email!, 320);
    }
    try {
      await _db.collection('errors').add(payload);
    } catch (_) {
      // Error logging must never throw.
    }
  }

  Stream<Map<String, dynamic>?> watchAdminDigest() => _db
      .collection('admin_digests')
      .doc('latest')
      .snapshots()
      .map((d) => d.exists ? d.data() : null);

  // ---------------- Credit log ----------------
  Stream<List<CreditTx>> watchCreditLog(String uid) => _db
      .collection('users')
      .doc(uid)
      .collection('credits_log')
      .orderBy('createdAt', descending: true)
      .limit(50)
      .snapshots()
      .map((s) => s.docs.map((d) => CreditTx.fromMap(d.id, d.data())).toList());
}

final socialRepositoryProvider = Provider<SocialRepository>((ref) =>
    SocialRepository(ref.watch(firestoreProvider), ref.watch(creditsApiProvider)));

final notificationsProvider = StreamProvider<List<AppNotification>>((ref) {
  final auth = ref.watch(authStateProvider).value;
  if (auth == null) return Stream.value(const []);
  return ref.watch(socialRepositoryProvider).watchNotifications(auth.uid);
});

final unreadCountProvider = StreamProvider<int>((ref) {
  final auth = ref.watch(authStateProvider).value;
  if (auth == null) return Stream.value(0);
  return ref.watch(socialRepositoryProvider).watchUnreadCount(auth.uid);
});

final ideasProvider = StreamProvider<List<Idea>>((ref) {
  final auth = ref.watch(authStateProvider).value;
  if (auth == null) return Stream.value(const []);
  return ref.watch(socialRepositoryProvider).watchIdeas();
});

final storiesProvider = StreamProvider<List<Story>>((ref) {
  final auth = ref.watch(authStateProvider).value;
  if (auth == null) return Stream.value(const []);
  return ref.watch(socialRepositoryProvider).watchStories();
});

final creditLogProvider = StreamProvider<List<CreditTx>>((ref) {
  final auth = ref.watch(authStateProvider).value;
  if (auth == null) return Stream.value(const []);
  return ref.watch(socialRepositoryProvider).watchCreditLog(auth.uid);
});
