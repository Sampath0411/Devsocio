// DevSocio Logo — cobalt tile with a code-bracket glyph + "DevSocio" wordmark.
// Usage:
//   <DevSocioLogo />                   — full logo (icon + text), ink wordmark
//   <DevSocioLogo iconOnly />          — tile icon only
//   <DevSocioLogo size="sm|md|lg|xl" />
//   <DevSocioLogo dark />              — paper wordmark for dark/colored backgrounds

export default function DevSocioLogo({ iconOnly = false, size = 'md', dark = false, className = '' }) {
  const sizes = {
    sm: { icon: 28, text: 17, gap: 7 },
    md: { icon: 32, text: 20, gap: 8 },
    lg: { icon: 42, text: 26, gap: 10 },
    xl: { icon: 56, text: 36, gap: 12 },
  }
  const s = sizes[size] || sizes.md
  const textColor = dark ? '#F7F5F0' : '#161513'
  const socioColor = dark ? '#FF8A66' : '#2743F0'

  return (
    <div
      className={`flex items-center ${className}`}
      style={{ gap: s.gap }}
      role="img"
      aria-label="DevSocio"
    >
      {/* Tile mark */}
      <svg
        width={s.icon}
        height={s.icon}
        viewBox="0 0 40 40"
        fill="none"
        xmlns="http://www.w3.org/2000/svg"
        style={{ flexShrink: 0 }}
        aria-hidden="true"
      >
        <rect width="40" height="40" rx="11" fill="#2743F0" />
        {/* subtle warm corner accent */}
        <circle cx="33" cy="7" r="9" fill="#FF5A2B" opacity="0.9" />
        <circle cx="33" cy="7" r="4" fill="#2743F0" opacity="0.55" />
        {/* code brackets */}
        <path
          d="M15.2 12.8 9 20l6.2 7.2"
          stroke="#F7F5F0"
          strokeWidth="2.8"
          strokeLinecap="round"
          strokeLinejoin="round"
        />
        <path
          d="M24.8 12.8 31 20l-6.2 7.2"
          stroke="#F7F5F0"
          strokeWidth="2.8"
          strokeLinecap="round"
          strokeLinejoin="round"
        />
        {/* slash */}
        <path
          d="M21.6 13.5 18.4 26.5"
          stroke="#F7F5F0"
          strokeWidth="2.2"
          strokeLinecap="round"
          opacity="0.65"
        />
      </svg>

      {/* Wordmark */}
      {!iconOnly && (
        <span
          style={{
            fontSize: s.text,
            fontFamily: '"Bricolage Grotesque", Inter, sans-serif',
            fontWeight: 800,
            letterSpacing: '-0.035em',
            lineHeight: 1,
            color: textColor,
          }}
        >
          Dev<span style={{ color: socioColor }}>Socio</span>
        </span>
      )}
    </div>
  )
}
