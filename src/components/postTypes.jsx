import { Code2, ImageIcon, Lightbulb, Smile, HelpCircle, Flame } from './icons'

// Post type -> { icon component, tint colour }. Mirrors POST_TYPES in mock.js.
// Tints are AA-readable on white / soft tinted chips.
export const TYPE_META = {
  'Code Snippet':      { Icon: Code2,       tint: '#2743F0' },
  'Project Showcase':  { Icon: ImageIcon,   tint: '#0B7A45' },
  'Idea Post':         { Icon: Lightbulb,   tint: '#B45309' },
  'Dev Meme':          { Icon: Smile,       tint: '#BE185D' },
  'Question / Help':   { Icon: HelpCircle,  tint: '#1A5FC4' },
  'Opinion / Take':    { Icon: Flame,       tint: '#C2410C' },
}

export const ICON_BY_KEY = { Code2, ImageIcon, Lightbulb, Smile, HelpCircle, Flame }
