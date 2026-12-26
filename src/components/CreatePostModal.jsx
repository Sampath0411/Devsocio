import { useState } from 'react'
import { AnimatePresence, motion } from 'framer-motion'
import { useStore } from '../store/useStore'
import { useToast } from './Toast'
import { createPost, parseHashtags } from '../lib/db'
import { analyzePost } from '../lib/ai'
import { earnCredits } from '../lib/credits'
import { uploadImage, cloudinaryConfigured } from '../lib/upload'
import { isSafeImageUrl } from '../lib/url'
import { errMessage } from '../lib/api'
import { AILoader, StackPill } from './ui'
import { POST_TYPES } from '../data/mock'
import { TYPE_META } from './postTypes'
import { X, Sparkles, Coins, ImageIcon } from './icons'
import { checkContent } from '../lib/filter'

export default function CreatePostModal({ open, onClose }) {
  const { user } = useStore()
  const toast = useToast()
  const [type, setType] = useState('Code Snippet')
  const [content, setContent] = useState('')
  const [imageUrl, setImageUrl] = useState('')
  const [uploading, setUploading] = useState(false)
  const [publishing, setPublishing] = useState(false)
  const [aiState, setAiState] = useState('idle')
  const [aiResult, setAiResult] = useState('')
  const [aiFailed, setAiFailed] = useState(false)

  const onPickImage = async (e) => {
    const file = e.target.files?.[0]
    if (!file) return
    if (file.size > 10 * 1024 * 1024) {
      toast('Image is too large (max 10 MB)', { tone: 'warning' })
      return
    }
    setUploading(true)
    try {
      setImageUrl(await uploadImage(file))
    } catch (err) {
      toast(errMessage(err, 'Upload failed — paste an image URL instead'), { tone: 'warning' })
    } finally {
      setUploading(false)
      if (e.target) e.target.value = ''
    }
  }

  // Real AI analysis via the server proxy. On failure we say so honestly rather
  // than inventing a score or quote.
  const runAI = async () => {
    if (!content.trim() || aiState === 'loading') return
    setAiState('loading')
    setAiResult('')
    setAiFailed(false)
    try {
      const text = await analyzePost(type, content)
      setAiResult(text)
      setAiFailed(false)
    } catch (err) {
      setAiFailed(true)
      setAiResult(errMessage(err, 'AI analysis is unavailable right now — try again later'))
    }
    setAiState('done')
  }

  const publish = async () => {
    const body = content.trim()
    if (!body || publishing || uploading) return
    if (body.length > 4000) {
      toast('Post is too long (max 4000 characters)', { tone: 'warning' })
      return
    }
    const cleanImage = imageUrl.trim()
    if (cleanImage && !isSafeImageUrl(cleanImage)) {
      toast('Image must be a valid https:// URL', { tone: 'warning' })
      return
    }
    // Feature 9: block profane content before publishing
    const check = checkContent(body)
    if (!check.clean) {
      toast('Post blocked — contains inappropriate language', { tone: 'warning' })
      return
    }
    if (!user?.uid) {
      toast('Please sign in again', { tone: 'warning' })
      return
    }
    setPublishing(true)
    try {
      await createPost({
        authorUid: user.uid,
        author: {
          uid: user.uid,
          username: user.username,
          displayName: user.displayName,
          avatar: user.avatar,
        },
        type,
        content: body,
        imageUrl: cleanImage || null,
        tags: (user.techStack || []).slice(0, 2),
        hashtags: parseHashtags(body).slice(0, 10),
        aiAnalysis: aiState === 'done' && !aiFailed && aiResult ? aiResult.slice(0, 1000) : null,
      }) // → Firestore (PRD §8.2.1); the feed subscription adds it live.
      // Reward via the trusted server. If the call fails the post is still
      // published — we just don't claim the reward client-side.
      let awarded = 0
      try {
        const r = await earnCredits('post_reward')
        awarded = r?.awarded || 0
      } catch {
        /* credits unavailable — post still goes through */
      }
      toast(awarded ? `Post published! +${awarded} credits` : 'Post published', { icon: Coins })
      reset()
      onClose()
    } catch (err) {
      toast(errMessage(err, 'Could not publish post — try again'), { tone: 'warning' })
    } finally {
      setPublishing(false)
    }
  }

  const reset = () => {
    setContent(''); setImageUrl(''); setAiState('idle'); setAiResult(''); setAiFailed(false); setType('Code Snippet')
  }

  return (
    <AnimatePresence>
      {open && (
        <motion.div className="fixed inset-0 z-50 flex items-center justify-center px-4"
          initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }}>
          <div className="absolute inset-0 bg-black/70 backdrop-blur-sm" onClick={publishing ? undefined : onClose} />
          <motion.div
            initial={{ scale: 0.95, opacity: 0, y: 12 }}
            animate={{ scale: 1, opacity: 1, y: 0 }}
            exit={{ scale: 0.95, opacity: 0, y: 12 }}
            transition={{ type: 'spring', stiffness: 350, damping: 30 }}
            className="relative z-10 w-full max-w-lg space-y-4 rounded-2xl border border-border p-5 shadow-2xl"
            style={{ background: 'linear-gradient(135deg, #14213D 0%, #0D1628 100%)' }}
          >
            <div className="flex items-center justify-between">
              <h2 className="font-display text-lg font-bold text-white">Create Post</h2>
              <button
                onClick={onClose}
                disabled={publishing}
                aria-label="Close"
                className="grid h-8 w-8 place-items-center rounded-full border border-border text-text-muted hover:border-white/30 hover:text-white transition-all disabled:opacity-40"
              >
                <X size={15} />
              </button>
            </div>

            <div className="flex flex-wrap gap-1.5">
              {POST_TYPES.map((p) => {
                const { Icon, tint } = TYPE_META[p.type]
                const active = type === p.type
                return (
                  <button
                    key={p.type}
                    onClick={() => { setType(p.type); setAiState('idle'); setAiResult(''); setAiFailed(false) }}
                    className={`pill border text-xs font-semibold transition-all ${
                      active
                        ? 'shadow-glow-sm'
                        : 'border-border text-text-muted hover:border-primary/40 hover:text-white'
                    }`}
                    style={active ? {
                      borderColor: tint,
                      background: `${tint}18`,
                      color: tint,
                    } : {}}
                  >
                    <Icon size={12} /> {p.type}
                  </button>
                )
              })}
            </div>

            <textarea className="input min-h-[120px] resize-none" maxLength={4000}
              placeholder={`Share a ${type.toLowerCase()}…`}
              value={content} onChange={(e) => setContent(e.target.value)} />

            {/* image: upload (if Cloudinary configured) or paste a URL */}
            <div className="space-y-2">
              <div className="flex items-center gap-2">
                {cloudinaryConfigured() && (
                  <label className="btn-ghost cursor-pointer !py-1.5 text-xs">
                    <ImageIcon size={13} /> {uploading ? 'Uploading…' : 'Upload image'}
                    <input type="file" accept="image/jpeg,image/png,image/webp,image/gif" className="hidden" onChange={onPickImage} disabled={uploading} />
                  </label>
                )}
                <input className="input text-xs" placeholder="…or paste an image URL"
                  value={imageUrl} onChange={(e) => setImageUrl(e.target.value)} />
              </div>
              {imageUrl && isSafeImageUrl(imageUrl) && (
                <div className="relative">
                  <img src={imageUrl} alt="preview" className="max-h-48 w-full rounded-card object-cover" />
                  <button onClick={() => setImageUrl('')} aria-label="Remove image"
                    className="absolute right-2 top-2 grid h-7 w-7 place-items-center rounded-full bg-black/60 text-white">
                    <X size={14} />
                  </button>
                </div>
              )}
              {imageUrl && !isSafeImageUrl(imageUrl) && (
                <p className="text-xs text-warning">Image URL must start with https://</p>
              )}
            </div>

            <div
              className="rounded-xl border border-primary/20 p-3.5"
              style={{ background: 'rgba(252,163,17,0.04)' }}
            >
              <div className="flex items-center justify-between gap-3">
                <p className="flex-1 text-xs text-text-muted leading-relaxed">
                  {POST_TYPES.find((p) => p.type === type)?.ai}
                </p>
                <motion.button
                  whileHover={{ scale: 1.03 }}
                  whileTap={{ scale: 0.97 }}
                  onClick={runAI}
                  disabled={!content.trim() || aiState === 'loading'}
                  className="btn-primary shrink-0 !px-3 !py-1.5 text-xs"
                >
                  <Sparkles size={13} /> Run AI
                </motion.button>
              </div>
              {aiState === 'loading' && <div className="mt-2.5"><AILoader label="Analyzing your post…" /></div>}
              {aiState === 'done' && (
                <p className={`mt-2.5 text-sm leading-relaxed border-t border-primary/20 pt-2.5 ${aiFailed ? 'text-text-muted' : 'text-text-secondary'}`}>
                  {aiResult}
                </p>
              )}
            </div>

            <div className="flex items-center justify-between border-t border-border pt-3">
              <div className="flex gap-1.5">
                {(user?.techStack || []).slice(0, 3).map((t) => <StackPill key={t} name={t} />)}
              </div>
              <motion.button
                whileHover={{ scale: 1.03 }}
                whileTap={{ scale: 0.97 }}
                onClick={publish}
                disabled={!content.trim() || publishing || uploading}
                className="btn-primary disabled:opacity-50"
              >
                {publishing ? 'Publishing…' : 'Publish'}
              </motion.button>
            </div>
          </motion.div>
        </motion.div>
      )}
    </AnimatePresence>
  )
}
