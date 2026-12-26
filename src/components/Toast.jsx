import { createContext, useContext, useCallback, useState } from 'react'
import { AnimatePresence, motion } from 'framer-motion'
import { Coins, Check, AlertTriangle } from './icons'

// Toast system for credits/referral/level events (PRD §6.6).
// Pass an icon component via opts.icon; defaults by tone.
const ToastContext = createContext(() => {})
export const useToast = () => useContext(ToastContext)

const TONE = {
  primary: { color: '#2743F0', Icon: Coins },
  success: { color: '#0B7A45', Icon: Check },
  warning: { color: '#B45309', Icon: AlertTriangle },
}

let nextId = 1

export function ToastProvider({ children }) {
  const [toasts, setToasts] = useState([])

  const toast = useCallback((message, opts = {}) => {
    const id = nextId++
    const tone = TONE[opts.tone] || TONE.primary
    // Accept only component icons; ignore legacy emoji-string icons.
    const Icon = typeof opts.icon === 'function' ? opts.icon : tone.Icon
    setToasts((t) => [...t, { id, message, Icon, color: tone.color }])
    setTimeout(() => setToasts((t) => t.filter((x) => x.id !== id)), opts.duration || 3200)
  }, [])

  return (
    <ToastContext.Provider value={toast}>
      {children}
      <div
        role="status"
        aria-live="polite"
        aria-atomic="true"
        className="pointer-events-none fixed right-4 top-20 z-[70] flex w-80 max-w-[calc(100vw-2rem)] flex-col gap-2"
      >
        <AnimatePresence>
          {toasts.map((t) => (
            <motion.div
              key={t.id}
              initial={{ opacity: 0, x: 40, y: -8 }}
              animate={{ opacity: 1, x: 0, y: 0 }}
              exit={{ opacity: 0, x: 40 }}
              transition={{ type: 'spring', stiffness: 380, damping: 28 }}
              className="pointer-events-auto flex items-center gap-3 rounded-card border bg-surface px-4 py-3 shadow-lift"
              style={{ borderColor: `${t.color}40` }}
            >
              <motion.span
                initial={{ rotateY: 0, scale: 0.6 }}
                animate={{ rotateY: 360, scale: 1 }}
                transition={{ duration: 0.5 }}
                className="grid h-8 w-8 shrink-0 place-items-center rounded-full"
                style={{ backgroundColor: `${t.color}18`, color: t.color }}
              >
                <t.Icon size={16} />
              </motion.span>
              <span className="text-sm font-medium text-text-primary">{t.message}</span>
            </motion.div>
          ))}
        </AnimatePresence>
      </div>
    </ToastContext.Provider>
  )
}
