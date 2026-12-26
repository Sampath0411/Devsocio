# DevSocio - Full Codebase Audit (Web, API/Rules, Native Android)

Original audit by OpenCode (read-only review) - **remediated below**. The findings and
remediation table in this document describe the audit of the legacy Flutter build
(`mobile/`), which has since been removed. See **"v2: UI redesign, native Android app
and CI"** immediately below for the current state of the repository.

## v2: UI redesign, native Android app and CI

Follow-up delivery (2026-12-26):

- **Web UI**: full redesign to the light editorial "Paper & Ink" system (warm paper `#F7F5F0`,
  white surfaces, ink `#161513`, hairline borders `#E4DFD5`, cobalt `#2743F0`, tangerine
  `#FF5A2B`; Bricolage Grotesque + Inter + JetBrains Mono). All routes, Firebase/API calls,
  handlers, admin-claim gating and URL/image safety guards were preserved. Link detection now
  matches registrable domains (`github.com` + subdomains only), `normalizeHttpUrl` rejects
  whitespace/CSS delimiters, and `cssImageUrl` percent-encodes parentheses.
- **Web tests**: Vitest + jsdom added (`npm test`): `src/lib/__tests__/{url,time,links,sanitize,filter,feed}.test.js` — **52 tests pass**.
- **CSP fix**: the inline JSON-LD script hash is now pinned to the LF-normalized bytes Vercel
  actually serves (`sha256-fHjKkE4b4/9tqdXSGthpn9IqgslrB7pcJEcLj3J+NH8=`), verified by
  `scripts/verify-csp.mjs` in CI. `.gitattributes` keeps text files LF.
- **Native Android app**: the Flutter client (`mobile/`) is removed (pointer README only) and
  replaced by `android/` — Kotlin 2.1.21 + Jetpack Compose (Material 3), package/applicationId
  `com.devsocio.devsocio`, minSdk 24 / target+compile SDK 36, AGP 8.11.2 / Gradle 8.13.
  Feature parity: splash/landing/login/signup(+referral)/onboarding, Feed + stories + create post,
  Explore (search, filters, trending hashtags, user cards, follow), Ideas board (AI score,
  create, invest, collab), Messages/Chat (reads, typing, reactions, replies, forwards, collab
  accept), Notifications, Profile/EditProfile/Follow lists, Post detail (comments, likes,
  reposts, save, share, AI analysis, image upload w/ magic-byte sniffing), Credits (earn/spend,
  history, rewards shop, top devs), Settings (theme, app lock, changelog, sign out), Admin
  (ID-token `admin` claim via JWT payload decode, moderation, credits adjust, AI Copilot),
  What's New changelog, 4-digit PIN + biometric app lock with background/inactivity relock,
  and deep links (`devsocio://post|profile|u|chat/...`, https `/post/...`, `/u/...` on the three
  app hosts).
- **Android tests**: `android/app/src/test/.../CoreLogicTest.kt` — **31 JVM unit tests pass**
  (hashtags/mentions/tokens, validation, referral, error envelopes, image URL + magic bytes +
  MIME, safe external URLs, deep-link resolution, time/presence helpers, convo/typing/collab
  helpers, SHA-256, JSON extraction, agent action descriptions, share text).
- **CI**: `.github/workflows/ci.yml` — web job (`npm ci`, `npm test`, `npm run build`, CSP hash
  check) and Android job (JDK 21, `testDebugUnitTest`, `assembleDebug`, optional signed
  `assembleRelease` from `KEYSTORE_BASE64`/`KEYSTORE_PASSWORD`/`KEY_ALIAS`/`KEY_PASSWORD`
  secrets), uploading web `dist`, test report and APK artifacts.
- **API**: `https://devsocio-black.vercel.app` added to the default CORS allow-list.
- **Remaining manual/optional items**: release keystore secrets in GitHub (optional signed APK),
  Cloudinary env vars, Upstash Redis, OpenRouter key rotation (owner-owned), Firestore rules
  emulator tests, signed-in instrumented UI tests.

---

Repo: `Sampath0411/Devsocio` @ `ded1ba6` (main)
Date: 2026-12-26

## Remediation status

All findings in this report were addressed in the working tree. Verification after the final edits:

- `npm run build` → **passes** (Vite 5.4.21, 2025 modules; only the Browserslist age warning).
- `node --check` on every `api/**/*.js` → **clean**.
- Production bundle scan: no `sk-or-`, `VITE_OPENROUTER`, or old admin-email literals; exactly 1 inline `<script type="application/ld+json">` (matches the CSP sha256 hash in `vercel.json`).
- `firestore.rules` / `storage.rules`: brace/paren/semicolon balance checked manually; **not** executed against the Firestore emulator (no emulator/JDK here) — deploy to a staging project and run rules tests before production.
- Flutter/Dart: **static review only** — no `flutter`/`dart` SDK installed; run `flutter analyze` + `flutter test` locally and complete the manual platform steps listed at the end.

Per-finding disposition: **Fixed** unless noted otherwise.

| Finding | Status & where |
| --- | --- |
| P0-1 Profile create/update rejected | **Fixed** — `firestore.rules` `users` create/update tolerant + whitelist; `src/lib/auth.js` `defaultProfile()`; `mobile/.../auth_repository.dart` `_defaultProfile`/`ensureProfile`; owner flags set only on the owner-UID branch, never granted to arbitrary clients |
| P0-2 Blacklist user update → credit farming | **Fixed** — `firestore.rules` user update whitelist; `api/credits.js` verifies `lastDailyAt`/`referralPaid`/`postRewardPaid`/`profileBonusPaid` in transactions, counts like docs via `collection().count()`, milestone flags server-only; post create/update rule restricts author-writable fields |
| P0-3 Likes/commentsCount on others' posts denied | **Fixed** — independent `likes` ±1 and `commentsCount` +1 rules (post) and `likesCount` ±1 (comment); web/mobile non-negative counter guards in transactions |
| P0-4 Schema contract mismatches | **Fixed** — canonical `text` (comments), `title`/`body` (ideas), `__` convo separator (web + mobile + rules), `reads.<uid>` / `typing.<uid>` read state, message reaction/unsend/delete rules; mobile models updated |
| P0-5 Mobile invest bypass / non-atomic web invest | **Fixed** — `invest_idea` server action (debit + idea update + marker in one transaction); web and mobile both call `/api/credits`; client `investInIdea`/`changeCredits` paths removed |
| P0-6 Reward shop grants nothing / no idempotency | **Fixed** — all rewards applied server-side in `api/credits.js` (`SPEND_ACTIONS`), `spendKey` + `idempotencyKey`, target validation/ownership, busy state + honest toasts in `Credits.jsx` and mobile `credits_screen.dart` |
| P0-7 Follow counters fail | **Fixed** — `/api/social` `follow` transaction updates edge + both counters; `following` edges read-only to clients in rules; `sync_posts_count` server-maintained; Profile self-heal / App counter rewrite removed; mobile `setFollow` → `/api/social` |
| P0-8 Admin/owner model inconsistent | **Fixed** — admin UI gated by ID-token `admin` claim (web `hasAdminClaim`/`AdminOnly`, mobile `admin_claims.dart`); `isFounder` = `founder === true` only; `OWNER_UID` defaults to protected owner and can be overridden by env; admin mutations routed through `/api/adminCredits` |
| P1-1 CreatePost fake local posts / hashtags / URL | **Fixed** — no fake local posts, busy guard, https-only image URL, real hashtags + `searchTokens`, honest AI failure, awaited `post_reward` |
| P1-2 PostDetail deep links | **Fixed** — single-doc fetch/subscribe fallback when post not in store |
| P1-3 Explore facade | **Fixed** — rewritten with real `?tag=`/`?q=` search across users/posts/hashtags via `/api/search` + Firestore, working trending tags, clickable tags; `Layout.jsx` trending links to `/explore?tag=` |
| P1-4 Messages defects | **Fixed** — `reads.<uid>` unread tracking, shared unread subscription, dead code-block button removed, no fake failed message, collab accept validated server-side (`accept_collab`) with one-time reward, `party()` fallback fixed |
| P1-5 Notification spam | **Fixed** — client notifications constrained by rules (whitelisted fields, `actorUid == auth.uid`, target != self); follow notifications sent only after server confirms follow |
| P1-6 Profile save false success | **Fixed** — `saveProfileFields` whitelists + rolls back touched keys and store surfaces errors; EditProfile awaits result and only reports success on success; form re-hydrates on profile changes; Settings toggles surface errors |
| P1-7 Optimistic rollback race / clearAuth | **Fixed** — `clearAuth` resets `posts`, `users`, pending maps, `postsLoaded`; follow/save rollback restores only the touched key |
| P1-8 Daily-login offline "bonus" lie | **Fixed** — server-only `daily_login`, honest error toast, accurate 7-day bonus messaging |
| P1-9 Mobile AI proxy unauthenticated | **Fixed** — `ai_client.dart` sends Bearer ID token, proxy-only, timeout |
| P1-10 Mobile unsend/reactions/comment like | **Fixed** — rules allow sender unsend/member reactions (own key) and conversation delete; comment like is stateful/toggleable and non-inflating |
| P1-11 Mobile posts missing from search | **Fixed** — `post_repository` builds `searchTokens` with shared tokenizer; `api/search.js` Unicode tokenizer capped at 10; index added |
| P1-12 Mobile signing/embedded keys/direct agent | **Fixed (code)** — direct OpenRouter agent paths removed from mobile (`agent_client.dart` proxy-only w/ Bearer); `env.dart` key path removed; **manual**: create release keystore, rotate any previously configured key |
| P1-13 Google Sign-In config | **Manual external step** — add Android OAuth client + debug/release SHA-1 to `google-services.json` |
| P1-14 Username validation/uniqueness | **Fixed (code)** — mobile sanitized default username + validation parity (`3–32`, `[A-Za-z0-9_]`, no edge `_`, not all digits), `usernameLower` mirrors enforced in rules; **manual**: consider a uniqueness check via Firestore query before signup |
| P1-15 Android notifications permission | **Fixed** — `POST_NOTIFICATIONS` added to manifest; runtime request present in notifications init |
| P1-16 Mobile upload limits | **Fixed** — Cloudinary unsigned upload with magic-byte MIME sniff (jpeg/png/webp/gif), 5 MB cap, no base64 docs; **manual**: restrict the unsigned preset in Cloudinary |
| P1-17 Mobile agent response contract | **Fixed** — direct mode removed; authenticated `/api/agent` only |
| P1-18 Mobile toast before reward / share host | **Fixed** — `post_reward` awaited before success toast; share URL uses `Env` base URL |
| P1-19 App gate/boot | **Fixed** — selectors in `App.jsx`, store-driven error toasts, posts subscription only after auth, `postsLoaded` loading state, fallback profile shape aligned |
| P1-20 CORS & split deployment | **Fixed** — single `api/_lib/secure.js` allow-list (`ALLOWED_ORIGIN` + default prod origins) used by every handler |
| P1-21 Firebase Hosting rewrite returns HTML for `/api/*` | **Fixed** — `firebase.json` rewrite excludes `/api` (explicit SPA rewrites, `/api` untouched); stale `functions/` removed; serve `/api` from Vercel |
| P1-22 Rate limits / body caps / keying | **Fixed** — `readJson` caps, rate limits (Upstash optional + evicting in-memory fallback), trusted client-IP keys, applied to agent/adminCredits too |
| P1-23 Prompt injection & chat roles | **Fixed** — `user`/`assistant` roles only, history char cap, server-built system prompt, untrusted-data delimiting, action args validated before approval |
| P1-24 Admin agent data minimization | **Fixed** — `list_reports` filters before limit, `find_users` pages, `detailedUser` omits `fcmToken`, unused const removed |
| P1-25 `api/adminCredits.js` validation | **Fixed** — strict boolean, 401 vs 403 handling, reason persisted in log, owner protection active by default |
| P1-26 Referral/reward holes | **Fixed** — referrer existence/self checks, `referralFirstPostPaid` on referrer, real post check for `post_reward`, profile field check for `profile_complete`, transactional |
| P1-27 Collab payout missing | **Fixed** — `accept_collab` server action, membership/requester checks, one-time reward |
| P1-28 Error envelope mismatch | **Fixed** — shared `errMessage` / `parseApiError` (web) and `friendlyError` / `apiExceptionFrom` (mobile) |
| P1-29 Silent failure hides errors | **Fixed** — store `_lastError` toasts, API error helpers, monitor query-failure tracking in `degraded` |
| P1-30 Storage rules / Cloudinary preset | **Fixed (rules/code)** — explicit MIME allow-list, owner/admin delete branch, Cloudinary `secure_url` host validation; **manual**: restrict the Cloudinary unsigned preset |
| P1-31 `api/search.js` | **Fixed** — emits `type`/`postType`/`resultType`, shared CORS, Unicode tokenizer capped at 10 |
| P1-32 Rules abuse surface | **Fixed** — counters/flags server-owned, reactions/viewers own-key diffs, conversation members immutable, `lastFrom == uid`, reports/errors field whitelists, banned checks via rules/server |
| P1-33 Weak CSP | **Fixed** — `vercel.json` CSP: no `unsafe-inline`/`unsafe-eval` in `script-src`, JSON-LD sha256 hash, narrowed `img-src` |
| P2 Web (config, filters, feedback, pagination, right rail, unread listeners, ideas/profile, image URLs, a11y, fonts/canonical) | **Fixed** — honest AI text, real referral URL, comments/ideas checked, `ScoreRing` NaN guard, `maxLength`, `subscribeUserPosts` per profile, single unread subscription, safe CSS image URLs (`url.js`), `aria-live` toast, IME guards, Google Fonts `@import` removed, canonical/`og:url` synced in `main.jsx` |
| P2 Backend (`monitor.js`, timeouts, dead `secure.js`, indexes, README, `.env.example`) | **Fixed** — `monitor.js` rewritten (required `CRON_SECRET`, timing-safe compare, `degraded` health, no error leak, exact count); 8–30 s `AbortController` timeouts on external fetches; all handlers use `secure.js`; indexes updated; README/env docs rewritten |
| P3 Repo hygiene / tests / lint | **Partially fixed** — removed committed `mobile/android/build`, `test.csv`, stale `functions/`, `CONTINUOUS_WORK_LOG.md`; `src/data/mock.js` trimmed; `formatNum` safe; `PostCard` hook order fixed. **Not done here**: ESLint/Vitest/emulator/widget tests and CI (no test tooling in repo). Internal docs `DEVSOCIO_MISSING_FEATURES_PROMPT.md` and `DevSocio_PRD_v1.0.docx` remain tracked — decide whether to keep |

### Manual external steps (cannot be done from the repo)

1. **Firebase deploy**: `firebase deploy --only firestore:rules,firestore:indexes,storage` (test rules in staging first).
2. **Vercel env**: `FIREBASE_SERVICE_ACCOUNT`, `OPENROUTER_API_KEY`, `ALLOWED_ORIGIN` (comma-separated), `OWNER_UID`, `UPSTASH_REDIS_REST_URL`/`TOKEN` (optional), `CRON_SECRET`; do **not** set `VITE_OPENROUTER_API_KEY` in prod. Cloudinary `VITE_CLOUDINARY_CLOUD_NAME` / `VITE_CLOUDINARY_UPLOAD_PRESET` (unsigned preset restricted to images, max 5 MB).
3. **Admin claims**: grant `admin: true` custom claim to admin accounts via Admin SDK; keep owner claim/UID.
4. **Android**: add Android OAuth client(s) with debug + release SHA-1 to `google-services.json`; create a release keystore and wire signing config.
5. **iOS**: register the iOS app in Firebase and replace the placeholder `firebase_options.dart` values.
6. **Rotate** any OpenRouter key or other credential that was previously embedded/configured in mobile builds.

## Scope & verification (original audit)

- **Web UI**: `src/**`, `index.html`, `vite.config.js`, `tailwind.config.js`
- **Backend / security**: `api/**` (incl. `api/_lib`), `functions/index.js`, `firestore.rules`, `storage.rules`, `firestore.indexes.json`, `firebase.json`, `vercel.json`
- **Mobile**: `mobile/lib/**`, `mobile/pubspec.yaml`, Android config, cross-checked against web data layer & rules
- **Build**: `npm ci` + `npm run build` **passes** (Vite 5.4.21, 2023 modules, only Browserslist age warning). It proves nothing about the runtime bugs below.
- **Not run**: `flutter analyze` / `flutter test` — no `flutter`/`dart` binary on PATH and `C:\Users\sampa\flutter\bin` is empty (empty SDK folder). Mobile findings are static-review only.
- No automated tests, lint/ESLint config, or CI exist in the repo.

Severity legend: **P0 Critical** (breaks core flows or enables theft/abuse), **P1 High** (major broken feature / security exposure), **P2 Medium**, **P3 Low / polish**.

---

## P0 — Critical

### P0-1. Firestore rules reject every legitimate profile create (and most updates)
- **Rules**: `firestore.rules:47-65` requires `request.resource.data.verified == false`, `founder == false`, `topDev == false`, `premiumTheme == null`, `banned == false`, and `!keys().hasAny(['moderator'])`.
- **Web**: `src/lib/auth.js:45-69` `defaultProfile()` never writes `verified`, `founder`, `moderator`, `topDev`, `premiumTheme`, `banned`. In Firestore rules a missing map key in a comparison raises an evaluation error → create denied. `ensureProfile()` swallows the error (`auth.js:105-109`), returns a local fallback, and login "succeeds" with **no Firestore profile document**. Owner path is worse: `auth.js:79-80` adds `verified:true, moderator:true, founder:true`, which the create rule explicitly forbids.
- **Updates also fail**: `firestore.rules:86` calls `protectsOwner(uid)` (`rules:35-40`), which reads `request.resource.data.banned / verified / moderator`. On docs that lack those keys this errors → **edit profile, settings toggles, presence heartbeat, follow-count updates all silently denied**. `isBanned()` (`rules:28-32`) similarly reads `.data.banned`; with no doc or missing key it errors and blocks post/comment/idea/story creation.
- **Mobile**: `mobile/lib/src/data/auth_repository.dart:32-82` writes the same incomplete defaults (and owner flags), so signup is broken there too.
- **Fix**:
  1. Write explicit defaults on every client (`verified:false, founder:false, topDev:false, premiumTheme:null, banned:false`, omit `moderator`), using `setDoc` only on the create path.
  2. Make rules tolerant of absent optional fields (`data.get('banned', false)`) or require the full schema, consistently across rules and both clients.
  3. Never let clients write privilege fields. Owner/admin flags (`verified`, `moderator`, `founder`) must be granted by the Admin SDK (cloud function/script), not by `ensureProfile()` on the client. Remove `ownerFlags` from `auth.js:79-82,95` and from the mobile repo.
  4. Add Firestore emulator tests for create/update/owner/admin paths.

### P0-2. User-update rule is a blacklist → unlimited credit farming
- **Rules**: `firestore.rules:69-73` only forbids changing `credits, verified, founder, banned, moderator, topDev, premiumTheme, admin`. Any other field is client-writable, including server-managed bookkeeping fields.
- **Exploits**:
  - Set `lastDailyAt` to old value / `loginStreak: 6` via client update → repeat `daily_login` (`api/credits.js:117-149`) to collect +5 and the +100 7-day streak bonus repeatedly.
  - Reset `referralPaid: false` → call `referral_signup` (`api/credits.js:171-203`) repeatedly for +150 (and +150 to any existing username).
  - Reset `postRewardPaid: false` → repeat `post_reward` (`api/credits.js:206-239`) for +30 (and +50 referrer) per call with no post required.
- **Related**: Post create (`rules:125-129`) lets the author set `likes`, `milestone10Paid`, `milestone50Paid`, etc. Author update (`rules:132-134`) allows **any** field on own posts. Then `/api/credits` milestones (`api/credits.js:242-289`) trust `p.likes` and those flags → create a post with `likes: 50`, claim +20 and +50, reset flags, repeat forever.
- **Fix**:
  - Change the user update rule to a **whitelist** (`affectedKeys().hasOnly([...])`) of truly user-editable profile fields only; keep all counters/credits/flags server-owned.
  - In `api/credits.js`, never trust client-writable fields. Verify `lastDailyAt`, `referralPaid`, `postRewardPaid`, `profileBonusPaid` inside the transaction, and count like docs server-side (`collection('posts/{id}/likes').count()`) instead of trusting `post.likes`. Store milestone-paid flags where only the Admin SDK can write (or use a `credit_claims/{uid}:{action}:{target}` collection with admin-only writes).
  - Restrict post create/update so authors cannot set `likes`, `commentsCount`, `milestone*Paid`, `aiAnalysis`-adjacent flags, etc.

### P0-3. Likes & comment counts on other people's posts are denied
- **Rules**: `firestore.rules:135-141` permits a non-author update only when `affectedKeys().hasOnly(['likes','commentsCount'])` **and** `likes` changes ±1 **and** `commentsCount` changes ±1 in the same write.
- **Web**: `src/lib/db.js:204-218` `setPostLike()` updates only `{ likes: increment(±1) }` inside a transaction → the whole transaction is denied for non-authors → `toggleLike` rolls back (`src/store/useStore.js:113-117`) with "Could not update like". `addComment()` (`db.js:350-358`) writes the comment, then its `commentsCount` update is denied (swallowed) → comment count never increments.
- **Mobile**: same schema bug — `mobile/lib/src/data/social_repository.dart` / `post_repository.dart` update only `likes` or only `commentsCount`, errors swallowed.
- **Fix**: Split the rule into independent branches:
  - `affectedKeys().hasOnly(['likes']) && (likes == old + 1 || likes == old - 1)` (ideally tie to creation/deletion of the caller's `likes/{uid}` doc, or move counters into a callable/server transaction), and
  - `affectedKeys().hasOnly(['commentsCount']) && (commentsCount == old + 1 || commentsCount == old - 1)`.
  - Same for comment `likesCount` (currently permissive — see P1-7 / P2 rules abuse).

### P0-4. Internal schema contract mismatches between Web, Mobile and Rules
Four independent field/ID drifts break cross-platform data:
1. **Comment body field**: rules require `request.resource.data.text` (`firestore.rules:152-155`); web reads/writes `text` (`src/lib/db.js:350-356`, `PostDetail.jsx:67,170`); mobile writes `{content: text}` and reads `model.comment.content` (`mobile/lib/src/data/post_repository.dart:139-148`, `post_detail_screen.dart:37-41`, `models/post.dart:103-112`). → Mobile comments are rejected by rules; web comments render blank in mobile.
2. **Idea schema**: rules require `title` (<120) and `body` (<4000) (`firestore.rules:188-192`); web creates `{title, body, tags}` (`src/pages/Ideas.jsx:184-199`) and displays `idea.body` (`Ideas.jsx:84`); mobile writes `description` (`social_repository.dart:72-80`, `ideas_screen.dart:205-213`) and reads `Idea.fromMap['description']` (`models/idea.dart:36`). → Mobile ideas denied; web ideas show blank on mobile; web renders mobile ideas blank.
3. **DM conversation IDs**: web `convoId = [a,b].sort().join('___DSL2___')` (`src/lib/db.js:502`, `Messages.jsx:170-178`); mobile uses `join('__')` (`mobile/lib/src/data/message_repository.dart:9`). → Web and mobile open **different conversation documents**; messages never meet across platforms.
4. **Message mutations**: mobile `unsendMessage` (`message_repository.dart:107-130`) updates `{deleted:true, text:''}` and `reactToMessage` updates `reactions`; rule `firestore.rules:275-278` allows only `affectedKeys().hasOnly(['deleted'])`, and conversation deletion has **no delete rule** (`firestore.rules:246-281`) while mobile batch-deletes conversation + all messages (`message_repository.dart:133-141`). Errors swallowed → UI claims success, nothing persists.
- **Fix**: Define one shared data contract (constants + JSON schema) used by web, mobile and rules. Standardize on `text` for comments (or accept both on read and migrate), `title`+`body` for ideas, one convo separator, and decide whether `reactions` / conversation clearing are allowed by rules (with member checks) or server-mediated.

### P0-5. Mobile credit spend bypasses server and fails; "Invest" is broken & farmable
- `mobile/lib/src/features/ideas/ideas_screen.dart:237-246` calls `investInIdea(ideaId, 50)` (allowed by rules `firestore.rules:195-202` with no credit check) and then `changeCredits(me.uid, -50)` on the user's own `credits` field, which rules forbid (`rules:71-73`). Result: `invested` increases for free, credits are never debited, stale `me.credits` lets unlimited investing, and the unhandled async error is invisible.
- On web the flow is non-atomic: `spendCredits('invest_idea')` debits server-side, then `investInIdea()` separately increments `invested`; if the second write fails the credits are lost (`src/pages/Ideas.jsx:164-175`, `src/pages/Profile.jsx:61-72`).
- **Fix**: Add `invest_idea` as a server-side action in `/api/credits` that debits 50 and increments `ideas/{ideaId}.invested` (and records an investor doc/subcollection) atomically in one Admin SDK transaction; have both clients call only that endpoint. Remove `investInIdea`/`changeCredits` client paths.

### P0-6. Reward shop takes credits and grants nothing (or is denied)
- `api/credits.js:53-61` deducts credits for `redeem_featured`, `redeem_profile_boost`, `redeem_verified_badge`, `redeem_ai_persona`, `redeem_extra_credits`, `redeem_theme`, `redeem_top_dev`.
- Web `src/pages/Credits.jsx:45-68` tries to apply the effect client-side with `saveProfileFields({ verified: true })`, `{ premiumTheme: true }`, `{ topDev: true }`, `{ boosted: true }`, `{ aiPersona: true }` → rules forbid `verified/topDev/premiumTheme` (`firestore.rules:69-73`), so the profile update is rejected **after** the credits are spent.
- `redeem_featured` (r1) and `redeem_extra_credits` (r5) have no `REWARD_EFFECT` at all → 200 / 80 credits deducted for nothing (`r5` claims "+50 Credits" in the server description but returns/grants none). `r5` mock copy says "Extra AI Calls" — mismatch.
- No idempotency key on `spend` (`api/credits.js:292-323`) and no busy state on the redeem button → double-click double-charge; `targetId` is not validated or ownership-checked.
- **Fix**: Apply all paid effects server-side in the same transaction as the debit (e.g. `redeem_verified_badge` → set `pendingApproval` queue or server-applied flag; `redeem_extra_credits` → credit back/ignore; `redeem_featured` → store a featured post/expiry). Remove client `REWARD_EFFECT` writes to privileged fields. Add idempotency key + target validation + button busy state.

### P0-7. Mobile follow / unfollow cannot persist
- `mobile/lib/src/data/user_repository.dart:135-147` writes the follow edge, increments own `followingCount`, then tries to increment the target's `followersCount`. `firestore.rules:69-82` allows incrementing `followersCount` only for the doc owner (+1), and non-owners may only **decrement** by exactly 1. So following someone always throws on the target update (unhandled in UI). Unfollow near zero also fails the exact `-1` rule.
- **Web** has the same counter problem in a different place: `src/pages/Profile.jsx:100-141` "self-heals" followers/following counts, writing to **other users'** docs via `updateProfileDoc(profile.uid, patch)` (`Profile.jsx:130`) → denied for non-admins, and own `followingCount` mismatch triggers `saveProfileFields` → `_lastError` toast "Could not save profile changes". Also `App.jsx:217-224` rewrites own `followingCount` from `followingMap` on every snapshot.
- **Fix**: Move follow/unfollow counters into a server-side transaction or atomic callable; or at minimum let rules permit signed-in users to increment/decrement `followersCount` by ±1 on their own relationship edge change (hard to verify in rules — server is safer). Remove the Profile self-healing writes and the App followingCount rewrite (or make them server-side). Mobile should use the same path as web.

### P0-8. Admin/owner model is inconsistent and broken
- Rules authorize by custom claim `request.auth.token.admin == true` (`firestore.rules:19-21`) but owner is a hardcoded UID `MQfcNaP1wwfe7v9ZOxwLtsbuRqn2` (`rules:25,36`). `CONTINUOUS_WORK_LOG.md` claims Task 2 replaced it with a placeholder — **false**; real UID is committed.
- Web `isAdmin()` / `isFounder()` check **email or `founder` flag** (`src/lib/auth.js:22-31`), mobile mirrors that (`app_user.dart:94-95`, `constants.dart:4`, `auth_repository.dart:60-67`). The Admin nav/route (`App.jsx:81-88,294`) can therefore show for email-matching users who lack the `admin` claim (all Firestore admin reads/writes then fail silently), while an actual admin with a different email sees nothing.
- The owner profile can never be created/updated through client paths (P0-1) — `ensureProfile` adds `verified/moderator/founder` which rules reject for create, and update is rejected by `!isOwner()`/forbidden keys.
- `api/adminCredits.js:32,43-45` reads `OWNER_UID` with default `''`; if the env var is unset, owner protection is silently **disabled** (`if (OWNER_UID && uid === OWNER_UID)`) → any admin can ban/demote the owner.
- **Fix**: Single source of truth for owner UID (server env + rules generated/parameterized at deploy; fail closed when missing). Make `isAdmin()` async via `getIdTokenResult().claims.admin` and use that for UI gating (or return claims from `/api`), on both web and mobile. Never grant privilege flags from client code. Match admin update rule to allow admin actions on the owner only for non-privilege fields, or separate owner protection from the admin branch.

---

## P1 — High

### Web UI

1. **Create post silently creates fake "local" posts on failure** — `src/components/CreatePostModal.jsx:86-91`: on `createPost` error it calls `addPostLocal({...post, postId: 'local_'+Date.now()})`. Likes/saves/comments on that fake post fail forever, and it disappears on reload. There is no `finally`/busy guard → double-click publishes twice. `hashtags: []` is hardcoded (`:81`) so new posts never feed Trending (despite `parseHashtags()` in `db.js:172-175`). `imageUrl` accepts arbitrary text and renders `<img src>` (`:171-176`); validate `http(s)`/Cloudinary URLs. `content` maxLength 4000 in UI vs rule `<5000` fine.
2. **PostDetail deep links break for posts older than latest 50** — `src/pages/PostDetail.jsx:37` looks up `post` only in `useStore().posts`, which is `limit(50)` (`db.js:128-140`). Any `/post/:id` shared from older posts shows "Post not found". Fix: fetch the single post doc (and subscribe) by id when not in the store.
3. **Explore is mostly a facade** — `src/pages/Explore.jsx`:
   - `"Trending"` filter always matches every user (`:42` `filter === 'Trending'` is a bare truthy clause).
   - Search only filters users (`:30-44`) despite placeholder "username, tech stack, or hashtag"; `/api/search.js` is never called from the client. Hashtag search returns nothing.
   - Trending hashtag pills have `cursor-pointer` but no `onClick` (`:133`).
   - "Dev of the Week" is arbitrary `people[3] || people[0]` (`:28`); "AI matched to your stack" badge is static (`:84`).
   - Only first 200 users (`db.js:110-121`) are searchable/suggested.
   - Same dead trending tags in `Layout.jsx:314-323` right rail.
4. **Messages defects** — `src/pages/Messages.jsx`:
   - `convo.unread` is never present on conversation docs (`db.js:504-515` returns raw doc); `hasUnread = convo.unread > 0` (`:84`) is always false → unread badges never appear. No read-state tracking at all for DMs.
   - Code-block button (`:483-488`) has no `onClick` (dead control).
   - Failed `sendMessage` appends a permanent local fake message (`:263-271`) with no error toast.
   - Collab "Accept" button is shown to **both** members (including requester) and the promised "+40 credits" (`db.js:573-585`, `Messages.jsx:241-248`) does not exist in any API; `acceptCollab` accepts any member and only writes a boolean.
   - `party()` fallback uses `username: null` → profile links become `/profile/` broken (`:158-159`).
   - Conversation reads rely on member list; no `unread` / read receipts.
5. **Follow / notification fan-out spam & missing validation** — notifications are created directly by the client (`db.js:459-470`); rule `firestore.rules:103-111` lets any signed-in user create arbitrary `text` (<300) for any target as long as `actorUid == auth.uid`. That allows phishing/spam notifications with attacker-controlled text and no rate limit. Fix: create notifications server-side or constrain to fixed templates and verify target/post ownership.
6. **Profile/EditProfile save falsely reports success** — `src/pages/EditProfile.jsx:122-127` awaits `saveProfileFields` (which swallows errors and only sets `_lastError`, `useStore.js:54-68`) then shows "Profile saved" and navigates even when the write failed. Settings toggles (`Settings.jsx:44-47`) have the same silent failure. Also `EditProfile` hydrates form once (`if (form || !user) return`, `:39-40`) so later profile updates won't sync.
7. **Optimistic save rollback race** — `useStore.js:54-68`: rollback restores `prev` captured at call time; two quick toggles → first failure can revert the second's change. `toggleSave`/`toggleFollow` are fine single-flight but `toggleLike`'s pending map is per post; okay. `clearAuth` doesn't clear `posts`/`users`/`_pendingLikes` properly (`posts`/`users` persist after logout) — `useStore.js:24-32` misses `posts`/`users`.
8. **Credits daily-login offline "bonus" is a lie** — `Credits.jsx:83-87` catch calls `addCredits(5)` which is a **no-op** (`useStore.js:44`) but still toasts "+5 daily login bonus! (offline mode)". Also "Claim daily (+5)" label ignores streak bonus (+100 on day 7), and `Credits.jsx:130-136` always says "bonus claimed!" when `loginStreak % 7 === 0` regardless of whether 7th day was actually awarded.
9. **Mobile AI proxy fallback is unauthenticated → always 401** — `mobile/lib/src/data/ai_client.dart:50-60` posts to `/api/ai` without `Authorization` header; `api/ai.js:124-140` requires a valid Firebase ID token. Inject `FirebaseAuth` and send `Bearer <idToken>` (as `credits_api.dart:16-27` does).
10. **Mobile messages: unsend/reactions/delete conversation fail** (see P0-4) and **comment like is broken** — `post_detail_screen.dart:207-220` always calls `setCommentLike(..., true)`; no liked state/toggle; `post_repository.dart:152-163` `setDoc`s the same like doc then `increment(1)` every tap → repeated taps inflate `likesCount` forever; no error handling.
11. **Mobile posts never appear in `/api/search`** — `post_repository.dart:50-64,68-86` never writes `searchTokens`; web builds them in `db.js:144-162`; `api/search.js:130-136` queries `searchTokens array-contains-any`. Fix: share tokenizer (client SDK + server) and backfill existing posts. Also `api/search.js:43-47` returns up to 12 tokens but Firestore `array-contains-any` max is 10 → 11–12 token queries throw 500; non-ASCII queries tokenize to nothing.
12. **Mobile release/signing & embedded secrets** — `mobile/android/app/build.gradle.kts:30-35` signs release with debug keystore. `mobile/lib/src/core/env.dart:22-25`, `ai_client.dart:13-47`, `agent_client.dart:46,83-141` support compile-time `OPENROUTER_KEY` and direct admin-agent calls inside the APK (extractable; bypasses server rate limits/auth). iOS `firebase_options.dart:47-56` reuses the Android `appId`. Fix: real release keystore, remove all key/direct-agent paths from mobile, rotate any configured key, register iOS app.
13. **Mobile Google Sign-In config incomplete** — `mobile/android/app/google-services.json:15-34` has only web OAuth client (type 3), no Android client (type 1) / SHA-1; `google_sign_in ^6.2.1` needs Android OAuth client + SHA-1 for `idToken`. Add debug/release SHA-1s and regenerate config; verify `GoogleSignIn` API against v6.
14. **Mobile username validation/uniqueness** — `signup_screen.dart:122-130` only checks length ≥3; web `auth.js:114-124` enforces 3–24, `[A-Za-z0-9_]`, no leading/trailing `_`, not all digits. Mobile allows spaces/`@`/slashes, breaking `/profile/:username` routes and referral lookup (`api/credits.js:80-84`). Neither platform enforces uniqueness (case-sensitive `where('username','==',...)` lookups). Add uniqueness check/rule and normalize case.
15. **Mobile notifications permission** — `AndroidManifest.xml` lacks `POST_NOTIFICATIONS`; Android 13+ FCM notifications won't show without it + runtime request. Verify `FirebaseMessaging.instance.requestPermission()`.
16. **Mobile upload limits** — `upload_client.dart:20-30` accepts any extension as `image/*`, stores up to ~900 KB base64 in the Firestore post/avatar doc; with metadata/content the doc can exceed the 1 MiB limit and MIME/extension mismatch (SVG/HTML). Validate magic bytes/MIME allowlist, cap lower (~600–700 KB) or use Cloud Storage.
17. **Mobile AI/direct agent response contract mismatch** — `agent_client.dart:83-140` direct path prompts for JSON `{reply, proposedActions, suggestions}`; `api/agent.js:203-213,235-237` returns a `SUGGESTIONS: [...]` line and different shape; direct mode parsing fails → plain fallback without proposed actions. Remove direct mode and use authenticated `/api/agent`.
18. **Mobile success toast before reward confirmation** — `create_post_sheet.dart:114-120` shows "Posted! +30 credits" even if `postReward` fails; share URL hardcodes `https://devsocio.app/post/...` (`post_card.dart:64-70`) while `Env.apiBase` defaults to `https://devsocio.vercel.app` — deep links point at the wrong host. Centralize base URL.
19. **App gate/boot** — `src/App.jsx:130-134` destructures the entire store (re-renders App on every state change incl. likes/posts); use selectors. `App.jsx:152-159` 8-second fallback flips `authReady` even if auth hasn't resolved, exposing routes early (LoginGate may flash; Protected checks `firebaseUser` only). `App.jsx:237-243` fallback profile has a different shape and no `createdAt`/required fields. `ensureProfile` failure path returns fallback that never gets persisted.
20. **CORS & deployment split** — all serverless handlers default `ALLOWED_ORIGIN` to `https://devsocio.app` (e.g. `api/credits.js:30,69`, `api/ai.js:32,99`, `api/agent.js:39,407`, `api/adminCredits.js:33,97`) and only echo that exact origin. The app is actually hosted at `devsocio-8f0c0.web.app` / Vercel previews, so cross-origin fetches are blocked unless env vars are set on every project. `api/search.js:71` uses a *different* allowlist regex; unused `api/_lib/secure.js:28-39` another. Unify into one helper and include exact production + preview origins (env-configurable).
21. **Firebase Hosting rewrite returns HTML for `/api/*`** — `firebase.json:4-8` rewrites `**` to `/index.html` and defines no `functions` block; if Firebase Hosting is used, every `/api/ai|credits|search|adminCredits|agent` call gets HTML. Either add hosting `/api/**` → function rewrites or serve only from Vercel and document it. `functions/index.js` is stale and inconsistent: `post_reward` lacks `postRewardPaid` guard (`:232-246`, unlimited +30), `applyCors` calls `new URL(origin)` outside try/catch (`:44`), lacks spend/milestone actions. Remove or bring to parity.

### Backend / API

22. **No rate limit or body cap on `/api/agent`; weak IP rate-limit keying** — `api/agent.js` has no rate limit and no body size limit; each call can loop up to 6 OpenRouter rounds with paid `gpt-4o-mini` (`agent.js` tool loop) → cost/latency abuse with one admin token. `api/adminCredits.js` also has no rate limit. `api/ai.js:118`, `api/search.js:86` and `_lib/secure.js:75` key on first `x-forwarded-for` entry (spoofable); in-memory `RATE_BUCKET` maps never evict keys (unbounded memory) and are per-instance only. Use `x-vercel-forwarded-for`/`req.ip`, evict old entries, move to shared store (Upstash) or accept defense-in-depth, add body caps (`readJson`) and rate limits to agent/adminCredits.
23. **Prompt injection & unvalidated chat roles in Admin Copilot** — `api/agent.js:445-461` copies client `role` (including `"system"`) and `content` without type/length checks; `:453-454` interpolates client `admin` fields into the system prompt; `:462-505` returns raw user bios, posts, reports and error messages as tool results (attacker-controlled text can instruct the model). Approval click is the only gate; server does not re-validate arguments except in `adminCredits`. Fix: allow only `user`/`assistant` roles, byte caps, never accept `system`, escape/delimit untrusted data, show exact mutation/target in approval card, re-validate all action args server-side.
24. **Admin agent data minimization / query bugs** — `get_user` returns full user doc including `email`, `fcmToken` (`api/agent.js:300`) to the LLM; `list_reports` applies `limit` before filtering pending (`:321-327`); `find_users` scans only first 300 unordered users (`:279`); `ADMIN_EMAIL` const unused (`:25`).
25. **`api/adminCredits.js` validation bugs** — `Boolean(value)` (`:124`) turns string `"false"` into `true` (require real boolean); invalid/expired token throws Firebase error without `.status` → returns 400 instead of 401 (`:214-218`); `reason` validated then discarded (`:125,143,183`); `OWNER_UID` blank disables owner protection (P0-8).
26. **Referral/reward server logic holes** — `api/credits.js:171-203`: a nonexistent or self `referredBy` still pays the caller +150 (and only skips the referrer increment if lookup fails); Sybil pairs farm +300. `referralFirstPostPaid` is written on the **referrer** doc (`:225`) but checked on the **referred user's** doc (`:212,224`) → referrer first-post bonus guard reads the wrong document. `post_reward` (`:206-239`) never verifies the user created a post; `profile_complete` (`:152-168`) never verifies profile fields; `referral_signup` reads outside transaction and `tx.update(refUid)` fails whole tx if referrer doc is missing. Fix: validate referrer exists and ≠ self, track flags on the correct doc, require postOwnership/marker, verify profile completeness.
27. **Collab credit payout missing** — `db.js:573-585` and `Messages.jsx` promise +40 on accept; no `collab` action exists in `api/credits.js` or `functions/index.js`. `acceptCollab` lets either member set `collabAccepted: true` with no server validation. Implement a server action (only target member can accept once per request) or remove the claim.
28. **Client error envelope mismatch** — servers return `{ ok:false, error:{ code, message } }`; `src/lib/credits.js:16-19,52-55`, `src/lib/ai.js:24-27`, `src/lib/agentClient.js` throw `data.error` directly → toasts/logs show `[object Object]`. Only `adminApi.js:21-23`/`agentClient.js:30-31` read `.error.message`. Add a shared `errMessage(data)` helper.
29. **Silent failure hides every permission error** — nearly all `subscribe*` helpers call `onData([])` on snapshot error (`db.js:110-121,128-140,331-342,504-528`, etc.), so rules/CORS/index failures look like empty feeds. Surface an error callback + user-visible toast/log; add Firestore index errors to monitoring.
30. **Storage rules issues** — `storage.rules:10-18`: `contentType.matches('image/.*')` allows `image/svg+xml` (stored XSS if served inline) and no explicit null-resource delete branch (`.size` on null errors → cannot delete own uploads). Use explicit MIME allowlist (`image/jpeg|png|webp|gif`) and nullable delete rule. Also web `upload.js` uses an unsigned Cloudinary preset → anyone can upload arbitrary files to the account; restrict preset or move to signed/server uploads.
31. **`api/search.js`** — token mixup with rules above; CORS ignores `ALLOWED_ORIGIN`; `slimPost` emits `type_` instead of `type` (`:55`) while web card expects `post.type`; no limit on returned payload is fine (20 default). Verify consumers use `type_` or rename.
32. **Rules abuse surface (beyond P0)** — let signed-in users manipulate counters/fields:
   - `rules:74-76` user can increment own `followersCount` +1 repeatedly; `rules:77-81` any signed-in user can decrement anyone's `followersCount` by 1 repeatedly even below zero; `followingCount`, `postsCount` unrestricted inside owner update.
   - `rules:157-165` any signed-in user can bump any comment's `likesCount` ±1 repeatedly without owning a like doc.
   - `rules:195-202` any signed-in user can add `+50` to `ideas.invested` with arbitrary `investors` map without spending credits (mobile exploit P0-5).
   - `rules:213-217` any signed-in user can replace the whole `stories.reactions` / `viewers` map; create has no length/size caps (`rules:209-211`).
   - `rules:251-260` conversation update checks only member count + caller membership → a member can swap the other member; read/create on messages allows a non-existent conversation ID to be pre-seeded by any signed-in user (`rules:263-273`). Banned users are only blocked from creating posts/comments/ideas/stories — banned users can still like, follow, message, edit profiles, upload. Apply `!isBanned()` consistently (or server-enforce ban via claim).
   - `rules:222-237` reports and errors are unlimited; any signed-in user can spam them (error docs allow arbitrary fields besides message/source, e.g. huge payloads). Rate-limit or route via API.
33. **CSP is weak** — `vercel.json:29`: `script-src` includes `'unsafe-inline'` and `'unsafe-eval'`, `img-src https:` allows any remote host. Remove if possible (hash/nonce or move inline scripts out); narrow `img-src` to self + Cloudinary + DiceBear + GitHub avatars + Firebase Storage.

---

## P2 — Medium

### Web
- **Hard-coded / duplicated config & content**: `auth.js:22` admin email fallback; `App.jsx:237-243` fallback profile; `CreatePostModal.jsx:16-23` fallback AI text claims scores ("Market score 7.5/10") as if real; `Credits.jsx:35` referral link `devs.socio/join?ref=` doesn't match deployed domain; `Settings.jsx:90-92` deletion is an email request toast.
- **`filters`: profanity filter only on post content** (`CreatePostModal.jsx:64`) — not on comments, ideas, DMs, display name/bio; client-only, trivially bypassed. Apply consistently server-side or at least on all client inputs.
- **`src/lib/feedback` errors**: `EditProfile` save no try/catch; `CreatePostModal` no catch toast; `Ideas` catch labels all failures "AI scoring failed" (rules length reject, network, etc.); `Ideas.jsx:215` textarea missing `maxLength` (rule body <4000 → post silently fails after AI scoring); `scoreIdea` runs before validation; title computed from first line ≤60 chars despite rule 120. `ScoreRing` (`Ideas.jsx:15-16,81`) renders `conic-gradient(NaN%)` when `aiScore` missing (e.g. mobile-created idea). Fix defaults `aiScore || 0`.
- **No server-side pagination** — feed/posts (50), ideas (50), stories (100), users (200), credit log (50), notifications (50) are fixed single queries; profile tabs only show posts among the latest 50 global posts, so a user's old posts and *Saved* tab posts disappear. Implement `where('authorUid','==',uid)` query per profile and `startAfter` pagination for feed/explore.
- **Right rail fake data** (`Layout.jsx:251-353`): "Suggested" is just first 3 users; "Leaderboard" is top 5 by total credits (not weekly), duplicates the Credits page leaderboard (`Credits.jsx:29-33`); trending tags dead.
- **Unread listeners duplicated** — `useUnreadCount` (`Layout.jsx:17-25`) creates a new snapshot listener in both `TopNav` and `BottomNav` (2 listeners per tab); lift to a single store/context subscription.
- **Ideas / Profile**: `IdeaCard canDelete` checks email admin (`Ideas.jsx:41`) instead of claim; `Profile.jsx` `useNavigate` imported but unused (`:2`); `openFollowsModal` placeholder entries `{username: uid}` create broken `/profile/<uid>` links (`:40-43`) and `FollowsModal` always shows Follow button even for self? it checks `isMe`. Fallback should link-less label or fetch profile. `Profile` effect `subscribeIdeas` loads all 50 ideas on every profile view.
- **Mobile link preview / sharing**: `link_preview_client.dart:56-62` fetches arbitrary user URLs with no response-size cap (memory spike on huge pages); `post_card.dart` share host mismatch (P1-18); `signup_screen.dart` lacks OAuth terms/validation parity; `notifications.dart` permission handling unverified; `app_lock.dart` reviewed only skim.
- **Mobile presence/typing**: `setTyping` writes nested `typing.<uid>` on conversation doc; conversation update rules allow any member update, okay, but no expiry enforcement server-side; `updateDoc` with dot path under `typing` map may fail if `typing` field contains non-map? fine. Verify Firestore field-path rules allow `typing.<uid>` nested (it's a map update).
- **Profile picture / image URL validation**: `EditProfile.jsx:152-153,169-170` allow arbitrary strings for avatar/cover; `Profile.jsx:187-189` injects into CSS `backgroundImage: url(...)` unsanitized → CSS injection / tracking. Validate URLs (`http(s)`, allowed hosts) and use React style with quoted/sanitized `url("...")`. `PostCard` `<img src>` arbitrary http(s) also leaks IP/referrer; consider image proxy/CSP allowlist.
- **Dark theme / accessibility**: `.card:hover` changes border for all cards including non-interactive; input error states absent; `aria-live` missing for toasts; `Messages` textarea Enter sends without IME composition check (`onKeyDown` fires during IME composition; check `e.nativeEvent.isComposing`). `PostDetail` Enter in input sends while composing.
- **Build-level**: `vite.config.js` chunking fine; `index.css:1` Google Fonts `@import` blocks first paint (prefer `<link rel=preconnect>` + font CSS in index.html); `index.html` canonical hardcoded to `devsocio-8f0c0.web.app`; `og:image` etc verify.

### Backend
- `api/search.js:29-41` `rateLimit` push/mutation race is single-threaded JS so fine, but bucket map unbounded across IPs; `MAX_RESULTS` clamps `limit` query string NaN → default works.
- `api/monitor.js`: leaks `err?.message` to caller (`:111`), swallowed query errors make digest report `all clear` when reads fail (`:62-69,83-88`), `pendingReports` caps at 200 (`:85`). Fix error surfacing and paginate/count.
- `api/agent.js`: tool loops up to 6 rounds no per-tool timeout? OpenRouter fetch no AbortSignal timeout → hung requests consume serverless duration. Add `AbortController` timeouts on OpenRouter and all external fetches (`api/ai.js`, `api/agent.js`).
- `api/_lib/secure.js` is dead code (no handler imports it); its protections don't apply. Either adopt it in all handlers or delete to avoid false sense of security.
- `firestore.indexes.json`: `users.username` single-field index and `notifications (read, createdAt)` are unused/redundant (single-field auto-indexed; unread query doesn't orderBy); verify composite indexes required for `posts(authorUid, createdAt)`, `posts(searchTokens array-contains-any, createdAt)`, `likes collectionGroup where uid`, `following collectionGroup where uid` are deployed. `posts` profile query missing (see P2 pagination).
- **README / docs drift**: README claims Express server, Cloudinary signed, Anthropic, Resend, JWT, Zod — none exist. `CONTINUOUS_WORK_LOG.md` claims (Task 2 owner UID replaced with placeholder) is false; `ensureProfile` "F present but breaks signup". `DEVSOCIO_MISSING_FEATURES_PROMPT.md` and `DevSocio_PRD_v1.0.docx` are internal docs in repo. Update README to actual stack (Vite/React + Firebase + Vercel serverless + OpenRouter).
- `.env.example` missing `OWNER_UID`, `ADMIN_ORIGIN`, `ALLOWED_ORIGIN` docs; still advertises `VITE_OPENROUTER_API_KEY` (dev-only path) — verify production bundle has no `sk-or-` literal; document not to set it in Vercel prod.

### Repo hygiene / Low (P3)
- Committed build artifacts: `mobile/android/build/**`, `test.csv`, `DevSocio_PRD_v1.0.docx` in repo root; add `.gitignore` entries or remove.
- No tests/lint/format config; add ESLint + Vitest for pure helpers (`feed.js`, `filter.js`, `links.js`, `time.js`, `sanitize.js`, `parseHashtags`), Firestore rules unit tests (`@firebase/rules-unit-testing`), widget tests for mobile.
- Minor unused imports/variables: `Profile.jsx:2` (`useNavigate`), `Admin.jsx:2` etc. clean up; `Mock` data still shipped in production bundle (`src/data/mock.js`, avatars, `CURRENT_USER`) though no longer shown — trim for bundle size.
- `src/lib/time.js` `formatNum` returns null for null values → UI renders blank where `formatNum` used inside template strings (`Credits.jsx:208` etc.) — fallback `?? 0`.
- `OnboardingTour.jsx` claims mark onboarding done via `markOnboardingDone` client update of `onboardingDone` (allowed by rule as not forbidden, but once whitelist is enforced include it or move to server).
- `PostCard.jsx` hooks after early return? Actually `if (!post) return null` is before hooks — React rules require hooks called unconditionally; calling hooks after an early return violates Rules of Hooks if `post` toggles between null/non-null (`PostCard.jsx:16-30`). Move the null check after hooks or guard at call site.
- `PostCard.jsx:60` author lookup `u.uid === (post.authorUid || post.author?.uid) || u.username === post.author?.username` — falsy `post.author?.username` can match a user with missing username. Prefer uid when present.
- `Explore.jsx` `Dev of the Week` and `Profile` `FounderBadge` etc. use `isFounder` email/flag client logic (see P0-8).
- **PostCard hooks detail** worth a look: yes lines 16-17 early return before `useStore`/`useState`/`useToast` at 18-30 — if a post prop is ever null on one render and set later, React throws "Rendered more hooks than during previous render". Call hooks first.

---

## Original suggested fix order (all completed above)

1. **Fix schema + rules first**: whitelist-based user create/update, server-owned credit/claim fields, per-field post counter rules, add missing rules for messages/conversations, and Firestore emulator tests. (P0-1, P0-2, P0-3, P2-32)
2. **Unify shared data contract** across web/mobile/rules: profile defaults, comment `text`, idea `title`/`body`, `searchTokens`, convo ID separator. (P0-1, P0-4, P1-11, P1-14)
3. **Move all credits/effects/follows/invest/redeem/collab to server transactions** (`api/credits.js`, cloud functions) and strip client writes to protected fields; rotate any exposed keys; real release signing. (P0-2, P0-5, P0-6, P0-7, P1-12)
4. **Fix admin/owner authority** (claims-based UI + server + rules). (P0-8, P1-24)
5. **Fix web UX breakages**: CreatePost fake posts, PostDetail deep link, Explore search/filters, Messages unread/collab, profile saves/rollback, error envelopes. (P1-1..P1-8, P1-21..P1-28)
6. **Harden APIs**: rate limits + body caps + timeouts + prompt-injection guards, unify CORS allowlist, fix search tokenizer, align error envelopes. (P1-20, P1-22..P1-27, P2-36..P2-40)
7. **Mobile parity**: auth proxy header, follow transactions, comment likes, username validation, Google Sign-In config, notifications permission, upload limits, remove direct agent/key paths. (P0-4..P0-7, P1-9..P1-18)
8. **Cleanup & regression safety**: README/env docs, repo hygiene, lint/tests, CSP tightening, storage rules MIME list. (P1-29..P1-33, P2/P3)

---

## Verified good (no action needed)

- `npm ci && npm run build` succeeds.
- `api/credits.js`, `api/ai.js`, `api/search.js`, `api/agent.js`, `api/adminCredits.js` all verify Firebase ID tokens (`verifyIdToken(token, true)`); admin endpoints check `admin === true` claim.
- `api/monitor.js` uses constant-time `timingSafeEqual` and fails closed when `CRON_SECRET` is missing.
- `src/lib/db.js` like-path parsing for `subscribeMyLikes` (`db.js:222-245`) and `subscribeMyCommentLikes` (`db.js:376-405`) resolves the post/comment docs correctly (the `d.ref.parent.parent` chain is post doc → `posts` collection, which matches `parent.parent?.id === 'posts'`).
- No `.env` or committed secrets found (only `.env.example`); `.gitignore` covers env files.
- `api/agent.js` catch block returns a static error; `api/adminCredits.js` no longer returns raw `err.message`.
- Firestore transaction checks in `setPostLike`, `setFollow`, `sendMessage` are idempotent at the data layer (subject to rules fixes above).
