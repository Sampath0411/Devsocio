import { Component, useEffect, useRef, useState } from 'react'
import { Routes, Route, Navigate, useLocation, useNavigate } from 'react-router-dom'
import { AnimatePresence } from 'framer-motion'
import { onAuthStateChanged } from 'firebase/auth'
import { auth, firebaseInitialized, initAnalytics } from './firebase'
import { ensureProfile, hasAdminClaim, logout } from './lib/auth'
import { reportError } from './lib/errorReporter'
import {
  subscribeProfile,
  subscribePosts,
  subscribeUsers,
  subscribeMyLikes,
  subscribeMySaves,
  subscribeMyFollowing,
  touchPresence,
  markOnboardingDone,
} from './lib/db'
import { useStore } from './store/useStore'
import { claimPostMilestone } from './lib/credits'
import { useToast, ToastProvider } from './components/Toast'
import PageLoader from './components/PageLoader'
import Layout from './components/Layout'
import OnboardingTour from './components/OnboardingTour'

import Landing from './pages/Landing'
import Login from './pages/Login'
import Signup from './pages/Signup'
import Feed from './pages/Feed'
import Explore from './pages/Explore'
import Ideas from './pages/Ideas'
import Profile from './pages/Profile'
import EditProfile from './pages/EditProfile'
import Credits from './pages/Credits'
import Messages from './pages/Messages'
import Notifications from './pages/Notifications'
import PostDetail from './pages/PostDetail'
import Admin from './pages/Admin'
import Settings from './pages/Settings'

// ---- Error Boundary ----
class ErrorBoundary extends Component {
  constructor(props) {
    super(props)
    this.state = { hasError: false }
  }
  static getDerivedStateFromError() {
    return { hasError: true }
  }
  componentDidCatch(error, info) {
    reportError('react.render', {
      message: error?.message || String(error),
      stack: (error?.stack || '') + '\n' + (info?.componentStack || ''),
    })
  }
  render() {
    if (this.state.hasError) {
      return (
        <div className="grid min-h-screen place-items-center bg-bg p-6 text-center">
          <div className="max-w-sm space-y-3">
            <h1 className="font-display text-xl font-bold text-text-primary">Something went wrong</h1>
            <p className="text-sm text-text-muted">The error was logged. Try reloading.</p>
            <button className="btn-primary" onClick={() => window.location.reload()}>Reload</button>
          </div>
        </div>
      )
    }
    return this.props.children
  }
}

// ---- Guards ----
function Protected({ children, wide }) {
  const firebaseUser = useStore((s) => s.firebaseUser)
  const location = useLocation()
  if (!firebaseInitialized) return <Navigate to="/" replace />
  if (!firebaseUser) return <Navigate to="/login" replace state={{ from: location }} />
  return <Layout wide={wide}>{children}</Layout>
}

function AdminOnly({ children }) {
  const firebaseUser = useStore((s) => s.firebaseUser)
  const isAdmin = useStore((s) => s.isAdmin)
  const adminResolved = useStore((s) => s.adminResolved)
  const location = useLocation()
  if (!firebaseInitialized) return <Navigate to="/" replace />
  if (!firebaseUser) return <Navigate to="/login" replace state={{ from: location }} />
  if (!adminResolved) {
    return (
      <div className="grid min-h-screen place-items-center bg-bg p-6 text-sm text-text-muted">
        Checking access…
      </div>
    )
  }
  if (!isAdmin) return <Navigate to="/feed" replace />
  return <Layout wide>{children}</Layout>
}

// ---- Auth-gated Login/Signup wrappers ----
function LoginGate() {
  const firebaseUser = useStore((s) => s.firebaseUser)
  if (!firebaseInitialized) {
    return (
      <div className="grid min-h-screen place-items-center bg-bg p-6 text-center">
        <div className="max-w-sm space-y-4">
          <h1 className="font-display text-xl font-bold text-text-primary">Firebase not configured</h1>
          <p className="text-sm text-text-muted">
            Set <code className="text-primary">VITE_FIREBASE_*</code> env vars in Vercel to enable authentication.
          </p>
          <button className="btn-primary" onClick={() => window.location.reload()}>Retry</button>
        </div>
      </div>
    )
  }
  if (firebaseUser) return <Navigate to="/feed" replace />
  return <Login />
}

function SignupGate() {
  const firebaseUser = useStore((s) => s.firebaseUser)
  if (!firebaseInitialized) {
    return (
      <div className="grid min-h-screen place-items-center bg-bg p-6 text-center">
        <div className="max-w-sm space-y-4">
          <h1 className="font-display text-xl font-bold text-text-primary">Firebase not configured</h1>
          <p className="text-sm text-text-muted">
            Set <code className="text-primary">VITE_FIREBASE_*</code> env vars in Vercel to enable authentication.
          </p>
          <button className="btn-primary" onClick={() => window.location.reload()}>Retry</button>
        </div>
      </div>
    )
  }
  if (firebaseUser) return <Navigate to="/feed" replace />
  return <Signup />
}

// ---- App ----
export default function App() {
  // Subscribe only to what App itself renders on (avoids re-rendering the
  // whole route tree on every store change).
  const authReady = useStore((s) => s.authReady)
  const toast = useToast()

  const [showTour, setShowTour] = useState(false)
  const claimedMilestones = useRef(new Set())

  // Surface store errors as toasts.
  useEffect(() => {
    const unsub = useStore.subscribe((state, prev) => {
      const err = state._lastError
      if (err && err !== prev._lastError) {
        toast(err.message || 'Something went wrong', { tone: 'warning' })
        useStore.getState().clearLastError()
      }
    })
    return unsub
  }, [toast])

  // Fallback: force authReady after 8s so preloader never hangs dead.
  useEffect(() => {
    const t = setTimeout(() => {
      if (!useStore.getState().authReady) useStore.getState().setAuthReady(true)
    }, 8000)
    return () => clearTimeout(t)
  }, [])

  // Init Firebase + auth + subscriptions.
  useEffect(() => {
    initAnalytics()
    const {
      setPosts, setUsers, setLikes, setSaved, setFollowing, setFirebaseUser,
      setProfile, clearAuth, setIsAdmin, setAdminResolved, setAuthReady, setPostsLoaded,
    } = useStore.getState()
    // Posts require a signed-in user under Firestore rules; subscribing before
    // auth resolves triggers a permanent permission-denied that never retries.
    const startPosts = () => subscribePosts((posts) => {
      setPosts(posts)
      setPostsLoaded(true)
      const { firebaseUser: u } = useStore.getState()
      if (!u) return
      const mine = posts.filter((p) => p.authorUid === u.uid)
      const set = claimedMilestones.current
      for (const p of mine) {
        if (p.likes >= 10 && !p.milestone10Paid && !set.has(p.postId + '_10')) {
          set.add(p.postId + '_10')
          claimPostMilestone('post_10_likes', p.postId)
            .then((r) => { if (!r?.awarded) set.delete(p.postId + '_10') })
            .catch(() => set.delete(p.postId + '_10'))
        }
        if (p.likes >= 50 && !p.milestone50Paid && !set.has(p.postId + '_50')) {
          set.add(p.postId + '_50')
          claimPostMilestone('post_50_likes', p.postId)
            .then((r) => { if (!r?.awarded) set.delete(p.postId + '_50') })
            .catch(() => set.delete(p.postId + '_50'))
        }
      }
    })
    let unsubPosts = null
    let unsubUsers = null
    let unsubProfile = null
    let unsubGraph = []

    const stopGraph = () => { unsubGraph.forEach((fn) => fn?.()); unsubGraph = [] }

    let presenceTimer = null
    const stopPresence = () => { if (presenceTimer) clearInterval(presenceTimer); presenceTimer = null }

    const unsubAuth = auth ? onAuthStateChanged(auth, async (u) => {
      unsubProfile?.()
      unsubProfile = null
      // Drop any previous user-scoped subscriptions (e.g. from a stale
      // onAuthStateChanged null-firing before the actual user resolved).
      unsubUsers?.(); unsubUsers = null
      unsubPosts?.(); unsubPosts = null
      stopGraph()
      stopPresence()
      setFirebaseUser(u)
      // Fire authReady ASAP so preloader disappears and app shell renders.
      // Profile + graph subscriptions load asynchronously behind the shell.
      setAuthReady(true)
      if (u) {
        setPostsLoaded(false)
        unsubPosts = startPosts()
        setIsAdmin(false)
        setAdminResolved(false)
        // Admin status comes from the `admin: true` custom claim on the ID
        // token, never from the user's (user-chosen) email address.
        const claimPromise = hasAdminClaim(u)
          .then((flag) => {
            if (auth?.currentUser?.uid === u.uid) {
              setIsAdmin(flag)
              setAdminResolved(true)
            }
            return flag
          })
          .catch(() => {
            if (auth?.currentUser?.uid === u.uid) {
              setIsAdmin(false)
              setAdminResolved(true)
            }
            return false
          })
        touchPresence(u.uid)
        presenceTimer = setInterval(() => touchPresence(u.uid), 60 * 1000)
        unsubGraph = [
          subscribeMyLikes(u.uid, setLikes),
          subscribeMySaves(u.uid, setSaved),
          subscribeMyFollowing(u.uid, setFollowing),
        ]
        try {
          const initial = await ensureProfile(u)
          // Guard against a newer auth event (sign-out / account switch).
          if (auth?.currentUser?.uid !== u.uid) return
          const adminFlag = await claimPromise
          if (initial.banned && !adminFlag) { await logout(); return }
          setProfile(initial)
          // Only after the user profile exists do we subscribe to the user
          // directory (and all subscriptions require auth to be resolved).
          if (!unsubUsers) unsubUsers = subscribeUsers(setUsers)
          unsubProfile = subscribeProfile(u.uid, (p) => {
            if (!p) return
            if (p.banned && !useStore.getState().isAdmin) { logout(); return }
            setProfile(p)
          })
          if (!initial.onboardingDone) setShowTour(true)
        } catch (err) {
          if (auth?.currentUser?.uid !== u.uid) return
          setAdminResolved(true)
          setProfile({
            uid: u.uid,
            username: ((u.email || u.uid).split('@')[0] || 'dev').slice(0, 24),
            displayName: u.displayName || 'Developer',
            avatar: u.photoURL || `https://api.dicebear.com/7.x/pixel-art/svg?seed=${u.uid}&backgroundColor=E9E4DA`,
            devLevel: 'Builder', techStack: ['React'], credits: 0, links: {}, projects: [],
            onboardingDone: true, verified: false, founder: false, banned: false,
          })
          reportError('app.profileInit', { message: err?.message || String(err) })
        }
      } else {
        // User signed out — unsubscribe user-scoped listeners
        unsubUsers?.(); unsubUsers = null
        unsubPosts?.(); unsubPosts = null
        clearAuth()
        setShowTour(false)
      }
    }) : (() => { setAuthReady(true); return undefined })()

    return () => {
      unsubAuth()
      unsubProfile?.()
      unsubPosts?.()
      unsubUsers?.()
      stopGraph()
      stopPresence()
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  return (
    <ToastProvider>
      <AnimatePresence>
        {!authReady && <PageLoader key="loader" />}
      </AnimatePresence>

      {showTour && (
        <OnboardingTour onDone={() => {
          setShowTour(false)
          if (auth?.currentUser) markOnboardingDone(auth.currentUser.uid).catch(() => {})
        }} />
      )}

      {authReady && (
        <ErrorBoundary>
        <Routes>
          <Route path="/" element={<Landing />} />
          <Route path="/login" element={<LoginGate />} />
          <Route path="/signup" element={<SignupGate />} />
          <Route path="/feed" element={<Protected><Feed /></Protected>} />
          <Route path="/explore" element={<Protected><Explore /></Protected>} />
          <Route path="/ideas" element={<Protected><Ideas /></Protected>} />
          <Route path="/profile/edit" element={<Protected wide><EditProfile /></Protected>} />
          <Route path="/profile/:username" element={<Protected><Profile /></Protected>} />
          {/* Short public profile URL used by mobile share links (Env.profileUrl). */}
          <Route path="/u/:username" element={<Protected><Profile /></Protected>} />
          <Route path="/messages" element={<Protected wide><Messages /></Protected>} />
          <Route path="/messages/:id" element={<Protected wide><Messages /></Protected>} />
          <Route path="/notifications" element={<Protected><Notifications /></Protected>} />
          <Route path="/credits" element={<Protected wide><Credits /></Protected>} />
          <Route path="/settings" element={<Protected wide><Settings /></Protected>} />
          <Route path="/post/:id" element={<Protected><PostDetail /></Protected>} />
          <Route path="/admin" element={<AdminOnly><Admin /></AdminOnly>} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
        </ErrorBoundary>
      )}
    </ToastProvider>
  )
}
