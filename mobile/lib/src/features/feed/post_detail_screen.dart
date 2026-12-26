import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:timeago/timeago.dart' as timeago;

import '../../core/theme.dart';
import '../../data/api_error.dart';
import '../../data/post_repository.dart';
import '../../data/social_repository.dart';
import '../../data/user_repository.dart';
import '../../models/post.dart';
import '../../widgets/avatar.dart';
import '../../widgets/post_card.dart';
import '../../widgets/ui.dart';

class PostDetailScreen extends ConsumerStatefulWidget {
  final String postId;
  const PostDetailScreen({super.key, required this.postId});
  @override
  ConsumerState<PostDetailScreen> createState() => _PostDetailScreenState();
}

class _PostDetailScreenState extends ConsumerState<PostDetailScreen> {
  final _comment = TextEditingController();
  bool _sending = false;

  @override
  void dispose() {
    _comment.dispose();
    super.dispose();
  }

  Future<void> _send(Post post) async {
    final me = ref.read(currentUserProvider).value;
    final text = _comment.text.trim();
    if (me == null || text.isEmpty) return;
    if (text.length >= 2000) {
      showToast(context, 'Comment is too long (max 2000 characters).',
          error: true);
      return;
    }
    if (me.banned) {
      showToast(context, 'Your account cannot comment.', error: true);
      return;
    }
    setState(() => _sending = true);
    try {
      await ref.read(postRepositoryProvider).addComment(post.postId, {
        'authorUid': me.uid,
        'author': me.asAuthor.toMap(),
        'text': text,
      });
      _comment.clear();
      final social = ref.read(socialRepositoryProvider);
      // Notify post author.
      if (post.authorUid != me.uid) {
        social.pushNotification(post.authorUid, {
          'type': 'comment',
          'actor': me.asAuthor.toMap(),
          'text': 'commented on your post',
          'postId': post.postId,
        });
      }
      // Notify @mentions.
      final users = ref.read(usersProvider).value ?? const [];
      final notified = <String>{};
      for (final handle in parseMentions(text)) {
        final hit = users.where((u) => u.username.toLowerCase() == handle);
        if (hit.isNotEmpty &&
            hit.first.uid != me.uid &&
            hit.first.uid != post.authorUid &&
            notified.add(hit.first.uid)) {
          social.pushNotification(hit.first.uid, {
            'type': 'mention',
            'actor': me.asAuthor.toMap(),
            'text': 'mentioned you in a comment',
            'postId': post.postId,
          });
        }
      }
    } catch (e) {
      if (mounted) {
        showToast(context, friendlyError(e, fallback: 'Could not post comment.'),
            error: true);
      }
    } finally {
      if (mounted) setState(() => _sending = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final postAsync = ref.watch(postProvider(widget.postId));
    final commentsAsync = ref.watch(commentsProvider(widget.postId));
    final me = ref.watch(currentUserProvider).value;

    return Scaffold(
      appBar: AppBar(title: const Text('Post')),
      body: postAsync.when(
        loading: () => const Center(child: CircularProgressIndicator()),
        error: (e, _) => Center(
            child: Text(friendlyError(e, fallback: 'Could not load this post.'))),
        data: (post) {
          if (post == null) {
            return const Center(
                child: Text('This post no longer exists.',
                    style: TextStyle(color: AppColors.textMuted)));
          }
          return Column(
            children: [
              Expanded(
                child: ListView(
                  children: [
                    PostCard(post: post, showOpenButton: false),
                    const Divider(color: AppColors.border),
                    const Padding(
                      padding: EdgeInsets.fromLTRB(16, 4, 16, 8),
                      child: Text('Comments',
                          style: TextStyle(
                              fontWeight: FontWeight.w700, fontSize: 15)),
                    ),
                    commentsAsync.when(
                      loading: () => const Padding(
                          padding: EdgeInsets.all(20),
                          child: Center(child: CircularProgressIndicator())),
                      error: (e, _) => const SizedBox.shrink(),
                      data: (comments) {
                        if (comments.isEmpty) {
                          return const Padding(
                            padding: EdgeInsets.all(24),
                            child: Center(
                                child: Text('No comments yet — start the thread.',
                                    style: TextStyle(color: AppColors.textMuted))),
                          );
                        }
                        return Column(
                          children: [
                            for (final c in comments)
                              _CommentTile(postId: post.postId, comment: c),
                          ],
                        );
                      },
                    ),
                    const SizedBox(height: 12),
                  ],
                ),
              ),
              if (me != null)
                SafeArea(
                  top: false,
                  child: Padding(
                    padding: const EdgeInsets.fromLTRB(12, 6, 12, 6),
                    child: Row(
                      children: [
                        Expanded(
                          child: TextField(
                            controller: _comment,
                            minLines: 1,
                            maxLines: 4,
                            maxLength: 1999,
                            decoration: const InputDecoration(
                                hintText: 'Add a comment... @mention someone',
                                counterText: ''),
                          ),
                        ),
                        const SizedBox(width: 8),
                        IconButton(
                          icon: _sending
                              ? const SizedBox(
                                  width: 18,
                                  height: 18,
                                  child:
                                      CircularProgressIndicator(strokeWidth: 2))
                              : const Icon(Icons.send, color: AppColors.primary),
                          onPressed: _sending ? null : () => _send(post),
                        ),
                      ],
                    ),
                  ),
                ),
            ],
          );
        },
      ),
    );
  }
}

class _CommentTile extends ConsumerStatefulWidget {
  final String postId;
  final Comment comment;
  const _CommentTile({required this.postId, required this.comment});

  @override
  ConsumerState<_CommentTile> createState() => _CommentTileState();
}

class _CommentTileState extends ConsumerState<_CommentTile> {
  bool _busy = false;

  Future<void> _toggleLike(bool liked) async {
    final me = ref.read(currentUserProvider).value;
    if (me == null || _busy) return;
    setState(() => _busy = true);
    try {
      await ref
          .read(postRepositoryProvider)
          .setCommentLike(widget.postId, widget.comment.id, me.uid, !liked);
    } catch (e) {
      if (mounted) {
        showToast(context, friendlyError(e, fallback: 'Could not update like.'),
            error: true);
      }
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final me = ref.watch(currentUserProvider).value;
    final likedIds = ref.watch(myCommentLikesProvider).value ?? const <String>{};
    final liked = likedIds.contains(widget.comment.id);
    final c = widget.comment;
    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          GestureDetector(
            onTap: () => context.push('/profile/${c.author.username}'),
            child: Avatar(url: c.author.avatar, size: 34),
          ),
          const SizedBox(width: 10),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    Flexible(
                      child: Text(c.author.displayName,
                          overflow: TextOverflow.ellipsis,
                          style: const TextStyle(
                              fontWeight: FontWeight.w600, fontSize: 13)),
                    ),
                    const SizedBox(width: 6),
                    if (c.createdAtDate != null)
                      Text(timeago.format(c.createdAtDate!),
                          style: const TextStyle(
                              color: AppColors.textMuted, fontSize: 11)),
                  ],
                ),
                const SizedBox(height: 2),
                Text(c.text),
              ],
            ),
          ),
          GestureDetector(
            onTap: me == null ? null : () => _toggleLike(liked),
            child: Column(
              children: [
                Icon(
                  liked ? Icons.favorite : Icons.favorite_border,
                  size: 16,
                  color: liked ? AppColors.danger : AppColors.textMuted,
                ),
                Text('${c.likesCount}',
                    style: const TextStyle(
                        fontSize: 11, color: AppColors.textMuted)),
              ],
            ),
          ),
        ],
      ),
    );
  }
}
