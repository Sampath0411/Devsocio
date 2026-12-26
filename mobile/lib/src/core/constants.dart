import 'package:flutter/material.dart';
import 'theme.dart';

/// Public support inbox used for account-deletion requests (no personal/admin
/// email is hardcoded in the client).
const kSupportEmail = 'support@devsocio.app';

/// Platform owner UID. Mirrors `OWNER_UID` in web `src/lib/auth.js` and the
/// owner branch in `firestore.rules`; owner status is never derived from email.
const kOwnerUid = 'MQfcNaP1wwfe7v9ZOxwLtsbuRqn2';

/// The six DevSocio post types (mirrors src/components/postTypes.jsx).
class PostType {
  final String label;
  final IconData icon;
  final Color tint;
  const PostType(this.label, this.icon, this.tint);
}

const kPostTypes = <PostType>[
  PostType('Code Snippet', Icons.code, AppColors.primary),
  PostType('Project Showcase', Icons.rocket_launch, AppColors.accent),
  PostType('Idea Post', Icons.lightbulb_outline, AppColors.warning),
  PostType('Dev Meme', Icons.sentiment_very_satisfied, AppColors.danger),
  PostType('Question / Help', Icons.help_outline, AppColors.success),
  PostType('Opinion / Take', Icons.local_fire_department, AppColors.orange),
];

PostType postTypeFor(String label) =>
    kPostTypes.firstWhere((t) => t.label == label, orElse: () => kPostTypes[0]);

const kDevLevels = ['Builder', 'Maker', 'Founder'];

const kStoryReactions = ['🚀', '💀', '🔥', '🤯', '👾', '✅'];

const kTechStackOptions = [
  'React', 'Vue', 'Angular', 'Svelte', 'Next.js', 'Node.js', 'Express',
  'Python', 'Django', 'Flask', 'FastAPI', 'TypeScript', 'JavaScript',
  'Go', 'Rust', 'Java', 'Kotlin', 'Swift', 'Flutter', 'Dart',
  'C++', 'C#', '.NET', 'Ruby', 'Rails', 'PHP', 'Laravel',
  'PostgreSQL', 'MongoDB', 'Firebase', 'Supabase', 'GraphQL',
  'Docker', 'Kubernetes', 'AWS', 'GCP', 'TailwindCSS', 'Figma',
];

/// Credit shop items. Costs and effects are enforced server-side in
/// `/api/credits` (`SPEND_ACTIONS`) — keep `spendKey` in sync with it.
class Reward {
  final String spendKey;
  final String title;
  final String description;
  final int cost;
  final IconData icon;
  const Reward(
      this.spendKey, this.title, this.description, this.cost, this.icon);
}

const kRewards = <Reward>[
  Reward('redeem_featured', 'Featured Post', 'Feature one of your posts for 24h', 200,
      Icons.push_pin),
  Reward('redeem_profile_boost', 'Profile Boost', 'Boosted placement for 48h', 150,
      Icons.trending_up),
  Reward('redeem_verified_badge', 'Verified Badge',
      'Requests manual review for a verified badge', 500, Icons.verified),
  Reward('redeem_ai_persona', 'Custom AI Persona',
      'Unlock a custom AI persona for your profile', 300, Icons.auto_awesome),
  Reward('redeem_extra_credits', 'Extra Credits',
      'Exchange 80 credits for 50 credits back (net -30)', 80, Icons.bolt),
  Reward('redeem_theme', 'Profile Theme', 'Unlock premium profile themes', 100,
      Icons.palette),
  Reward('redeem_top_dev', 'Top Dev Badge', 'Permanent Top Dev badge on your profile', 1000,
      Icons.workspace_premium),
];
