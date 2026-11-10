import { Drawer } from '@heroui/react'
import { useEffect, useRef, useState, type FocusEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { Outlet } from 'react-router'
import { IS_MOCK_MODE } from '@/constants/config'
import { useAuth } from '@/hooks/useAuth'
import { useIsDesktop, useMediaQuery } from '@/hooks/useMediaQuery'
import { DealerNavigation } from './components/DealerNavigation'
import { LogoutDialog } from './components/LogoutDialog'
import { Sidebar } from './components/Sidebar'
import { Topbar } from './components/Topbar'
import { hasInternalSidebar } from './navigation'

/**
 * Office workspace: auto-hide glass sidebar (72px rail on desktop that expands to 248px over the content while hovered or
 * focused, drawer below 1024px) + glass topbar with
 * breadcrumb + solid content area. Dealer / Branch have no sidebar: topbar with brand and the dealer tabs under it.
 */
export function AppShell() {
  const { user } = useAuth()
  return <ShellFrame key={`${IS_MOCK_MODE ? 'mock' : 'api'}.${user?.id}`} />
}

function ShellFrame() {
  const { t } = useTranslation(); const { user } = useAuth(); const desktop = useIsDesktop()
  // Touch screens (no hover) cannot open an auto-hide sidebar: keep it open there.
  const touch = useMediaQuery('(hover: none)')
  const internal = hasInternalSidebar(user?.roles)
  const [expanded, setExpanded] = useState(false)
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

  return <div className="app-shell">
    {internal && desktop && <div className="app-sidebar-slot" data-pinned={touch}>
      <div className="app-sidebar glass" data-collapsed={!(touch || expanded)}
        onMouseEnter={expand} onMouseLeave={collapse} onFocus={expand} onBlur={onBlur}>
        <Sidebar collapsed={!(touch || expanded)} onNavigate={collapseNow} onLogout={() => { collapseNow(); logout() }} />
      </div>
    </div>}
    <div className="app-main">
      <Topbar onOpenMenu={internal && !desktop ? () => setMenuOpen(true) : undefined} showBrand={!internal} />
      {!internal && user?.roles.includes('DEALER') && <div className="dealer-tabs glass px-4 sm:px-6 lg:px-8"><DealerNavigation /></div>}
      <main className="app-content"><div className="app-page"><Outlet /></div></main>
    </div>
    {internal && !desktop && <Drawer.Backdrop isOpen={menuOpen && !desktop} onOpenChange={setMenuOpen} isDismissable>
      <Drawer.Content placement="left" className="w-[var(--sidebar-width)] max-w-[85vw]">
        <Drawer.Dialog id="mobile-sidebar" aria-label={t('openMenu')} className="glass h-full rounded-none border-0 p-0">
          <Sidebar onNavigate={() => setMenuOpen(false)} onLogout={logout} />
        </Drawer.Dialog>
      </Drawer.Content>
    </Drawer.Backdrop>}
    <LogoutDialog open={logoutOpen} onClose={() => setLogoutOpen(false)} />
  </div>
}
