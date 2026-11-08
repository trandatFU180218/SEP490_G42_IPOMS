import { BrandLogo } from '@/components/common/BrandLogo'
import { useEffect, useState, type PointerEvent } from 'react'
import { Button, Modal } from '@heroui/react'
import { X } from 'lucide-react'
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
  const { user } = useAuth()
  return <WorkspaceFrame key={`${IS_MOCK_MODE ? 'mock' : 'api'}.${user?.id}`} variant={variant} />
}

function WorkspaceFrame({ variant }: { variant: 'office' | 'station' | 'account' }) {
  const { t } = useTranslation(); const { user } = useAuth(); const desktop = useIsDesktop()
  const internal = hasInternalSidebar(user?.roles)
  const pinStorageKey = `ipoms.sidebar.pinned.${IS_MOCK_MODE ? 'mock' : 'api'}.${user?.id}`
  const [collapsed, setCollapsed] = useState(() => {
    try { return sessionStorage.getItem(pinStorageKey) !== 'true' } catch { return true }
  })
  useEffect(() => {
    if (!internal) return
    try { sessionStorage.setItem(pinStorageKey, String(!collapsed)) } catch { /* Pinning still works without browser storage. */ }
  }, [collapsed, internal, pinStorageKey])
  const [hoverExpanded, setHoverExpanded] = useState(false)
  const displayCollapsed = collapsed && !hoverExpanded
  const [mobileOpen, setMobileOpen] = useState(false)
  const [logoutOpen, setLogoutOpen] = useState(false)
  function closeNavigation() { setMobileOpen(false); setHoverExpanded(false) }
  function requestLogout() { closeNavigation(); setLogoutOpen(true) }
  useEffect(() => {
    if (!desktop || !internal) return
    const outside = (event: globalThis.PointerEvent) => {
      if (event.target instanceof Element && !event.target.closest('[data-sidebar-shell]')) closeNavigation()
    }
    const escape = (event: globalThis.KeyboardEvent) => { if (event.key === 'Escape') closeNavigation() }
    document.addEventListener('pointerdown', outside)
    document.addEventListener('keydown', escape)
    return () => { document.removeEventListener('pointerdown', outside); document.removeEventListener('keydown', escape) }
  }, [desktop, internal])
  useEffect(() => { const media = window.matchMedia('(min-width: 1024px)'); const closeOnDesktop = () => { setHoverExpanded(false); setMobileOpen(false) }; media.addEventListener('change', closeOnDesktop); return () => media.removeEventListener('change', closeOnDesktop) }, [])
  function toggle() {
    if (!desktop) { setMobileOpen(value => !value); return }
    const next = !collapsed
    setHoverExpanded(false); setCollapsed(next)
  }
  function previewNavigation(event: PointerEvent<HTMLDivElement>) {
    if (event.pointerType !== 'mouse' || !collapsed) return
    setHoverExpanded(true)
  }
  return <div className={cn('workspace-shell relative isolate flex min-h-svh bg-background', variant === 'station' && 'station-workspace')}>
    {internal && desktop && <div className={cn('sticky top-0 z-40 h-svh shrink-0 overflow-visible transition-[width] duration-[250ms] ease-[cubic-bezier(0.22,1,0.36,1)] motion-reduce:transition-none', collapsed ? 'w-[72px]' : 'w-64')} onPointerEnter={previewNavigation} onPointerLeave={() => setHoverExpanded(false)} data-hover-expanded={hoverExpanded} data-pinned={!collapsed} data-sidebar-shell tabIndex={0} aria-label={t(collapsed ? 'expandSidebar' : 'collapseSidebar')} aria-controls="workspace-sidebar" aria-expanded={!displayCollapsed} onKeyDown={event => { if (event.target === event.currentTarget && (event.key === 'Enter' || event.key === ' ')) { event.preventDefault(); toggle() } }}>
      <div className={cn('workspace-rail absolute inset-y-0 left-0 flex min-w-0 flex-col overflow-hidden text-sidebar-foreground transition-[width] duration-[250ms] ease-[cubic-bezier(0.22,1,0.36,1)] motion-reduce:transition-none', displayCollapsed ? 'w-[72px]' : 'w-64')}>
        <Sidebar collapsed={displayCollapsed} pinned={!collapsed} onTogglePin={toggle} onNavigate={closeNavigation} onLogout={requestLogout} />
      </div>
    </div>}
    <div className="flex min-w-0 flex-1 flex-col">
      {!internal && <AppHeader />}
      {internal && !desktop && <div className="flex h-16 shrink-0 items-center px-4">
        <Button variant="ghost" className="h-12 w-14 min-w-14 p-1" onPress={toggle} aria-label={t('openMenu')} aria-expanded={mobileOpen} aria-controls="mobile-sidebar"><BrandLogo brand="zenoptic" withoutSlogan removeWhite className="w-11" /></Button>
      </div>}
      <main className={cn('min-w-0 flex-1', variant === 'account' ? 'px-5 py-8 sm:px-8 lg:px-10 lg:py-10 2xl:px-12' : variant === 'station' ? 'px-4 py-6 sm:px-6 lg:px-8 lg:py-8' : 'px-4 py-6 sm:px-6 lg:px-8 lg:py-8')}><Outlet /></main>
    </div>
    {internal && !desktop && <Modal.Backdrop isOpen={mobileOpen} onOpenChange={setMobileOpen} isDismissable className="items-stretch justify-start">
      <Modal.Container className="m-0 h-full w-64 max-w-[85vw] flex-none p-0"><Modal.Dialog id="mobile-sidebar" aria-label={t('openMenu')} className="flex h-full flex-col overflow-hidden rounded-none border-0 bg-sidebar p-0 text-sidebar-foreground outline-none">
        <div className="flex shrink-0 justify-end border-b border-sidebar-foreground/15 p-2"><Button variant="ghost" isIconOnly className="text-sidebar-foreground hover:bg-sidebar-accent focus-visible:ring-brand" aria-label={t('closeNavigation')} onPress={() => setMobileOpen(false)}><X size={20} /></Button></div>
        <div className="min-h-0 flex-1"><Sidebar onNavigate={closeNavigation} onLogout={requestLogout} /></div>
      </Modal.Dialog></Modal.Container>
    </Modal.Backdrop>}
    {internal && <LogoutDialog open={logoutOpen} onClose={() => setLogoutOpen(false)} />}
  </div>
}
