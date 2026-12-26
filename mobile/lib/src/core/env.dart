/// Runtime configuration. Pass overrides at build time with --dart-define, e.g.
///   flutter run --dart-define=API_BASE=https://devsocio.vercel.app \
///               --dart-define=WEB_BASE_URL=https://devsocio-8f0c0.web.app \
///               --dart-define=CLOUDINARY_CLOUD=xxx \
///               --dart-define=CLOUDINARY_PRESET=yyy
///
/// API_BASE must point at the deployed web app that hosts the Vercel /api/*
/// serverless functions (credits, social, ai, agent). All AI and privileged
/// actions go through those authenticated proxies — the mobile client never
/// holds a provider API key.
class Env {
  /// Base URL of the deployed DevSocio web app (hosts /api/* on Vercel).
  static const apiBase = String.fromEnvironment(
    'API_BASE',
    defaultValue: 'https://devsocio.vercel.app',
  );

  /// Canonical public web origin, used for share links and deep links.
  static const webBaseUrl = String.fromEnvironment(
    'WEB_BASE_URL',
    defaultValue: 'https://devsocio-8f0c0.web.app',
  );

  static const cloudinaryCloud =
      String.fromEnvironment('CLOUDINARY_CLOUD', defaultValue: '');
  static const cloudinaryPreset =
      String.fromEnvironment('CLOUDINARY_PRESET', defaultValue: '');

  static bool get cloudinaryEnabled =>
      cloudinaryCloud.isNotEmpty && cloudinaryPreset.isNotEmpty;

  static String get creditsUrl => '$apiBase/api/credits';
  static String get socialUrl => '$apiBase/api/social';
  static String get adminCreditsUrl => '$apiBase/api/adminCredits';
  static String get aiUrl => '$apiBase/api/ai';
  static String get agentUrl => '$apiBase/api/agent';

  /// Public web URL for a post (used by share + link previews).
  static String postUrl(String postId) => '$webBaseUrl/post/$postId';

  /// Public web URL for a user's profile.
  static String profileUrl(String username) => '$webBaseUrl/u/$username';
}
