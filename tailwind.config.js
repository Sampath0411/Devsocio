/** @type {import('tailwindcss').Config} */
// DevSocio design tokens — "Paper & Ink" (light editorial system).
//   Paper    #F7F5F0  · warm page background
//   Surface  #FFFFFF  · raised cards, panels, nav
//   Ink      #161513  · primary text
//   Muted    #6B675F  · secondary text (AA on paper & white)
//   Hairline #E4DFD5  · crisp 1px borders
//   Cobalt   #2743F0  · primary accent / CTAs
//   Tangerine#FF5A2B  · warm secondary accent, used sparingly
export default {
  content: ['./index.html', './src/**/*.{js,jsx}'],
  theme: {
    extend: {
      colors: {
        // Brand
        primary: '#2743F0',        // Electric cobalt — main CTA / accent
        'primary-soft': '#4E66F7', // Lighter cobalt — hover / secondary
        'primary-dark': '#1C33C7', // Pressed / hover on solid buttons
        'primary-tint': '#EDF0FE', // Soft cobalt wash for chips & active nav
        accent: '#FF5A2B',         // Tangerine — highlights / badges
        'accent-soft': '#FF7A52',
        'accent-dark': '#D9410F',
        'accent-tint': '#FFF0EA',

        // Surfaces
        bg: '#F7F5F0',             // Warm paper
        surface: '#FFFFFF',        // Raised white
        'surface-2': '#F1EEE7',    // Subtle raised / hover on paper
        'surface-3': '#E9E4DA',    // Inset / pressed / tracks
        border: '#E4DFD5',         // Hairline
        'border-light': '#EFEBE3', // Even lighter hairline

        // Text
        'text-primary': '#161513',   // Ink
        'text-secondary': '#3B3833', // Soft ink
        'text-muted': '#6B675F',     // Muted ink

        // Semantic (tuned for light backgrounds — AA on white/paper)
        success: '#0B7A45',
        'success-tint': '#E6F4EC',
        warning: '#B45309',
        'warning-tint': '#FDF3E2',
        danger: '#C8322B',
        'danger-tint': '#FDECEA',
        info: '#1A5FC4',
        'info-tint': '#EAF1FC',

        // Named tokens for direct use
        ink: '#161513',
        paper: '#F7F5F0',
        cobalt: '#2743F0',
        tangerine: '#FF5A2B',
        // Legacy aliases kept mapped onto the new palette so no reference breaks.
        prussian: '#161513',
        alabaster: '#E4DFD5',
        orange: '#FF5A2B',
      },
      fontFamily: {
        display: ['"Bricolage Grotesque"', 'Inter', 'system-ui', 'sans-serif'],
        body: ['Inter', 'system-ui', 'sans-serif'],
        mono: ['"JetBrains Mono"', 'ui-monospace', 'monospace'],
      },
      borderRadius: {
        xs: '6px',
        card: '16px',
        input: '12px',
        btn: '12px',
        pill: '999px',
      },
      maxWidth: {
        feed: '720px',
      },
      // Extra opacity steps used by tint/border opacity modifiers (e.g. bg-primary/15).
      opacity: {
        4: '0.04',
        6: '0.06',
        8: '0.08',
        12: '0.12',
        14: '0.14',
        15: '0.15',
        16: '0.16',
        18: '0.18',
        22: '0.22',
        24: '0.24',
        28: '0.28',
        32: '0.32',
        35: '0.35',
        45: '0.45',
        55: '0.55',
        65: '0.65',
        85: '0.85',
      },
      spacing: {
        sidebar: '264px',
        rightpanel: '320px',
      },
      backgroundImage: {
        'brand-gradient': 'linear-gradient(135deg, #2743F0 0%, #FF5A2B 100%)',
        'brand-gradient-r': 'linear-gradient(135deg, #FF5A2B 0%, #2743F0 100%)',
        'orange-gradient': 'linear-gradient(120deg, #FF5A2B, #FF7A52)',
        'hero-glow': 'radial-gradient(ellipse at 50% 0%, rgba(39,67,240,0.10) 0%, transparent 70%)',
        'prussian-gradient': 'linear-gradient(135deg, #F7F5F0, #EFEBE3)',
        'card-shine': 'linear-gradient(135deg, rgba(39,67,240,0.05) 0%, transparent 50%)',
      },
      boxShadow: {
        // Restrained paper shadows
        card: '0 1px 2px rgba(22,21,19,0.04), 0 1px 1px rgba(22,21,19,0.02)',
        'card-hover': '0 14px 34px -14px rgba(22,21,19,0.18)',
        lift: '0 20px 50px -20px rgba(22,21,19,0.22)',
        nav: '0 1px 0 rgba(22,21,19,0.06)',
        // Legacy names mapped to gentle cobalt shadows (no neon)
        glow: '0 12px 28px -12px rgba(39,67,240,0.45)',
        'glow-sm': '0 6px 16px -8px rgba(39,67,240,0.35)',
        'glow-lg': '0 18px 40px -14px rgba(39,67,240,0.5)',
      },
      keyframes: {
        shimmer: {
          '0%': { backgroundPosition: '-468px 0' },
          '100%': { backgroundPosition: '468px 0' },
        },
        'float-up': {
          '0%': { transform: 'translateY(0) scale(1)', opacity: '1' },
          '100%': { transform: 'translateY(-48px) scale(0.4)', opacity: '0' },
        },
        'bounce-dot': {
          '0%, 80%, 100%': { transform: 'scale(0.6)', opacity: '0.4' },
          '40%': { transform: 'scale(1)', opacity: '1' },
        },
        blink: {
          '0%, 100%': { opacity: '1' },
          '50%': { opacity: '0' },
        },
        'pulse-ring': {
          '0%': { transform: 'scale(0.8)', opacity: '0.8' },
          '100%': { transform: 'scale(1.4)', opacity: '0' },
        },
        'gradient-shift': {
          '0%, 100%': { backgroundPosition: '0% 50%' },
          '50%': { backgroundPosition: '100% 50%' },
        },
        'slide-up': {
          '0%': { transform: 'translateY(12px)', opacity: '0' },
          '100%': { transform: 'translateY(0)', opacity: '1' },
        },
        'scale-in': {
          '0%': { transform: 'scale(0.92)', opacity: '0' },
          '100%': { transform: 'scale(1)', opacity: '1' },
        },
        'spin-slow': {
          '0%': { transform: 'rotate(0deg)' },
          '100%': { transform: 'rotate(360deg)' },
        },
        'heart-pop': {
          '0%': { transform: 'scale(1)' },
          '50%': { transform: 'scale(1.4)' },
          '100%': { transform: 'scale(1)' },
        },
        'count-up': {
          '0%': { opacity: '0', transform: 'translateY(8px)' },
          '100%': { opacity: '1', transform: 'translateY(0)' },
        },
        particle: {
          '0%': { transform: 'translateY(0) translateX(0) scale(1)', opacity: '1' },
          '100%': { transform: 'translateY(-60px) translateX(var(--tx, 20px)) scale(0)', opacity: '1' },
        },
        'confetti-fall': {
          '0%': { transform: 'translateY(-20px) rotate(0deg)', opacity: '1' },
          '100%': { transform: 'translateY(100vh) rotate(720deg)', opacity: '0' },
        },
        'onboard-enter': {
          '0%': { transform: 'scale(0.9) translateY(20px)', opacity: '0' },
          '100%': { transform: 'scale(1) translateY(0)', opacity: '1' },
        },
        'nav-indicator': {
          '0%': { width: '0%', opacity: '0' },
          '100%': { width: '100%', opacity: '1' },
        },
      },
      animation: {
        shimmer: 'shimmer 1.4s linear infinite',
        'float-up': 'float-up 0.6s ease-out forwards',
        'bounce-dot': 'bounce-dot 1.4s ease-in-out infinite',
        blink: 'blink 1s step-end infinite',
        'pulse-ring': 'pulse-ring 1.2s ease-out infinite',
        'gradient-shift': 'gradient-shift 8s ease infinite',
        'slide-up': 'slide-up 0.4s ease-out',
        'scale-in': 'scale-in 0.3s ease-out',
        'spin-slow': 'spin-slow 8s linear infinite',
        'heart-pop': 'heart-pop 0.3s ease-out',
        'count-up': 'count-up 0.4s ease-out',
        particle: 'particle 0.6s ease-out forwards',
        'confetti-fall': 'confetti-fall 2s ease-in forwards',
        'onboard-enter': 'onboard-enter 0.5s cubic-bezier(0.34, 1.56, 0.64, 1)',
        'nav-indicator': 'nav-indicator 0.2s ease-out',
      },
    },
  },
  plugins: [],
}
