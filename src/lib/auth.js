// Auth + user-profile helpers built on Firebase Auth and Firestore.
import {
  createUserWithEmailAndPassword,
  signInWithEmailAndPassword,
  signInWithPopup,
  sendPasswordResetEmail,
  updateProfile,
  signOut,
} from 'firebase/auth'
import { doc, getDoc, setDoc, updateDoc, serverTimestamp } from 'firebase/firestore'
import { auth, db, googleProvider, githubProvider } from '../firebase'

// Platform owner UID — baked into Firestore rules, which prevent anyone
// (including admins) from banning or demoting the owner. It is not a secret;
// it is only used here to re-assert the owner's flags on their own profile,
// which the rules permit exclusively for this UID.
export const OWNER_UID = 'MQfcNaP1wwfe7v9ZOxwLtsbuRqn2'

// Admin access is granted via a Firebase Auth custom claim (`admin: true`)
// set with the Admin SDK. It is checked asynchronously from the ID token —
// never from the email, which users can choose at sign-up. Security is
// enforced server-side (Firestore rules + API endpoints); this is only the
// UI visibility hint.
export async function hasAdminClaim(user) {
  if (!user || typeof user.getIdTokenResult !== 'function') return false
  try {
    const result = await user.getIdTokenResult()
    return result?.claims?.admin === true
  } catch {
    return false
  }
}

// The platform owner/founder is shown specially to everyone. Detected from
// the persisted `founder` flag (set server-side / by the protected owner
// bootstrap), never from an email address.
export const isFounder = (user) => user?.founder === true

const avatarFor = (seed) =>
  `https://api.dicebear.com/7.x/pixel-art/svg?seed=${encodeURIComponent(seed)}&backgroundColor=007991`

// Which sign-in method created/owns this account: 'google' | 'github' | 'email'.
function providerOf(user) {
  const id = user?.providerData?.[0]?.providerId || ''
  if (id.includes('google')) return 'google'
  if (id.includes('github')) return 'github'
  return 'email'
}

// Derive a valid fallback username (3–24 chars, letters/digits/underscores).
function defaultUsername(user) {
  const raw = (user.email || user.uid || 'dev')
    .split('@')[0]
    .replace(/[^a-zA-Z0-9_]/g, '_')
    .replace(/^_+|_+$/g, '')
  let base = raw.slice(0, 20) || 'dev'
  if (base.length < 3) base = `${base}dev`
  return base.slice(0, 24)
}

// Default profile written to users/{uid} on first sign-in (PRD §8.3).
// Must stay in sync with the `users/{uid}` create contract in firestore.rules.
function defaultProfile(user, extra = {}) {
  const base = defaultUsername(user)
  const username = extra.username || base
  const displayName = (extra.displayName || user.displayName || username).slice(0, 80)
  const profile = {
    uid: user.uid,
    username,
    usernameLower: username.toLowerCase(),
    displayName,
    displayNameLower: displayName.toLowerCase(),
    // Persist lowercase so lookups by email resolve regardless of capitalisation.
    email: (user.email || '').toLowerCase(),
    bio: (extra.bio || 'New on DevSocio — building things in public.').slice(0, 500),
    avatar: user.photoURL || avatarFor(username),
    coverUrl: '',
    banner: '',
    devLevel: extra.devLevel || 'Builder',
    techStack: Array.isArray(extra.techStack) && extra.techStack.length ? extra.techStack : ['React'],
    provider: providerOf(user), // how they signed up (for Admin analytics)
    referredBy: extra.referredBy || null, // referrer's username (PRD §5.3)
    credits: 100, // +100 on signup (PRD §5.1)
    followersCount: 0,
    followingCount: 0,
    postsCount: 0,
    openToCollab: true,
    lookingForCofounder: false,
    links: {},
    projects: [],
    onboardingDone: false,
    // Privilege flags always start false; only server-side code (Admin SDK)
    // or the protected owner branch can elevate them.
    verified: false,
    founder: false,
    topDev: false,
    premiumTheme: null,
    banned: false,
    createdAt: serverTimestamp(),
  }
  if (user.uid === OWNER_UID) {
    // Rules only allow these elevated flags when the doc UID is the owner UID.
    profile.verified = true
    profile.founder = true
    profile.moderator = true
    profile.banned = false
  }
  return profile
}

// Create the Firestore profile doc if it doesn't already exist.
// Best-effort: if Firestore is unreachable we DON'T fail sign-in — we return a
// local default and let the live snapshot sync the real doc once reachable.
export async function ensureProfile(user, extra = {}) {
  const fallback = defaultProfile(user, extra)
  try {
    const ref = doc(db, 'users', user.uid)
    const snap = await getDoc(ref)
    if (!snap.exists()) {
      await setDoc(ref, fallback)
      return fallback
    }
    // Backfill the provider on accounts created before we tracked it, and
    // stamp the last login so Admin analytics stay accurate.
    const data = snap.data()
    const patch = { lastLoginAt: serverTimestamp() }
    if (!data.provider) patch.provider = providerOf(user)
    if (user.uid === OWNER_UID) {
      // Re-assert owner protection on every login (rules allow owner only).
      patch.verified = true
      patch.founder = true
      patch.moderator = true
      patch.banned = false
    }
    try {
      await updateDoc(ref, patch)
    } catch (err) {
      // Non-fatal (e.g. offline) — still return the persisted profile.
      // eslint-disable-next-line no-console
      console.warn('[DevSocio] profile backfill failed:', err?.message || err)
    }
    // Return the persisted doc (with non-sentinel patch fields) so callers
    // never render an unresolved FieldValue sentinel.
    return {
      ...data,
      ...(patch.provider ? { provider: patch.provider } : {}),
      ...(user.uid === OWNER_UID
        ? { verified: true, founder: true, moderator: true, banned: false }
        : {}),
    }
  } catch (err) {
    // eslint-disable-next-line no-console
    console.warn('[DevSocio] Firestore profile unavailable, using local default:', err?.message || err)
    return fallback
  }
}

// Username rules: 3-24 chars, alphanumeric + underscore only.
// Must not start or end with underscore, and cannot be just digits.
export function validateUsername(username) {
  if (!username || typeof username !== 'string') return 'Username is required'
  const u = username.trim()
  if (u.length < 3) return 'Username must be at least 3 characters'
  if (u.length > 24) return 'Username must be at most 24 characters'
  if (!/^[a-zA-Z0-9][a-zA-Z0-9_]*[a-zA-Z0-9]$/.test(u) && !/^[a-zA-Z0-9]$/.test(u)) {
    return 'Username: letters, numbers, underscores only. Must start/end with letter or number.'
  }
  if (/^\d+$/.test(u)) return 'Username cannot be only numbers'
  return null // valid
}

export async function emailSignup({ email, password, username, displayName, devLevel, techStack, referredBy }) {
  const cred = await createUserWithEmailAndPassword(auth, email, password)
  if (displayName) await updateProfile(cred.user, { displayName })
  await ensureProfile(cred.user, { username, displayName, devLevel, techStack, referredBy })
  return cred.user
}

export async function emailLogin({ email, password }) {
  const cred = await signInWithEmailAndPassword(auth, email, password)
  await ensureProfile(cred.user)
  return cred.user
}

export async function googleLogin(extra = {}) {
  const cred = await signInWithPopup(auth, googleProvider)
  await ensureProfile(cred.user, extra)
  return cred.user
}

export async function githubLogin(extra = {}) {
  const cred = await signInWithPopup(auth, githubProvider)
  await ensureProfile(cred.user, extra)
  return cred.user
}

export function logout() {
  return signOut(auth)
}

export async function resetPassword(email) {
  await sendPasswordResetEmail(auth, email)
}

// Turn Firebase auth errors into friendly text for toasts.
export function authErrorMessage(err) {
  const code = err?.code || ''
  const map = {
    'auth/invalid-email': 'That email looks invalid.',
    'auth/email-already-in-use': 'An account already exists with that email.',
    'auth/weak-password': 'Password should be at least 8 characters.',
    'auth/invalid-credential': 'Incorrect email or password.',
    'auth/user-not-found': 'No account found with that email.',
    'auth/wrong-password': 'Incorrect password.',
    'auth/popup-closed-by-user': 'Sign-in popup was closed.',
    'auth/operation-not-allowed': 'This sign-in method isn’t enabled in Firebase yet.',
    'auth/unauthorized-domain': 'This domain isn’t authorized in Firebase Auth settings.',
    'auth/too-many-requests': 'Too many attempts — try again later.',
  }
  return map[code] || err?.message || 'Something went wrong. Please try again.'
}
