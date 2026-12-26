import { useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { useToast } from '../components/Toast'
import { emailSignup, googleLogin, githubLogin, authErrorMessage, validateUsername } from '../lib/auth'
import { earnCredits } from '../lib/credits'
import { errMessage } from '../lib/api'
import { AuthShell, Divider } from './Login'
import { motion } from 'framer-motion'
import { StackPill } from '../components/ui'
import { STACK_COLORS } from '../data/mock'
import { GithubMark, GoogleMark, Coins, Gift } from '../components/icons'

const LEVELS = ['Beginner', 'Builder', 'Senior', 'Founder']
const STACK_OPTIONS = Object.keys(STACK_COLORS)

export default function Signup() {
  const toast = useToast()
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const ref = params.get('ref')
  const [busy, setBusy] = useState(false)

  const [form, setForm] = useState({
    email: '', password: '', username: '', displayName: '',
    devLevel: 'Builder', techStack: ['React'], ref: ref || '',
  })

  const toggleStack = (s) =>
    setForm((f) => ({
      ...f,
      techStack: f.techStack.includes(s) ? f.techStack.filter((x) => x !== s) : [...f.techStack, s],
    }))

  // Award the referral bonus via the trusted server. The Firestore rules
  // block direct credit writes from the client, so there's no offline
  // fallback — if the server is unreachable the toast simply doesn't fire.
  const claimReferral = async () => {
    if (!form.ref) return
    try {
      const { awarded } = await earnCredits('referral_signup')
      if (awarded) toast('+150 referral bonus applied!', { tone: 'success' })
      else toast('Referral code not applied (invalid or already used)', { tone: 'warning' })
    } catch (err) {
      toast(errMessage(err, 'Referral bonus could not be applied — you can try again later'), { tone: 'warning' })
    }
  }

  const oauth = async (fn) => {
    setBusy(true)
    try {
      await fn({ referredBy: form.ref || null })
      toast('+100 credits — welcome to DevSocio!', { icon: Coins })
      await claimReferral()
      navigate('/feed')
    } catch (err) {
      toast(authErrorMessage(err), { tone: 'warning' })
    } finally {
      setBusy(false)
    }
  }

  const submit = async (e) => {
    e?.preventDefault()
    const usernameErr = validateUsername(form.username)
    if (usernameErr) { toast(usernameErr, { tone: 'warning' }); return }
    if (!form.password || form.password.length < 8) {
      toast('Password must be at least 8 characters', { tone: 'warning' })
      return
    }
    setBusy(true)
    try {
      await emailSignup({ ...form, referredBy: form.ref || null })
      toast('+100 credits — welcome to DevSocio!', { icon: Coins })
      await claimReferral()
      navigate('/feed')
    } catch (err) {
      toast(authErrorMessage(err), { tone: 'warning' })
    } finally {
      setBusy(false)
    }
  }

  return (
    <AuthShell title="Join DevSocio" subtitle="Create your developer profile in seconds">
      {ref && (
        <div className="flex items-center gap-2 rounded-input border border-success/40 px-3 py-2 text-xs text-success"
          style={{ background: 'rgba(34,197,94,0.07)' }}>
          <Gift size={14} /> Referral <b>{ref}</b> applied — you both get +150 credits!
        </div>
      )}

      <button disabled={busy} onClick={() => oauth(githubLogin)} className="btn-ghost w-full justify-center">
        <GithubMark /> Sign up with GitHub
      </button>
      <button disabled={busy} onClick={() => oauth(googleLogin)} className="btn-ghost w-full justify-center">
        <GoogleMark /> Sign up with Google
      </button>

      <Divider />

      <form onSubmit={submit} className="space-y-3">
        <div className="grid grid-cols-2 gap-2">
          <input className="input" placeholder="Username" maxLength={24} value={form.username}
            onChange={(e) => setForm({ ...form, username: e.target.value.replace(/[^a-zA-Z0-9_]/g, '') })} />
          <input className="input" placeholder="Display name" maxLength={40} value={form.displayName}
            onChange={(e) => setForm({ ...form, displayName: e.target.value })} />
        </div>
        <input className="input" type="email" placeholder="Email" required value={form.email}
          onChange={(e) => setForm({ ...form, email: e.target.value })} />
        <input className="input" type="password" placeholder="Password (min 8 chars)" required minLength={8}
          autoComplete="new-password" value={form.password}
          onChange={(e) => setForm({ ...form, password: e.target.value })} />

        <div>
          <p className="mb-1.5 text-xs font-semibold text-text-muted">Dev level</p>
          <div className="grid grid-cols-4 gap-1.5">
            {LEVELS.map((l) => (
              <button type="button" key={l} onClick={() => setForm({ ...form, devLevel: l })}
                className={`rounded-input border px-2 py-2 text-xs font-bold transition-all ${
                  form.devLevel === l
                    ? 'border-primary bg-primary/15 text-primary shadow-glow-sm'
                    : 'border-border text-text-muted hover:border-primary/40 hover:text-white'
                }`}>
                {l}
              </button>
            ))}
          </div>
        </div>

        <div>
          <p className="mb-1.5 text-xs font-semibold text-text-muted">Tech stack</p>
          <div className="flex flex-wrap gap-1.5">
            {STACK_OPTIONS.map((s) => {
              const active = form.techStack.includes(s)
              return (
                <button type="button" key={s} onClick={() => toggleStack(s)}
                  className={active ? '' : 'opacity-40 hover:opacity-80'}>
                  <StackPill name={s} />
                </button>
              )
            })}
          </div>
        </div>

        <input className="input" placeholder="Referral code (optional)" value={form.ref}
          onChange={(e) => setForm({ ...form, ref: e.target.value })} />

        <button type="submit" disabled={busy} className="btn-primary w-full justify-center">
          {busy ? 'Creating account…' : 'Create account'}
        </button>
      </form>

      <p className="text-center text-sm text-text-muted">
        Already have an account? <Link to="/login" className="font-semibold text-primary hover:underline">Log in</Link>
      </p>
      <p className="text-center text-[11px] leading-relaxed text-text-muted">
        By creating an account you agree to DevSocio&apos;s Terms of Service and Privacy Policy.
      </p>
    </AuthShell>
  )
}
