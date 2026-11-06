import { useEffect, useState, type MouseEvent, type PointerEvent } from 'react'
import { Button, Modal } from '@heroui/react'
import { Menu, X } from 'lucide-react'
import { Outlet } from 'react-router'
import { useTranslation } from 'react-i18next'
import { useAuth } from '@/hooks/useAuth'
import { useIsDesktop } from '@/hooks/useMediaQuery'
import { IS_MOCK_MODE } from '@/constants/config'
import { cn } from '@/utils/cn'
import { hasInternalSidebar } from './navigation'
import { AppHeader } from './components/AppHeader'
import { Sidebar } from './components/Sidebar'
import { LogoutDialog } from './components/LogoutDialog'

export function WorkspaceLayout({ variant = 'office' }: { variant?: 'office' | 'station' | 'account' }) {
  const { t } = useTranslation(); const { user } = useAuth(); const desktop = useIsDesktop()
  const internal = hasInternalSidebar(user?.roles)
  const storageKey = `${IS_MOCK_MODE ? 'ipoms.mock' : 'ipoms'}.sidebarCollapsed.${user?.id}`
  const [collapsed, setCollapsed] = useState(() => { try { return localStorage.getItem(storageKey) === 'true' } catch { return false } })
  const [hoverExpanded, setHoverExpanded] = useState(false)
  const displayCollapsed = collapsed && !hoverExpanded
  const [mobileOpen, setMobileOpen] = useState(false)
  const [logoutOpen, setLogoutOpen] = useState(false)
  function requestLogout() { setMobileOpen(false); setLogoutOpen(true) }
  useEffect(() => { const media = window.matchMedia('(min-width: 1024px)'); const closeOnDesktop = () => { setHoverExpanded(false); if (media.matches) setMobileOpen(false) }; media.addEventListener('change', closeOnDesktop); return () => media.removeEventListener('change', closeOnDesktop) }, [])
  function toggle() {
    if (!desktop) { setMobileOpen(value => !value); return }
    const next = !collapsed
    setHoverExpanded(false); setCollapsed(next)
    try { localStorage.setItem(storageKey, String(next)) } catch { /* Optional UI preference. */ }
  }
  function toggleBlankArea(event: MouseEvent<HTMLDivElement>) {
    const target = event.target
    if (!(target instanceof Element) || target.closest('a, button, input, select, textarea, label, [role="button"], [role="menuitem"]')) return
    if (window.getSelection()?.toString().trim()) return
    toggle()
  }
  function previewNavigation(event: PointerEvent<HTMLDivElement>) {
    if (event.pointerType !== 'mouse' || !collapsed) return
    setHoverExpanded(true)
  }
  return <div className={cn('workspace-shell relative isolate flex min-h-svh bg-background', variant === 'station' && 'station-workspace')}>
    {internal && desktop && <div className="sticky top-0 z-40 h-svh w-[72px] shrink-0 overflow-visible" onClick={toggleBlankArea} onPointerEnter={previewNavigation} onPointerLeave={() => setHoverExpanded(false)} data-hover-expanded={hoverExpanded} data-sidebar-shell>
      <div className="workspace-sidebar-toggle relative z-10 flex h-16 w-[72px] items-center border-b border-sidebar-border px-3.5 text-sidebar-foreground">
        <Button variant="ghost" isIconOnly className="h-11 min-h-11 w-11 min-w-11 text-sidebar-foreground hover:bg-sidebar-accent focus-visible:ring-highlight" onPress={toggle}
          aria-label={t(collapsed ? 'expandSidebar' : 'collapseSidebar')} aria-expanded={!displayCollapsed} aria-controls="workspace-sidebar"><Menu size={20} aria-hidden="true" /></Button>
      </div>
      <div className={cn('workspace-rail absolute bottom-0 left-0 top-16 flex min-w-0 flex-col overflow-hidden text-sidebar-foreground transition-[width] duration-[250ms] ease-[cubic-bezier(0.22,1,0.36,1)] motion-reduce:transition-none', displayCollapsed ? 'w-[72px]' : 'w-64')}>
        <Sidebar collapsed={displayCollapsed} onLogout={requestLogout} />
      </div>
    </div>}
    <div className="flex min-w-0 flex-1 flex-col">
      <AppHeader onHomeNavigate={() => setMobileOpen(false)}>{internal && !desktop && <Button variant="ghost" isIconOnly className="text-primary hover:bg-ice" onPress={toggle}
        aria-label={t('openMenu')} aria-expanded={mobileOpen} aria-controls="mobile-sidebar"><Menu size={20} aria-hidden="true" /></Button>}</AppHeader>
      <main className={cn('min-w-0 flex-1', variant === 'account' ? 'px-5 py-8 sm:px-8 lg:px-10 lg:py-10 2xl:px-12' : variant === 'station' ? 'p-4 text-base sm:p-6' : 'px-4 py-6 sm:px-6 lg:px-8 lg:py-8')}><Outlet /></main>
    </div>
    {internal && !desktop && <Modal.Backdrop isOpen={mobileOpen} onOpenChange={setMobileOpen} isDismissable className="items-stretch justify-start">
      <Modal.Container className="m-0 h-full w-64 max-w-[85vw] flex-none p-0"><Modal.Dialog id="mobile-sidebar" aria-label={t('openMenu')} className="flex h-full flex-col overflow-hidden rounded-none border-0 bg-sidebar p-0 text-sidebar-foreground outline-none">
        <div className="flex shrink-0 justify-end border-b border-sidebar-foreground/15 p-2"><Button variant="ghost" isIconOnly className="text-sidebar-foreground hover:bg-sidebar-accent focus-visible:ring-brand" aria-label={t('closeNavigation')} onPress={() => setMobileOpen(false)}><X size={20} /></Button></div>
        <div className="min-h-0 flex-1"><Sidebar onNavigate={() => setMobileOpen(false)} onLogout={requestLogout} /></div>
      </Modal.Dialog></Modal.Container>
    </Modal.Backdrop>}
    {internal && <LogoutDialog open={logoutOpen} onClose={() => setLogoutOpen(false)} />}
  </div>
}
