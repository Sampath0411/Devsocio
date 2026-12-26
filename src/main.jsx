import React from 'react'
import ReactDOM from 'react-dom/client'
import { BrowserRouter } from 'react-router-dom'
import App from './App.jsx'
import './index.css'
import { installErrorCapture } from './lib/errorReporter'

// Capture uncaught errors / promise rejections so the Admin Copilot can see them.
installErrorCapture()

// Keep canonical/OG URLs in sync with the actual deployment origin.
if (typeof document !== 'undefined' && typeof window !== 'undefined') {
  const origin = window.location.origin
  const canonical = document.querySelector('link[rel="canonical"]')
  if (canonical) canonical.setAttribute('href', `${origin}/`)
  document.querySelectorAll('meta[property="og:url"]').forEach((m) => m.setAttribute('content', `${origin}/`))
}

ReactDOM.createRoot(document.getElementById('root')).render(
  <React.StrictMode>
    <BrowserRouter>
      <App />
    </BrowserRouter>
  </React.StrictMode>,
)
