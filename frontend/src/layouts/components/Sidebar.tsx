import { Button } from '@heroui/react'
import { LogOut } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { NavLink } from 'react-router'
import { BrandLogo } from '@/components/common/BrandLogo'
import { UserAvatar } from '@/components/common/UserAvatar'
import { ROUTES } from '@/constants/routes'
import { useAuth } from '@/hooks/useAuth'
import { cn } from '@/utils/cn'
import { getNavigationItems, NAVIGATION_GROUPS } from '../navigation'

/**
 * Glass navigation for internal roles: brand, grouped menu (from roles/<role>/routes.ts), account and sign-out.
 * `collapsed` shows the 72px rail with icons only (labels stay available to assistive tech and as tooltips); AppShell
 * expands it on hover / focus and collapses it again when the pointer leaves or a screen is chosen.
 */
export function Sidebar({ collapsed = false, onNavigate, onLogout }: {
  collapsed?: boolean
  onNavigate?: () => void
  onLogout: () => void
}) {
  const { t } = useTranslation('navigation'); const { user } = useAuth()
  const items = getNavigationItems(user?.roles)
  const name = user?.fullName || user?.username || ''
  return <aside id="workspace-sidebar" aria-label={t('sidebar')} className="flex h-full min-w-0 flex-col">
    <div className="flex h-[var(--topbar-height)] shrink-0 items-center gap-2 px-3">
      <NavLink to={ROUTES.HOME} onClick={onNavigate} aria-label={t('common:home')} className="flex min-w-0 flex-1 items-center gap-2.5 rounded-md px-1 outline-none focus-visible:ring-2 focus-visible:ring-brand">
        <BrandLogo brand="zenoptic" withoutSlogan removeWhite className="w-10 shrink-0" />
        <span className="nav-fade truncate font-heading text-[17px] font-semibold tracking-tight">IPOMS</span>
      </NavLink>
    </div>

    <nav aria-label={t('sidebar')} className="min-h-0 flex-1 overflow-y-auto overflow-x-hidden px-3 pb-3 pt-2">
      {NAVIGATION_GROUPS.map(group => {
        const entries = items.filter(item => item.group === group); if (!entries.length) return null
        return <div key={group} className="mb-4 last:mb-0">
          <p aria-hidden={collapsed} className="nav-group-label nav-fade mb-1 flex items-center">{t(`groups.${group}`)}</p>
          <ul className="grid gap-0.5">{entries.map(({ labelKey, path, icon: Icon }) => <li key={path}>
            <NavLink to={path} end onClick={onNavigate} title={collapsed ? t(labelKey) : undefined} aria-label={collapsed ? t(labelKey) : undefined} className="nav-link">
              <Icon className="size-[18px] shrink-0" aria-hidden="true" />
              <span className="nav-fade truncate">{t(labelKey)}</span>
            </NavLink>
          </li>)}</ul>
        </div>
      })}
    </nav>

    <div className="shrink-0 border-t border-sidebar-border px-3 py-3">
      <NavLink to={ROUTES.ACCOUNT} onClick={onNavigate} title={collapsed ? t('common:manageAccount') : undefined}
        aria-label={`${t('common:manageAccount')} · ${name}`} className="nav-link h-14 gap-3 px-2.5">
        <UserAvatar className="size-8 rounded-full bg-ice" size={17} />
        <span className="nav-fade grid min-w-0 text-start">
          <span className="truncate text-sm font-medium text-foreground">{name}</span>
          <span className="truncate text-xs text-sidebar-muted">{user?.roles.map(role => t(`roles.${role}`, { defaultValue: role })).join(' · ')}</span>
        </span>
      </NavLink>
      <Button variant="ghost" onPress={onLogout} aria-label={t('common:signOut')}
        className={cn('mt-1 h-10 min-h-10 w-full justify-start gap-3 overflow-hidden px-[18px] font-normal text-sidebar-danger hover:bg-sidebar-danger/10')}>
        <LogOut className="size-[18px] shrink-0" aria-hidden="true" /><span className="nav-fade whitespace-nowrap">{t('common:signOut')}</span>
      </Button>
    </div>
  </aside>
}
