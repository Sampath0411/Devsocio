# DevSocio 🚀

> **Where Developers Live Online**

A social platform built for developers — a visual feed, project showcase, ideas board,
real-time DMs, credits/referrals and AI feedback in one place.

![Stack](https://img.shields.io/badge/Stack-React%20%2B%20Vite%20%2B%20Firebase%20%2B%20Vercel%20Functions-blue?style=flat-square)
![Mobile](https://img.shields.io/badge/Mobile-Flutter-blue?style=flat-square)
![License](https://img.shields.io/badge/License-Private-red?style=flat-square)

---

## Tech Stack

| Layer | Technology |
|---|---|
| Web frontend | React 18 + Vite + Tailwind CSS + Framer Motion |
| State | Zustand |
| Database / Realtime | Firebase Firestore (web + Flutter SDKs) |
| Auth | Firebase Auth (email/password + Google popup on web; Google Sign-In on mobile) |
| Server API | Vercel Serverless Functions (`api/*.js`, ESM) |
| Server SDK | Firebase Admin (`firebase-admin`) |
| AI | OpenRouter via `/api/ai` (bio, idea scoring, post analysis) and `/api/agent` (Admin Copilot with tool calling) |
| Image uploads | Cloudinary (web: unsigned preset; mobile: unsigned upload with MIME sniffing) |
| Rate limiting | Shared helper `api/_lib/secure.js` — in-memory per instance, with optional Upstash Redis (`UPSTASH_REDIS_REST_URL/TOKEN`) |
| Hosting | Vercel (web + `/api/*`); Firebase config deploys Firestore + Storage rules/indexes |

There is **no Express server, no JWT/bcrypt auth, no Anthropic/Claude API, no Resend email
and no Zod** — auth is Firebase Auth and all server logic lives in Vercel functions under `api/`.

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
├── mobile/                    # Flutter app (lib/src/{core,data,models,features,widgets,router})
├── firestore.rules            # Firestore security rules (deny-by-default; owner UID protected)
├── firestore.indexes.json     # Composite indexes + collection-group overrides
├── storage.rules              # Storage rules (raster images only, owner-scoped writes)
├── firebase.json              # Firestore + Storage deploy config (hosting rewrites skip /api)
├── vercel.json                # Rewrites, security headers/CSP, cron schedule
└── .env.example               # Client + server env vars
```

---

## Features

- **Feed** — 6 post types (Code Snippet, Project Showcase, Idea, Meme, Question/Help, Opinion), likes, comments, reposts, image uploads
- **Stories** — 24-hour stories with emoji reactions
- **Explore** — search devs/posts/stacks/hashtags, filters (open to collab, co-founder, beginner-friendly, trending), top developer by credits
- **Ideas Board** — AI market score + strengths/weaknesses/competitors; invest credits (server-checked)
- **DMs** — sorted-member conversations (`uidA__uidB`), reads/typing maps, replies, reactions, forwards, collab requests + accept bonus
- **Notifications** — likes, follows, comments, mentions, collab requests
- **Credits** — server-enforced earning (signup, daily login + streak, first post, post milestones, collab, referral) and spending (featured post, boost, verified request, AI persona, theme, Top Dev, extra credits)
- **Admin panel** (`/admin`, requires `admin: true` ID-token custom claim) — moderation queue, error log, member management, AI Copilot with approval-gated actions, monitor digest
- **Mobile app** — Flutter client mirroring the web feature set

---

## Security Model

- **Auth**: Firebase Auth ID tokens on every `/api/*` call (`verifyIdToken(token, true)`). Admin endpoints require the `admin === true` custom claim. Admin UI is gated on the same claim — emails are never trusted for privilege.
- **Owner protection**: the platform owner (`OWNER_UID`, exposed as `founder: true` on the profile) is protected in Firestore rules and API from bans/demotion; `isFounder()` reads only `profile.founder === true`.
- **Server-authoritative economy**: credit balances, reward fields (`boostUntil`, `verifiedRequested`, `aiPersonaUnlocked`, `premiumTheme`, `topDev`, `featured`), counters (`followersCount`, `followingCount`, `postsCount`), `invested`, collab acceptance and `credits_log` can only be changed by server functions. Client `credits_log` writes are no-ops.
- **Firestore rules**: deny by default; strict per-field whitelists on create/update; conversation reads/typing keys are owner-only; admin override via `request.auth.token.admin == true`.
- **Storage**: raster images only (`image/jpeg|png|webp|gif`), no SVG; uploads scoped to `/uploads/{uid}/**`, max 8 MB; deletion allowed for owner/admin.
- **API hardening**: shared CORS allow-list, bounded in-memory rate limiter with optional Upstash backend, request body size caps, `x-real-ip`/`x-vercel-forwarded-for` keying.
- **Headers/CSP**: `vercel.json` sets HSTS, `X-Frame-Options: DENY`, `nosniff`, tight CSP (no `unsafe-inline`/`unsafe-eval` scripts, scoped image hosts).
- **Content**: DOMPurify strips all HTML from user text; URLs validated as http(s) before rendering in `href`/`src`/CSS.

---

## Getting Started

### Prerequisites
- Node.js 18+
- Firebase project with Auth (Email/Password + Google), Firestore and Storage enabled
- Cloudinary account (optional, for image uploads)
- OpenRouter API key (for AI features / Admin Copilot)
- Flutter SDK 3.x (only if building the mobile app)

### Web setup

```bash
git clone https://github.com/Sampath0411/Devsocio.git
cd Devsocio
npm install
cp .env.example .env      # fill in VITE_FIREBASE_* (and Cloudinary if used)
npm run dev               # Vite dev server
npm run build             # production build → dist/
```

Set server-only env vars in Vercel (see `.env.example`): `FIREBASE_SERVICE_ACCOUNT`,
`OPENROUTER_API_KEY`, `AGENT_MODEL`, `CRON_SECRET`, optionally `ALLOWED_ORIGIN`,
`OWNER_UID`, `UPSTASH_REDIS_REST_URL/TOKEN`.

### Deploy

```bash
# Firestore rules + indexes, Storage rules (Firebase Hosting serves the SPA only —
# /api/* must be served by Vercel)
npx firebase deploy --only firestore:rules,firestore:indexes,storage

# Web + serverless API (connected to the repo in Vercel)
vercel --prod
```

Grant admin access with the Admin SDK (custom claim):

```js
await admin.auth().setCustomUserClaims(uid, { admin: true })
// user must sign out/in (or refresh their ID token) for the claim to take effect
```

### Mobile setup

```bash
cd mobile
flutter pub get
# provide android/app/google-services.json + Firebase options + Cloudinary preset in lib/src/core/env.dart
flutter run
```

Mobile API calls use the deployed web origin (`Env.webBaseUrl`). See `mobile/lib/src/core/env.dart`.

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
