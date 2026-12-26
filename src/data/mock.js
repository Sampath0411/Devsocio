// Static configuration for the DevSocio prototype. Live data comes from
// Firestore collections (PRD §8.3); only the small constant tables live here.

// Tech-stack tag → color, rendered as colorful pills (PRD §3.2.1).
// Tuned to stay AA-readable as text on paper/white surfaces.
export const STACK_COLORS = {
  React: '#087EA4',
  'Next.js': '#161513',
  TypeScript: '#1D4ED8',
  JavaScript: '#8A6400',
  Python: '#3776AB',
  Flutter: '#0369A1',
  Go: '#00758F',
  Rust: '#B4431B',
  Node: '#2E7D32',
  'Tailwind': '#0369A1',
  Firebase: '#B45309',
  AWS: '#C2410C',
  Figma: '#C4301A',
  Solidity: '#57534E',
  Swift: '#C2410C',
}

export const DEV_LEVELS = {
  Beginner: { color: '#0B7A45' },
  Builder: { color: '#2743F0' },
  Senior: { color: '#6D28D9' },
  Founder: { color: '#B45309' },
}

// Credits shop — PRD §5.2. Costs and effects are enforced server-side in
// /api/credits (`SPEND_ACTIONS`); keep labels/descriptions in sync with it.
export const REWARDS = [
  { id: 'r1', name: 'Featured Post', cost: 200, desc: 'Pin one of your posts in Explore for 24h', icon: 'Pin', spendKey: 'redeem_featured' },
  { id: 'r2', name: 'Profile Boost', cost: 150, desc: 'Boosted placement for 48h', icon: 'Rocket', spendKey: 'redeem_profile_boost' },
  { id: 'r3', name: 'Verified Badge', cost: 500, desc: 'Requests manual review for a verified badge', icon: 'BadgeCheck', spendKey: 'redeem_verified_badge' },
  { id: 'r4', name: 'Custom AI Persona', cost: 300, desc: 'Unlock a custom AI persona flag for your profile', icon: 'Bot', spendKey: 'redeem_ai_persona' },
  { id: 'r5', name: 'Profile Theme', cost: 100, desc: 'Unlock premium profile themes', icon: 'Palette', spendKey: 'redeem_theme' },
  { id: 'r6', name: '"Top Dev" Badge', cost: 1000, desc: 'Permanent Top Dev badge on your profile', icon: 'Crown', spendKey: 'redeem_top_dev' },
  { id: 'r7', name: 'Extra Credits', cost: 80, desc: 'Exchange 80 credits for 50 credits back (net -30)', icon: 'Zap', spendKey: 'redeem_extra_credits' },
]

// Earning rules — PRD §5.1 (enforced server-side in /api/credits).
export const EARN_RULES = [
  { action: 'Sign up', amount: 100 },
  { action: 'Complete profile', amount: 50 },
  { action: 'First post published', amount: 30 },
  { action: 'Daily login', amount: 5 },
  { action: 'Post gets 10 likes', amount: 20 },
  { action: 'Post gets 50 likes', amount: 50 },
  { action: 'Collab request accepted', amount: 40 },
  { action: 'Refer a friend (signs up)', amount: 150 },
  { action: 'Weekly streak (7 days)', amount: 100 },
]

// `icon` maps to a key in TYPE_ICONS (src/components/postTypes.js).
export const POST_TYPES = [
  { type: 'Code Snippet', icon: 'Code2', tint: '#2743F0', ai: 'AI explains the code in 1 line' },
  { type: 'Project Showcase', icon: 'ImageIcon', tint: '#0B7A45', ai: 'AI rates the project concept' },
  { type: 'Idea Post', icon: 'Lightbulb', tint: '#B45309', ai: 'AI gives market score + feedback' },
  { type: 'Dev Meme', icon: 'Smile', tint: '#BE185D', ai: 'AI detects if it’s actually funny' },
  { type: 'Question / Help', icon: 'HelpCircle', tint: '#1A5FC4', ai: 'AI suggests a first answer' },
  { type: 'Opinion / Take', icon: 'Flame', tint: '#C2410C', ai: 'AI finds counter-arguments' },
]
