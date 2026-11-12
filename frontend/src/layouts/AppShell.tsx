import { Button, Drawer } from '@heroui/react'
import { Menu } from 'lucide-react'
import { useEffect, useRef, useState, type FocusEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { motion } from 'motion/react'
import { Outlet, useLocation } from 'react-router'
import { IS_MOCK_MODE, STORAGE_KEYS } from '@/constants/config'
import { useAuth } from '@/hooks/useAuth'
import { useIsDesktop, useMediaQuery } from '@/hooks/useMediaQuery'
import { StationIdleGuard } from '@/domains/production/components/StationIdleGuard'
import { DealerHeader } from './components/DealerHeader'
import { LogoutDialog } from './components/LogoutDialog'
import { NotificationButton } from './components/NotificationButton'
import { Sidebar } from './components/Sidebar'
import { UserMenu } from './components/UserMenu'
import { hasInternalSidebar } from './navigation'

/**
 * Workspace frame.
 * - Internal roles: sidebar only, no top bar (account + sign-out at its bottom); notifications + account avatar also
 *   float in the top-right corner of the content (mirroring the back button on the left). On desktop the sidebar is a 72px rail that expands to 248px over the
 *   content while hovered or focused (kept open on touch screens); the pin button keeps it open and narrows the content
 *   beside it (remembered per device). Below 1024px a floating button opens it as a drawer.
 * - Dealer / Branch: no sidebar; one header row with brand, centered navigation, notifications and account.
 * - `station`: the shop-floor screens (Worker / QC) in the same frame, with larger targets and the idle sign-out.
 */
export function AppShell({ station = false }: { station?: boolean }) {
  const { user } = useAuth()
  return <ShellFrame key={`${IS_MOCK_MODE ? 'mock' : 'api'}.${user?.id}`} station={station} />
}

// Per-device UI preference; storage may be unavailable (private mode), then the sidebar simply starts unpinned.
function readPinned(): boolean {
  try { return localStorage.getItem(STORAGE_KEYS.SIDEBAR_PINNED) === '1' } catch { return false }
}
function writePinned(value: boolean) {
  try { localStorage.setItem(STORAGE_KEYS.SIDEBAR_PINNED, value ? '1' : '0') } catch { /* Storage is optional. */ }
}

function ShellFrame({ station }: { station: boolean }) {
  const { t } = useTranslation(); const { user } = useAuth(); const desktop = useIsDesktop()
  // Touch screens (no hover) cannot open an auto-hide sidebar: keep it open there.
  const touch = useMediaQuery('(hover: none)')
  const internal = hasInternalSidebar(user?.roles)
  const [expanded, setExpanded] = useState(false)
  // Pinned: the sidebar stays open at 248px and the content narrows next to it instead of being covered.
  const [pinned, setPinned] = useState(readPinned)
  const togglePin = () => setPinned(current => { writePinned(!current); return !current })
  const open = touch || pinned || expanded
  const hideTimer = useRef<number | undefined>(undefined)
  const [menuOpen, setMenuOpen] = useState(false)
  const [logoutOpen, setLogoutOpen] = useState(false)
  useEffect(() => () => window.clearTimeout(hideTimer.current), [])
  const expand = () => { window.clearTimeout(hideTimer.current); setExpanded(true) }
  // Small delay so crossing the edge by accident does not make the sidebar flicker.
  const collapse = () => { window.clearTimeout(hideTimer.current); hideTimer.current = window.setTimeout(() => setExpanded(false), 180) }
  const collapseNow = () => { window.clearTimeout(hideTimer.current); setExpanded(false) }
  const onBlur = (event: FocusEvent<HTMLDivElement>) => { if (!event.currentTarget.contains(event.relatedTarget)) collapse() }
  const logout = () => { setMenuOpen(false); setLogoutOpen(true) }
  const mobileTrigger = internal && !desktop

  return <div className="app-shell">
    {internal && desktop && <div className="app-sidebar-slot" data-pinned={touch || pinned}>
      <div className="app-sidebar" data-collapsed={!open} data-pinned={touch || pinned}
        onMouseEnter={expand} onMouseLeave={collapse} onFocus={expand} onBlur={onBlur}>
        <Sidebar collapsed={!open} onNavigate={collapseNow} onLogout={() => { collapseNow(); logout() }}
          pinned={pinned} onTogglePin={touch ? undefined : togglePin} />
      </div>
    </div>}
    {mobileTrigger && <Button variant="secondary" isIconOnly className="sidebar-trigger" onPress={() => setMenuOpen(true)}
      aria-label={t('openMenu')} aria-controls="mobile-sidebar"><Menu size={20} aria-hidden="true" /></Button>}

    <div className="app-main">
      {!internal && <DealerHeader />}
      <main className={station ? 'app-content station-content' : 'app-content'} data-has-trigger={mobileTrigger || undefined}>
        {internal && <div className="app-corner"><NotificationButton /><UserMenu compact /></div>}
        <PageTransition />
      </main>
    </div>

    {mobileTrigger && <Drawer.Backdrop isOpen={menuOpen} onOpenChange={setMenuOpen} isDismissable>
      <Drawer.Content placement="left" className="w-[var(--sidebar-width)] max-w-[85vw]">
        <Drawer.Dialog id="mobile-sidebar" aria-label={t('openMenu')} className="h-full rounded-none border-0 bg-sidebar p-0">
          <Sidebar onNavigate={() => setMenuOpen(false)} onLogout={logout} />
        </Drawer.Dialog>
      </Drawer.Content>
    </Drawer.Backdrop>}
    {station && <StationIdleGuard />}
    <LogoutDialog open={logoutOpen} onClose={() => setLogoutOpen(false)} />
  </div>
}

/** The routed page fades up a few pixels on every URL change (motion; still under reduced motion via MotionConfig). */
function PageTransition() {
  const { pathname } = useLocation()
  return <motion.div key={pathname} className="app-page" initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }}
    transition={{ duration: 0.32, ease: [0.16, 1, 0.3, 1] }}><Outlet /></motion.div>
}
