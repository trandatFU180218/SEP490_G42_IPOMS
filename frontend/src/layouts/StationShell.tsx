import { Button } from '@heroui/react'
import { LogOut } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { NavLink, Outlet, useLocation } from 'react-router'
import { BrandLogo } from '@/components/common/BrandLogo'
import { LanguageSwitcher } from '@/components/common/LanguageSwitcher'
import { UserAvatar } from '@/components/common/UserAvatar'
import { ROUTES } from '@/constants/routes'
import { IS_MOCK_MODE } from '@/constants/config'
import { useAuth } from '@/hooks/useAuth'
import { StationIdleGuard } from '@/domains/production/components/StationIdleGuard'
import { LogoutDialog } from './components/LogoutDialog'
import { findScreenTrail, getNavigationItems } from './navigation'

/**
 * Shop-floor station (shared tablet / PC at a stage): no sidebar. A glass bar shows the station, the signed-in worker,
 * the other station screens of the role, language and sign-out; content gets the full width and larger targets.
 * The idle sign-out (StationIdleGuard) runs here for every station screen; a screen registers its own clean-up with
 * useStationTimeout.
 */
export function StationShell() {
  const { user } = useAuth()
  return <StationFrame key={`${IS_MOCK_MODE ? 'mock' : 'api'}.${user?.id}`} />
}

function StationFrame() {
  const { t } = useTranslation('navigation'); const { user } = useAuth(); const { pathname } = useLocation()
  const [logoutOpen, setLogoutOpen] = useState(false)
  const trail = findScreenTrail(pathname, user?.roles)
  const screens = getNavigationItems(user?.roles)
  return <div className="station-shell">
    <header className="station-bar glass">
      <NavLink to={ROUTES.HOME} aria-label={t('common:home')} className="flex shrink-0 items-center gap-2 rounded-md outline-none focus-visible:ring-2 focus-visible:ring-brand">
        <BrandLogo brand="zenoptic" withoutSlogan removeWhite className="w-10" />
      </NavLink>
      <div className="min-w-0">
        <p className="text-xs text-muted-foreground">{t('station')}</p>
        <h1 className="truncate text-base font-semibold sm:text-lg">{trail.parent ? t(trail.parent.labelKey) : 'IPOMS'}</h1>
      </div>
      {screens.length > 1 && <nav aria-label={t('sidebar')} className="ms-2 hidden gap-1 md:flex">
        {screens.map(screen => <NavLink key={screen.path} to={screen.path} end className="nav-link h-11 px-3 text-sm">
          <screen.icon size={17} aria-hidden="true" /><span>{t(screen.labelKey)}</span>
        </NavLink>)}
      </nav>}
      <div className="ms-auto flex items-center gap-3">
        <div className="hidden items-center gap-2 rounded-lg border border-border bg-card px-3 py-1.5 sm:flex">
          <UserAvatar className="size-7 rounded-full bg-ice" size={15} />
          <span className="grid leading-tight">
            <span className="max-w-44 truncate text-sm font-medium">{user?.fullName || user?.username}</span>
            <span className="text-xs text-muted-foreground">{user?.roles.map(role => t(`roles.${role}`, { defaultValue: role })).join(' · ')}</span>
          </span>
        </div>
        <div className="hidden lg:block"><LanguageSwitcher /></div>
        <Button variant="outline" onPress={() => setLogoutOpen(true)} className="text-sidebar-danger">
          <LogOut size={17} aria-hidden="true" /><span className="hidden sm:inline">{t('common:signOut')}</span>
        </Button>
      </div>
    </header>
    {screens.length > 1 && <nav aria-label={t('sidebar')} className="glass flex gap-1 overflow-x-auto border-b border-border px-4 py-1.5 md:hidden">
      {screens.map(screen => <NavLink key={screen.path} to={screen.path} end className="nav-link h-11 shrink-0 px-3 text-sm">
        <screen.icon size={17} aria-hidden="true" /><span>{t(screen.labelKey)}</span>
      </NavLink>)}
    </nav>}
    <main className="station-content"><div className="app-page"><Outlet /></div></main>
    <StationIdleGuard />
    <LogoutDialog open={logoutOpen} onClose={() => setLogoutOpen(false)} />
  </div>
}
