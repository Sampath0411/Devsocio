import 'app_user.dart';
import 'timestamp_util.dart';

/// ideas/{ideaId} — contract fields: `title`, `body`, optional `tags`,
/// `invested`, `comments`.
class Idea {
  final String ideaId;
  final String title;
  final String body;
  final List<String> tags;
  final String authorUid;
  final AuthorRef author;
  final int invested;
  final int comments;
  final double? aiScore;
  final List<String> strengths;
  final List<String> weaknesses;
  final List<String> competitors;
  final dynamic createdAt;

  const Idea({
    required this.ideaId,
    required this.title,
    required this.body,
    this.tags = const [],
    required this.authorUid,
    required this.author,
    required this.invested,
    required this.comments,
    required this.aiScore,
    required this.strengths,
    required this.weaknesses,
    required this.competitors,
    required this.createdAt,
  });

  /// Legacy alias for older docs that stored a single `description`.
  String get description => body.isNotEmpty ? body : title;

  DateTime? get createdAtDate => tsToDate(createdAt);

  factory Idea.fromMap(String id, Map<String, dynamic> m) => Idea(
        ideaId: id,
        title: (m['title'] ?? '') as String,
        body: ((m['body'] ?? m['description'] ?? '') as String),
        tags: List<String>.from((m['tags'] ?? const []) as List),
        authorUid: (m['authorUid'] ?? '') as String,
        author: AuthorRef.fromMap(
            m['author'] is Map ? Map<String, dynamic>.from(m['author']) : null),
        invested: ((m['invested'] ?? 0) as num).toInt(),
        comments: ((m['comments'] ?? 0) as num).toInt(),
        aiScore: m['aiScore'] == null ? null : (m['aiScore'] as num).toDouble(),
        strengths: List<String>.from((m['strengths'] ?? const []) as List),
        weaknesses: List<String>.from((m['weaknesses'] ?? const []) as List),
        competitors: List<String>.from((m['competitors'] ?? const []) as List),
        createdAt: m['createdAt'],
      );
}
