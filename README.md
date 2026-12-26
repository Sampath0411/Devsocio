# DevSocio

> **Where Developers Live Online**

A social platform built for developers — a visual feed, project showcase, ideas board,
real-time DMs, credits/referrals and AI feedback in one place. It ships as a redesigned
React web app (light editorial "Paper & Ink" system) and a **native Android app** built
with Kotlin + Jetpack Compose.

![Stack](https://img.shields.io/badge/Stack-React%20%2B%20Vite%20%2B%20Firebase%20%2B%20Vercel%20Functions-blue?style=flat-square)
![Android](https://img.shields.io/badge/Android-Kotlin%20%2B%20Jetpack%20Compose-3DDC84?style=flat-square)
![CI](https://img.shields.io/badge/CI-GitHub%20Actions-2088FF?style=flat-square)
![License](https://img.shields.io/badge/License-Private-red?style=flat-square)

---

## Tech Stack

| Layer | Technology |
|---|---|
| Web frontend | React 18 + Vite + Tailwind CSS + Framer Motion (Bricolage Grotesque / Inter / JetBrains Mono) |
| State | Zustand |
| Database / Realtime | Firebase Firestore (web + Android SDKs) |
| Auth | Firebase Auth (email/password + Google popup on web; Credential Manager Google Sign-In + email/password on Android) |
| Server API | Vercel Serverless Functions (`api/*.js`, ESM) |
| Server SDK | Firebase Admin (`firebase-admin`) |
| AI | OpenRouter via `/api/ai` (bio, idea scoring, post analysis) and `/api/agent` (Admin Copilot with tool calling) |
| Image uploads | Cloudinary (web: unsigned preset; Android: unsigned upload with magic-byte MIME sniffing) |
| Rate limiting | Shared helper `api/_lib/secure.js` — in-memory per instance, with optional Upstash Redis (`UPSTASH_REDIS_REST_URL/TOKEN`) |
| Native Android | Kotlin 2.1 + Jetpack Compose (Material 3), Navigation Compose, OkHttp, Coil, Firebase Auth/Firestore, BiometricPrompt, Credential Manager |
| Hosting | Vercel (web + `/api/*`); Firebase Hosting serves the SPA config (`firebase.json`) |
| CI | GitHub Actions (`.github/workflows/ci.yml`) — web tests/build + Android unit tests + APK builds |

There is **no Express server, no JWT/bcrypt auth, no Anthropic/Claude API, no Resend email
and no Zod** — auth is Firebase Auth and all server logic lives in Vercel functions under `api/`.
The old Flutter client has been removed; `mobile/` only contains a pointer to `android/`.

---

## Project Structure

```
devsocio/
├── api/                       # Vercel Serverless Functions
│   ├── _lib/secure.js         # CORS allow-list, bounded rate limit (Upstash optional), body cap, auth/admin wrappers
│   ├── ai.js                  # AI proxy (OpenRouter) — requires Firebase ID token
│   ├── agent.js               # Admin Copilot (admin claim only; read tools + proposed actions)
│   ├── credits.js             # Credits: earn/spend/invest/accept-collab/daily/referral (server-authoritative)
│   ├── adminCredits.js        # Admin-only: flags + credit adjustments via Admin SDK
│   ├── social.js              # Follow/unfollow + sync_posts_count
│   ├── search.js              # Indexed post search (searchTokens + createdAt index)
│   └── monitor.js             # Vercel Cron 24/7 digest (CRON_SECRET required)
├── src/                       # React web app (pages/, components/, data/, lib/, store/)
│   └── lib/__tests__/         # Vitest unit tests (URL/link safety, feed helpers, filters, time, sanitize)
├── android/                   # Native Android app (Kotlin + Jetpack Compose)
│   ├── app/src/main/java/com/devsocio/devsocio/
│   │   ├── MainActivity.kt    # Nav graph, auth/onboarding gates, deep links, app-lock/inactivity hooks
│   │   ├── AppViewModel.kt    # Auth state, admin claim, presence, theme, changelog
│   │   ├── core/              # Theme tokens, config, pure helpers, models, local prefs
│   │   ├── data/              # Http/Api clients + repositories (Auth, User, Post, Social/Message)
│   │   └── ui/                # Components + screens (Auth, Feed, Explore, Ideas, Messages, Profile, …)
│   ├── app/src/test/          # JVM unit tests (core logic, validation, deep links, image safety)
│   └── app/google-services.json
├── mobile/README.md           # Points to the native Android app (no Flutter code left)
├── scripts/verify-csp.mjs     # CI check: inline JSON-LD hash matches the CSP hash in vercel.json
├── .github/workflows/ci.yml   # Web test/build + Android test/APK CI
├── firestore.rules            # Firestore security rules (deny-by-default; owner UID protected)
├── firestore.indexes.json     # Composite indexes + collection-group overrides
├── storage.rules              # Storage rules (raster images only, owner-scoped writes)
├── firebase.json              # Firestore + Storage deploy config (hosting rewrites skip /api)
├── vercel.json                # Rewrites, security headers/CSP, cron schedule
└── .env.example               # Client + server env vars
```

---

## Features

- **Feed** — 6 post types (Code Snippet, Project Showcase, Idea Post, Dev Meme, Question/Help, Opinion/Take), likes, comments, reposts, image uploads
- **Stories** — 24-hour stories with emoji reactions
- **Explore** — search devs/posts/stacks/hashtags, filters (open to collab, co-founder, beginner-friendly, trending), top developer by credits
- **Ideas Board** — AI market score + strengths/weaknesses/competitors; invest credits (server-checked)
- **DMs** — sorted-member conversations (`uidA__uidB`), reads/typing maps, replies, reactions, forwards, collab requests + accept bonus
- **Notifications** — likes, follows, comments, mentions, collab requests
- **Credits** — server-enforced earning (signup, daily login + streak, first post, post milestones, collab, referral) and spending (featured post, boost, verified request, AI persona, theme, Top Dev, extra credits)
- **Admin panel** (`/admin`, requires `admin: true` ID-token custom claim) — moderation queue, error log, member management, AI Copilot with approval-gated actions, monitor digest
- **Native Android app** — full feature parity: splash, landing/login/signup (with referral codes), onboarding, Feed, Explore, Ideas, Messages/Chat, Notifications, Profiles (+ edit, followers/following), Post detail, Credits, Settings, Admin, What's New changelog, theme selection
- **Android app lock** — 4-digit PIN (stored as SHA-256), optional biometric unlock, immediate lock on backgrounding, configurable inactivity auto-lock (15s–5min or never)
- **Android deep links** — `devsocio://post/{id}`, `devsocio://profile/{username}`, `devsocio://u/{username}`, `devsocio://chat/{uid}`, plus `https://{devsocio.app|devsocio-black.vercel.app|devsocio-8f0c0.web.app}/post/{id}` and `/u/{username}`

---

## Security Model

- **Auth**: Firebase Auth ID tokens on every `/api/*` call (`verifyIdToken(token, true)`). Admin endpoints require the `admin === true` custom claim. Admin UI is gated on the same claim — emails are never trusted for privilege. The Android app reads the `admin` claim from the refreshed JWT payload.
- **Owner protection**: the platform owner (`OWNER_UID`, exposed as `founder: true` on the profile) is protected in Firestore rules and API from bans/demotion; `isFounder()` reads only `profile.founder === true`.
- **Server-authoritative economy**: credit balances, reward fields (`boostUntil`, `verifiedRequested`, `aiPersonaUnlocked`, `premiumTheme`, `topDev`, `featured`), counters (`followersCount`, `followingCount`, `postsCount`), `invested`, collab acceptance and `credits_log` can only be changed by server functions. Client `credits_log` writes are no-ops.
- **Firestore rules**: deny by default; strict per-field whitelists on create/update; conversation reads/typing keys are owner-only; admin override via `request.auth.token.admin == true`.
- **Storage**: raster images only (`image/jpeg|png|webp|gif`), no SVG; uploads scoped to `/uploads/{uid}/**`, max 8 MB; deletion allowed for owner/admin.
- **API hardening**: shared CORS allow-list (includes `https://devsocio-black.vercel.app`), bounded in-memory rate limiter with optional Upstash backend, request body size caps, `x-real-ip`/`x-vercel-forwarded-for` keying.
- **Headers/CSP**: `vercel.json` sets HSTS, `X-Frame-Options: DENY`, `nosniff`, tight CSP (no `unsafe-inline`/`unsafe-eval` scripts, scoped image hosts). The only inline script is the JSON-LD block, allowed by a pinned SHA-256 hash verified in CI via `scripts/verify-csp.mjs`.
- **Content**: DOMPurify strips all HTML from user text; URLs validated as http(s) before rendering in `href`/`src`/CSS (hostname suffix checks for social links, CSS delimiter rejection, image MIME sniffing on upload).
- **Android**: release signing material is never committed (`android/key.properties`, `*.jks` git-ignored); no AI keys or direct admin-agent paths inside the APK — all AI/credits/admin calls go through the Vercel API with the Firebase ID token.

---

## Getting Started

### Prerequisites
- Node.js 20+ (CI uses Node 20)
- Firebase project with Auth (Email/Password + Google), Firestore and Storage enabled
- Cloudinary account (optional, for image uploads)
- OpenRouter API key (for AI features / Admin Copilot)
- JDK 17+ (CI uses JDK 21) and Android SDK (platform 36) for the Android app

### Web setup

```bash
git clone https://github.com/Sampath0411/Devsocio.git
cd Devsocio
npm ci
cp .env.example .env      # fill in VITE_FIREBASE_* (and Cloudinary if used)
npm run dev               # Vite dev server
npm test                  # Vitest unit tests (52 tests)
npm run build             # production build → dist/
node scripts/verify-csp.mjs   # checks inline JSON-LD hash matches vercel.json CSP
```

Set server-only env vars in Vercel (see `.env.example`): `FIREBASE_SERVICE_ACCOUNT`,
`OPENROUTER_API_KEY`, `AGENT_MODEL`, `CRON_SECRET`, optionally `ALLOWED_ORIGIN`,
`OWNER_UID`, `UPSTASH_REDIS_REST_URL/TOKEN`.

### Deploy

```bash
# Firestore rules + indexes, Storage rules
npx firebase deploy --only firestore:rules,firestore:indexes,storage

# Web + serverless API (connected to the repo in Vercel)
vercel --prod
```

Grant admin access with the Admin SDK (custom claim):

```js
await admin.auth().setCustomUserClaims(uid, { admin: true })
// user must sign out/in (or refresh their ID token) for the claim to take effect
```

### Android App

The native app lives in `android/` (package/applicationId `com.devsocio.devsocio`, minSdk 24, target/compile SDK 36).

```bash
cd android
./gradlew :app:testDebugUnitTest      # JVM unit tests (31 tests)
./gradlew :app:assembleDebug          # → app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleRelease        # signed if key.properties exists, else debug-signed
./gradlew :app:installDebug           # install on a connected device/emulator
```

- **API base URL**: defaults to `https://devsocio-black.vercel.app` (`BuildConfig.API_BASE`). Override at build time with `-PAPI_BASE=...` or env `API_BASE`. Other overridable BuildConfig fields: `WEB_BASE_URL`, `CLOUDINARY_CLOUD`, `CLOUDINARY_PRESET`, `GOOGLE_WEB_CLIENT_ID`, `GITHUB_REPO_URL`.
- **Firebase**: `android/app/google-services.json` is committed with the registered Android app and the release + debug SHA-1 OAuth clients for Google Sign-In.
- **Release signing**: create `android/key.properties` (git-ignored):

  ```properties
  storeFile=C:\\Users\\sampa\\keystores\\devsocio-release.jks
  storePassword=...
  keyAlias=devsocio
  keyPassword=...
  ```

  Without it, release builds fall back to debug signing.
- **Cloudinary (optional)**: leave `CLOUDINARY_CLOUD`/`CLOUDINARY_PRESET` empty to use the image URL fallback.

### CI (GitHub Actions)

`.github/workflows/ci.yml` runs on pushes/PRs to `main` and on manual dispatch:

- **Web job**: `npm ci`, `npm test`, `npm run build`, CSP hash check, uploads `dist` artifact.
- **Android job**: JDK 21, `./gradlew :app:testDebugUnitTest`, `./gradlew :app:assembleDebug`, uploads the debug APK and test report. If the repository secrets below are set, it also writes `android/key.properties`, builds a signed release APK and uploads it:

  | Secret | Value |
  |---|---|
  | `KEYSTORE_BASE64` | base64 of the release `.jks` (`[Convert]::ToBase64String([IO.File]::ReadAllBytes("devsocio-release.jks"))`) |
  | `KEYSTORE_PASSWORD` | keystore password |
  | `KEY_ALIAS` | key alias (`devsocio`) |
  | `KEY_PASSWORD` | key password |

  Optional repository **variables** (`API_BASE`, `WEB_BASE_URL`, `CLOUDINARY_CLOUD`, `CLOUDINARY_PRESET`) override the Android BuildConfig defaults for release builds.

---

## Pages & Routes (web)

| Route | Page | Auth |
|---|---|---|
| `/` | Landing Page | No |
| `/login` | Login | No |
| `/signup` | Sign Up | No |
| `/feed` | Main Feed | Yes |
| `/explore` | Explore | Yes |
| `/ideas` | Ideas Board | Yes |
| `/profile/:username` | User Profile | Yes |
| `/profile/edit` | Edit Profile | Yes |
| `/messages` | DMs | Yes |
| `/notifications` | Notifications | Yes |
| `/credits` | Credits Dashboard | Yes |
| `/settings` | Settings | Yes |
| `/post/:id` | Single Post | Yes |
| `/admin` | Admin Panel | `admin` claim |

---

## Author

**Sampath Satya Saran**
Full-Stack Developer · UI/UX Designer
[LinkedIn](https://linkedin.com/in/sampath1904) · [GitHub](https://github.com/Sampath0411)
