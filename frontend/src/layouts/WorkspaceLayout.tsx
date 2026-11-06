import { useEffect, useState } from 'react'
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
  const [mobileOpen, setMobileOpen] = useState(false)
  const [logoutOpen, setLogoutOpen] = useState(false)
  function requestLogout() { setMobileOpen(false); setLogoutOpen(true) }
  useEffect(() => { const media = window.matchMedia('(min-width: 1024px)'); const closeOnDesktop = () => { if (media.matches) setMobileOpen(false) }; media.addEventListener('change', closeOnDesktop); return () => media.removeEventListener('change', closeOnDesktop) }, [])
  function toggle() {
    if (!desktop) { setMobileOpen(value => !value); return }
    setCollapsed(value => { const next = !value; try { localStorage.setItem(storageKey, String(next)) } catch { /* Optional UI preference. */ } return next })
  }
  return <div className="flex min-h-svh bg-background">
    {internal && desktop && <div className="sticky top-0 flex h-svh shrink-0 flex-col bg-sidebar text-sidebar-foreground">
      <div className="flex h-16 shrink-0 items-center border-r border-b border-sidebar-border px-3.5">
        <Button variant="ghost" isIconOnly className="h-11 min-h-11 w-11 min-w-11 text-sidebar-foreground hover:bg-sidebar-accent focus-visible:ring-highlight" onPress={toggle}
          aria-label={t(collapsed ? 'expandSidebar' : 'collapseSidebar')} aria-expanded={!collapsed} aria-controls="workspace-sidebar"><Menu size={20} aria-hidden="true" /></Button>
      </div>
      <div className="min-h-0 flex-1"><Sidebar collapsed={collapsed} onLogout={requestLogout} /></div>
    </div>}
    <div className="flex min-w-0 flex-1 flex-col">
      <AppHeader onHomeNavigate={() => setMobileOpen(false)}>{internal && !desktop && <Button variant="ghost" isIconOnly className="text-primary hover:bg-ice" onPress={toggle}
        aria-label={t('openMenu')} aria-expanded={mobileOpen} aria-controls="mobile-sidebar"><Menu size={20} aria-hidden="true" /></Button>}</AppHeader>
      <main className={cn('min-w-0 flex-1', variant === 'account' ? 'px-5 py-8 sm:px-8 lg:px-10 lg:py-10 2xl:px-12' : variant === 'station' ? 'p-4 text-base sm:p-6' : 'px-4 py-6 sm:px-6 lg:px-8 lg:py-8')}><Outlet /></main>
    </div>
    {internal && !desktop && <Modal.Backdrop isOpen={mobileOpen} onOpenChange={setMobileOpen} isDismissable className="items-stretch justify-start">
      <Modal.Container className="m-0 h-full w-64 max-w-[85vw] flex-none p-0"><Modal.Dialog id="mobile-sidebar" aria-label={t('openMenu')} className="flex h-full flex-col overflow-hidden rounded-none border-0 bg-sidebar p-0 text-sidebar-foreground outline-none">
        <div className="flex shrink-0 justify-end border-b border-sidebar-foreground/15 p-2"><Button variant="ghost" isIconOnly className="text-sidebar-foreground hover:bg-sidebar-accent focus-visible:ring-highlight" aria-label={t('closeNavigation')} onPress={() => setMobileOpen(false)}><X size={20} /></Button></div>
        <div className="min-h-0 flex-1"><Sidebar onNavigate={() => setMobileOpen(false)} onLogout={requestLogout} /></div>
      </Modal.Dialog></Modal.Container>
    </Modal.Backdrop>}
    {internal && <LogoutDialog open={logoutOpen} onClose={() => setLogoutOpen(false)} />}
  </div>
}
