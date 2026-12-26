import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../models/app_user.dart';
import '../models/post.dart';
import 'firebase_providers.dart';
import 'social_api.dart';

/// Extract #hashtags → unique, lower-cased, with leading '#'.
List<String> parseHashtags(String text) {
  final matches = RegExp(r'#[\p{L}\p{N}_]+', unicode: true).allMatches(text);
  return matches.map((m) => m.group(0)!.toLowerCase()).toSet().toList();
}

/// Extract @mentions → unique lowercase handles (no @).
List<String> parseMentions(String text) {
  final matches = RegExp(r'@([a-zA-Z0-9_]+)').allMatches(text);
  return matches.map((m) => m.group(1)!.toLowerCase()).toSet().toList();
}

/// Same tokenizer as the web app and `/api/search`: lower-cased alphanumeric
/// tokens (2+ chars), deduped and capped at 20.
List<String> buildSearchTokens(String text) {
  if (text.trim().isEmpty) return const [];
  final matches = RegExp(r'[a-z0-9_]{2,}').allMatches(text.toLowerCase());
  final seen = <String>{};
  final out = <String>[];
  for (final m in matches) {
    final t = m.group(0)!;
    if (seen.add(t)) {
      out.add(t);
      if (out.length >= 20) break;
    }
  }
  return out;
}

class PostRepository {
  final FirebaseFirestore _db;
  final SocialApi _social;
  PostRepository(this._db, this._social);

  CollectionReference<Map<String, dynamic>> get _posts =>
      _db.collection('posts');

  Stream<List<Post>> watchFeed() => _posts
      .orderBy('createdAt', descending: true)
      .limit(50)
      .snapshots()
      .map((s) => s.docs.map((d) => Post.fromMap(d.id, d.data())).toList());

  Stream<List<Post>> watchUserPosts(String uid) => _posts
      .where('authorUid', isEqualTo: uid)
      .orderBy('createdAt', descending: true)
      .limit(50)
      .snapshots()
      .map((s) =>
          s.docs.map((d) => Post.fromMap(d.id, d.data())).toList());

  Stream<Post?> watchPost(String postId) => _posts
      .doc(postId)
      .snapshots()
      .map((d) => d.exists ? Post.fromMap(d.id, d.data()!) : null);

  Future<String> createPost(Map<String, dynamic> post) async {
    final content = (post['content'] ?? '').toString();
    final type = (post['type'] ?? '').toString();
    final hashtags = post['hashtags'] is List
        ? List<String>.from(post['hashtags'] as List)
        : parseHashtags(content);
    final tags = post['tags'] is List
        ? List<String>.from(post['tags'] as List)
        : const <String>[];
    final imageUrl = post['imageUrl'] is String &&
            (post['imageUrl'] as String).trim().startsWith('https://')
        ? (post['imageUrl'] as String).trim()
        : null;
    final tokens = buildSearchTokens([
      content,
      post['code']?.toString() ?? '',
      hashtags.join(' '),
      tags.join(' '),
      type,
    ].join(' '));

    // Whitelisted, rules-compatible payload. Counters start at 0 and are
    // maintained by Firestore rules / server; identity fields come from auth.
    final data = <String, dynamic>{
      'authorUid': post['authorUid'],
      'author': post['author'],
      'type': type,
      'content': content,
      'imageUrl': imageUrl,
      'hashtags': hashtags,
      'tags': tags,
      'searchTokens': tokens,
      'likes': 0,
      'commentsCount': 0,
      'createdAt': FieldValue.serverTimestamp(),
    };
    if (post['code'] is String && (post['code'] as String).isNotEmpty) {
      data['code'] = post['code'];
    }
    if (post['language'] is String && (post['language'] as String).isNotEmpty) {
      data['language'] = post['language'];
    }
    if (post['repostOf'] is Map) {
      data['repostOf'] = Map<String, dynamic>.from(post['repostOf'] as Map);
    }
    if (post['aiAnalysis'] != null) data['aiAnalysis'] = post['aiAnalysis'];

    final ref = await _posts.add(data);
    final authorUid = post['authorUid'] as String?;
    // postsCount is server-maintained (clients can no longer write it).
    if (authorUid != null) {
      await _social.trySyncPostsCount(targetUid: authorUid);
    }
    return ref.id;
  }

  /// Quote-repost: embeds a snapshot of the original.
  Future<String> repost(Post original, AppUser me, String quote) {
    final snapshot = {
      'postId': original.postId,
      'type': original.type,
      'content': original.content.length > 280
          ? original.content.substring(0, 280)
          : original.content,
      'author': original.author.toMap(),
      'imageUrl': original.imageUrl,
    };
    return createPost({
      'authorUid': me.uid,
      'author': me.asAuthor.toMap(),
      'type': original.type,
      'content': quote.trim(),
      'hashtags': parseHashtags(quote),
      'tags': me.techStack.take(2).toList(),
      'repostOf': snapshot,
    });
  }

  Future<void> deletePost(String postId) async {
    final snap = await _posts.doc(postId).get();
    final authorUid = snap.data()?['authorUid'] as String?;
    await _posts.doc(postId).delete();
    // Recount server-side (never client-decrement the counter).
    if (authorUid != null) {
      await _social.trySyncPostsCount(targetUid: authorUid);
    }
  }

  // --- Likes ---
  /// Toggle a post like atomically: the like doc and the denormalised counter
  /// change together, and repeated taps can never inflate the count.
  Future<void> setLike(String postId, String uid, bool liked) async {
    final postRef = _posts.doc(postId);
    final likeRef = postRef.collection('likes').doc(uid);
    await _db.runTransaction((tx) async {
      final likeSnap = await tx.get(likeRef);
      final postSnap = await tx.get(postRef);
      if (!postSnap.exists) return;
      final exists = likeSnap.exists;
      if (liked && !exists) {
        tx.set(likeRef, {'uid': uid, 'createdAt': FieldValue.serverTimestamp()});
        tx.update(postRef, {'likes': FieldValue.increment(1)});
      } else if (!liked && exists) {
        tx.delete(likeRef);
        final current = ((postSnap.data()?['likes'] ?? 0) as num).toInt();
        // Rules require the counter to change by exactly -1, so only touch it
        // when it is positive (keeps a stale like doc from failing the rule).
        if (current > 0) tx.update(postRef, {'likes': current - 1});
      }
    });
  }

  Stream<Set<String>> watchMyLikes(String uid) => _db
      .collectionGroup('likes')
      .where('uid', isEqualTo: uid)
      .snapshots()
      .map((s) {
        final ids = <String>{};
        for (final d in s.docs) {
          // likes/{uid} directly under a post → parent.parent is the post.
          final parent = d.reference.parent.parent;
          if (parent != null && parent.parent.id == 'posts') ids.add(parent.id);
        }
        return ids;
      });

  // --- Comments ---
  Stream<List<Comment>> watchComments(String postId) => _posts
      .doc(postId)
      .collection('comments')
      .orderBy('createdAt')
      .snapshots()
      .map((s) => s.docs.map((d) => Comment.fromMap(d.id, d.data())).toList());

  Future<String> addComment(String postId, Map<String, dynamic> comment) async {
    final text = (comment['text'] ?? '').toString().trim();
    if (text.isEmpty) {
      throw ArgumentError('Comment text is required');
    }
    if (text.length >= 2000) {
      throw ArgumentError('Comment is too long (max 2000 characters)');
    }
    final data = <String, dynamic>{
      'authorUid': comment['authorUid'],
      'author': comment['author'],
      'text': text,
      'likesCount': 0,
      'parentId': comment['parentId'],
      'createdAt': FieldValue.serverTimestamp(),
    };
    final ref = await _posts.doc(postId).collection('comments').add(data);
    await _posts
        .doc(postId)
        .update({'commentsCount': FieldValue.increment(1)}).catchError((_) {});
    return ref.id;
  }

  /// Toggle a comment like transactionally (like doc + counter together).
  Future<void> setCommentLike(
      String postId, String commentId, String uid, bool liked) async {
    final cRef = _posts.doc(postId).collection('comments').doc(commentId);
    final likeRef = cRef.collection('likes').doc(uid);
    await _db.runTransaction((tx) async {
      final likeSnap = await tx.get(likeRef);
      final cSnap = await tx.get(cRef);
      if (!cSnap.exists) return;
      final exists = likeSnap.exists;
      if (liked && !exists) {
        tx.set(likeRef, {'uid': uid, 'createdAt': FieldValue.serverTimestamp()});
        tx.update(cRef, {'likesCount': FieldValue.increment(1)});
      } else if (!liked && exists) {
        tx.delete(likeRef);
        final current = ((cSnap.data()?['likesCount'] ?? 0) as num).toInt();
        if (current > 0) tx.update(cRef, {'likesCount': current - 1});
      }
    });
  }

  /// Collection-group stream of comment likes by this user.
  Stream<Set<String>> watchMyCommentLikes(String uid) => _db
      .collectionGroup('likes')
      .where('uid', isEqualTo: uid)
      .snapshots()
      .map((s) {
        final ids = <String>{};
        for (final d in s.docs) {
          // likes/{uid} → parent is the comment doc → parent.parent is `comments`.
          final comment = d.reference.parent.parent;
          if (comment != null && comment.parent.parent.id == 'comments') {
            ids.add(comment.id);
          }
        }
        return ids;
      });
}

final postRepositoryProvider = Provider<PostRepository>((ref) => PostRepository(
      ref.watch(firestoreProvider),
      ref.watch(socialApiProvider),
    ));

final feedProvider = StreamProvider<List<Post>>(
    (ref) => ref.watch(postRepositoryProvider).watchFeed());

final myLikesProvider = StreamProvider<Set<String>>((ref) {
  final auth = ref.watch(authStateProvider).value;
  if (auth == null) return Stream.value(const {});
  return ref.watch(postRepositoryProvider).watchMyLikes(auth.uid);
});

final myCommentLikesProvider = StreamProvider<Set<String>>((ref) {
  final auth = ref.watch(authStateProvider).value;
  if (auth == null) return Stream.value(const {});
  return ref.watch(postRepositoryProvider).watchMyCommentLikes(auth.uid);
});

final postProvider =
    StreamProvider.family<Post?, String>((ref, postId) =>
        ref.watch(postRepositoryProvider).watchPost(postId));

final commentsProvider =
    StreamProvider.family<List<Comment>, String>((ref, postId) =>
        ref.watch(postRepositoryProvider).watchComments(postId));

final userPostsProvider =
    StreamProvider.family<List<Post>, String>((ref, uid) =>
        ref.watch(postRepositoryProvider).watchUserPosts(uid));
