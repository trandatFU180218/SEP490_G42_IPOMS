import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { App } from '@/app/App'
import { listenForStaleModules } from '@/app/staleModule'
import '@fontsource-variable/inter'
import '@fontsource-variable/plus-jakarta-sans'
import '@fontsource-variable/manrope'
import '@/styles/globals.css'
import '@/styles/station.css'
import '@/styles/reference.css'
import '@/styles/ui-trial.css'

// Retire the former optional colour preference; CSS now owns the single Enterprise theme.
try { localStorage.removeItem('ipoms.ui.palette') } catch { /* Storage is optional. */ }

listenForStaleModules()

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App />
  </StrictMode>,
)
