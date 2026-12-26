import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../models/app_user.dart';
import '../models/conversation.dart';
import 'credits_api.dart';
import 'firebase_providers.dart';
import 'social_repository.dart';

String convoId(String a, String b) => ([a, b]..sort()).join('__');

String _clip(String s, int max) => s.length > max ? s.substring(0, max) : s;

class MessageRepository {
  final FirebaseFirestore _db;
  final SocialRepository _social;
  final CreditsApi _credits;
  MessageRepository(this._db, this._social, this._credits);

  CollectionReference<Map<String, dynamic>> get _convos =>
      _db.collection('conversations');

  Stream<List<Conversation>> watchConversations(String uid) => _convos
      .where('members', arrayContains: uid)
      .snapshots()
      .map((s) {
        final list = s.docs
            .map((d) => Conversation.fromMap(d.id, d.data()))
            .where((c) => c.last.isNotEmpty)
            .toList();
        list.sort((a, b) => (b.updatedAtDate ?? DateTime(0))
            .compareTo(a.updatedAtDate ?? DateTime(0)));
        return list;
      })
      .handleError((_) {});

  Stream<Conversation?> watchConversation(String cid) {
    return _convos
        .doc(cid)
        .snapshots()
        .map((d) => d.exists ? Conversation.fromMap(d.id, d.data()!) : null)
      .handleError((_) {});
  }

  Stream<List<Message>> watchThread(String cid) async* {
    yield <Message>[];
    yield* _convos
        .doc(cid)
        .collection('messages')
        .orderBy('createdAt')
        .limit(100)
        .snapshots()
        .map((s) => s.docs.map((d) => Message.fromMap(d.id, d.data())).toList())
        .handleError((_) {});
  }

  /// Conversation docs are created by the first message (`sendMessage`) with
  /// the full rules-required payload. There is nothing to pre-create; kept for
  /// call-site compatibility.
  Future<void> ensureConversation(String meUid, String otherUid) async {}

  /// Mark the conversation read for [meUid]. Only the caller's own key under
  /// `reads` is touched (rules reject writes to anyone else's key).
  Future<void> markRead(String meUid, String otherUid) async {
    if (meUid.isEmpty || otherUid.isEmpty) return;
    final cid = convoId(meUid, otherUid);
    try {
      await _convos.doc(cid).update({
        'reads.$meUid': FieldValue.serverTimestamp(),
      });
    } catch (_) {
      // Conversation may not exist yet (no messages sent) — nothing to mark.
    }
  }

  Future<void> setTyping(String meUid, String otherUid, bool isTyping) async {
    if (meUid.isEmpty || otherUid.isEmpty) return;
    final cid = convoId(meUid, otherUid);
    try {
      await _convos.doc(cid).update({
        'typing.$meUid':
            isTyping ? DateTime.now().millisecondsSinceEpoch : 0,
      });
    } catch (_) {
      // Conversation not created yet or offline — typing is best-effort.
    }
  }

  /// Send a message with optional replyTo metadata.
  Future<String> sendMessage(
    String meUid,
    String otherUid,
    String text, {
    Map<String, dynamic> meta = const {},
    Map<String, dynamic>? replyTo,
  }) async {
    final body = text.trim();
    if (meUid.isEmpty || otherUid.isEmpty || meUid == otherUid) {
      throw ArgumentError('Invalid conversation');
    }
    if (body.isEmpty) throw ArgumentError('Message is empty');
    if (body.length > 4000) {
      throw ArgumentError('Message is too long (max 4000 characters)');
    }
    final cid = convoId(meUid, otherUid);
    final ref = _convos.doc(cid);
    final members = [meUid, otherUid]..sort();

    // Only tag a conversation as a collab request when it isn't one already
    // (rules require collabFrom == caller, so re-tagging an existing request
    // from the other person would be rejected).
    var tagCollab = meta['isCollab'] == true;
    if (tagCollab) {
      try {
        final existing = await ref.get();
        if (existing.exists && existing.data()?['isCollab'] == true) {
          tagCollab = false;
        }
      } catch (_) {
        // If we can't read it, let the write fail loudly rather than drop it.
      }
    }

    final convo = <String, dynamic>{
      'members': members,
      'last': body,
      'lastFrom': meUid,
      'updatedAt': FieldValue.serverTimestamp(),
    };
    if (tagCollab) {
      convo['isCollab'] = true;
      convo['collabFrom'] = meUid;
    }
    await ref.set(convo, SetOptions(merge: true));

    final msgData = <String, dynamic>{
      'from': meUid,
      'text': body,
      'reactions': <String, dynamic>{},
      'deleted': false,
      'createdAt': FieldValue.serverTimestamp(),
    };
    if (replyTo != null) {
      msgData['replyTo'] = {
        'from': _clip((replyTo['from'] ?? '').toString(), 128),
        'text': _clip((replyTo['text'] ?? '').toString(), 1000),
        'fromName': _clip((replyTo['fromName'] ?? '').toString(), 80),
      };
    }
    await ref.collection('messages').add(msgData);
    return cid;
  }

  /// React to a message with an emoji. Only the caller's own key is changed,
  /// inside a transaction so concurrent reactions can't clobber each other.
  Future<void> reactToMessage(
      String cid, String messageId, String uid, String emoji) async {
    final msgRef = _convos.doc(cid).collection('messages').doc(messageId);
    final safeEmoji = emoji.length > 32 ? emoji.substring(0, 32) : emoji;
    await _db.runTransaction((tx) async {
      final snap = await tx.get(msgRef);
      if (!snap.exists) return;
      final reactions =
          Map<String, dynamic>.from((snap.data()?['reactions'] ?? {}) as Map);
      if (reactions[uid] == safeEmoji) {
        reactions.remove(uid);
      } else {
        reactions[uid] = safeEmoji;
      }
      tx.update(msgRef, {'reactions': reactions});
    });
  }

  /// Unsend a message (mark as deleted). Only the sender can do this.
  Future<void> unsendMessage(String cid, String messageId) async {
    await _convos
        .doc(cid)
        .collection('messages')
        .doc(messageId)
        .update({'deleted': true, 'text': ''});
  }

  /// Delete the entire conversation for both participants (messages + doc).
  Future<void> deleteConversation(String cid) async {
    final msgs = await _convos.doc(cid).collection('messages').get();
    final batch = _db.batch();
    for (final d in msgs.docs) {
      batch.delete(d.reference);
    }
    batch.delete(_convos.doc(cid));
    await batch.commit();
  }

  /// Forward a message to another user.
  Future<String> forwardMessage(
      AppUser me, String targetUid, String text) async {
    final forwardedText = '➡️ $text';
    return sendMessage(me.uid, targetUid, forwardedText);
  }

  /// Structured collab request.
  Future<String?> requestCollab(AppUser me, AppUser target,
      {String context = ''}) async {
    if (me.uid == target.uid) return null;
    final text = context.isNotEmpty
        ? 'wants to collab on "$context"'
        : 'wants to collab with you';
    final cid =
        await sendMessage(me.uid, target.uid, text, meta: {'isCollab': true});
    await _social.pushNotification(target.uid, {
      'type': 'collab',
      'actorUid': me.uid,
      'actor': me.asAuthor.toMap(),
      'text': 'sent you a collab request',
      'convoId': cid,
    });
    return cid;
  }

  /// Accept the collab request via the server endpoint (marks the conversation
  /// accepted and awards the one-time bonus atomically).
  Future<Map<String, dynamic>> acceptCollab(String cid) =>
      _credits.acceptCollab(cid);
}

final messageRepositoryProvider = Provider<MessageRepository>((ref) =>
    MessageRepository(ref.watch(firestoreProvider),
        ref.watch(socialRepositoryProvider), ref.watch(creditsApiProvider)));

final conversationsProvider = StreamProvider<List<Conversation>>((ref) {
  final auth = ref.watch(authStateProvider).value;
  if (auth == null) return Stream.value(const []);
  return ref.watch(messageRepositoryProvider).watchConversations(auth.uid);
});

final conversationProvider =
    StreamProvider.family<Conversation?, String>((ref, cid) =>
        ref.watch(messageRepositoryProvider).watchConversation(cid));

final threadProvider = StreamProvider.family<List<Message>, String>(
    (ref, cid) => ref.watch(messageRepositoryProvider).watchThread(cid));
