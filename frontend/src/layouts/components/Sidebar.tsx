import { UserAvatar } from '@/components/common/UserAvatar'
import { BrandLogo } from '@/components/common/BrandLogo'
import { Button } from '@heroui/react'
import { LogOut, Menu, Settings } from 'lucide-react'
import { ROUTES } from '@/constants/routes'
import { useTranslation } from 'react-i18next'
import { NavLink } from 'react-router'
import { useAuth } from '@/hooks/useAuth'
import { cn } from '@/utils/cn'
import { getNavigationItems, NAVIGATION_GROUPS } from '../navigation'

export function Sidebar({ collapsed = false, pinned = false, onTogglePin, onNavigate, onLogout }: { collapsed?: boolean; pinned?: boolean; onTogglePin?: () => void; onNavigate?: () => void; onLogout: () => void }) {
  const { t } = useTranslation('navigation'); const { user } = useAuth()
  const items = getNavigationItems(user?.roles)
  const labelClass = cn('transition-opacity duration-100 motion-reduce:transition-none motion-reduce:delay-0', collapsed ? 'opacity-0 delay-0' : 'opacity-100 delay-100')
  return <aside id="workspace-sidebar" aria-label={t('sidebar')} data-collapsed={collapsed} className={cn('flex h-full shrink-0 flex-col overflow-hidden bg-transparent text-sidebar-foreground transition-[width] duration-[250ms] ease-[cubic-bezier(0.22,1,0.36,1)] motion-reduce:transition-none', collapsed ? 'w-[72px]' : 'w-64')}>
    <div className="mx-3.5 flex h-20 shrink-0 items-center overflow-hidden border-b border-sidebar-border">
      <NavLink to={ROUTES.HOME} onClick={onNavigate} aria-label={t('common:home')} className="flex h-14 min-w-0 flex-1 items-center gap-3 rounded-md outline-none focus-visible:ring-2 focus-visible:ring-brand">
        <span className="flex h-11 w-11 shrink-0 items-center justify-center rounded-md bg-sidebar-logo"><BrandLogo brand="zenoptic" withoutSlogan removeWhite className="w-11" /></span>
        <span aria-hidden={collapsed} className={cn('shrink-0 text-lg font-heading font-semibold tracking-tight text-sidebar-foreground', labelClass)}>IPOMS</span>
      </NavLink>
      {onTogglePin && !collapsed && <Button variant="ghost" isIconOnly className={cn('size-11 min-w-11 shrink-0', pinned ? 'bg-sidebar-selected text-sidebar-selected-foreground' : 'text-sidebar-muted')}
        aria-label={t(pinned ? 'common:unpinSidebar' : 'common:pinSidebar')}
        aria-pressed={pinned} aria-controls="workspace-sidebar" onPress={onTogglePin}><Menu size={18} aria-hidden="true" /></Button>}
    </div>
    <nav aria-label={t('sidebar')} className="min-h-0 flex-1 overflow-x-hidden overflow-y-auto px-3.5 py-3">
      {NAVIGATION_GROUPS.map(group => {
        const entries = items.filter(item => item.group === group); if (!entries.length) return null
        return <div key={group} className="mb-3 last:mb-0">
          <p aria-hidden={collapsed} className={cn('mb-1 flex h-4 items-center whitespace-nowrap px-3 text-[11px] font-normal uppercase tracking-[0.08em] text-sidebar-muted', labelClass)}>{t(`groups.${group}`)}</p>
          <div className="space-y-1">{entries.map(({ labelKey, path, icon: Icon }) => <NavLink key={path} to={path} end onClick={onNavigate} aria-label={t(labelKey)} title={collapsed ? t(labelKey) : undefined}
            className={({ isActive }) => cn('sidebar-menu-link relative flex h-11 items-center gap-3 overflow-hidden whitespace-nowrap rounded-md px-[13px] text-sm font-normal outline-none transition-colors hover:bg-sidebar-accent focus-visible:ring-2 focus-visible:ring-brand', isActive ? 'bg-sidebar-selected hover:bg-sidebar-selected font-semibold text-sidebar-selected-foreground [&>svg]:text-sidebar-selected-foreground' : 'text-sidebar-muted')}>
              <Icon className="size-[18px] shrink-0" aria-hidden="true" /><span aria-hidden={collapsed} className={cn('sidebar-menu-label shrink-0 leading-5', labelClass)}>{t(labelKey)}</span>
            </NavLink>)}</div>
        </div>
      })}
    </nav>
    <nav aria-label={t('common:accountMenu')} className="mx-3.5 shrink-0 space-y-1 overflow-hidden border-t border-sidebar-border py-3">
      <NavLink to={ROUTES.ACCOUNT} onClick={onNavigate} aria-label={`${t('common:manageAccount')} · ${user?.fullName || user?.username || ''}`} title={collapsed ? t('common:manageAccount') : undefined}
        className={({ isActive }) => cn('sidebar-profile relative flex h-16 items-center gap-3 overflow-hidden whitespace-nowrap rounded-md px-1.5 text-sm outline-none transition-colors hover:bg-sidebar-accent focus-visible:ring-2 focus-visible:ring-brand', isActive ? 'bg-sidebar-selected hover:bg-sidebar-selected text-sidebar-selected-foreground' : 'text-sidebar-foreground')}>
        {({ isActive }) => <>
          <UserAvatar className={cn("size-8", isActive ? "text-sidebar-selected-foreground" : "text-sidebar-avatar")} />
          <span aria-hidden={collapsed} className={cn('w-[142px] shrink-0', labelClass)}><span className={cn('block truncate leading-5', isActive ? 'font-semibold' : 'font-[350]')}>{user?.fullName || user?.username}</span><span className={cn("mt-1 block truncate text-xs font-[350]", isActive ? "text-sidebar-selected-foreground" : "text-sidebar-muted")}>{user?.roles.map(role => t(`roles.${role}`, { defaultValue: role })).join(' · ')}</span></span>
          <Settings size={15} aria-hidden="true" className={cn('shrink-0', isActive ? 'text-sidebar-selected-foreground' : 'text-sidebar-muted', labelClass)} />
        </>}
      </NavLink>
      <div title={collapsed ? t('common:signOut') : undefined}><Button variant="ghost" aria-label={t('common:signOut')} onPress={onLogout}
        className="h-11 min-h-11 w-full justify-start gap-3 font-[350] overflow-hidden whitespace-nowrap px-[13px] text-sidebar-danger hover:bg-sidebar-danger/10 focus-visible:ring-brand">
        <LogOut className="mx-0 size-[18px] shrink-0" aria-hidden="true" /><span aria-hidden={collapsed} className={cn('shrink-0 font-[350] leading-5', labelClass)}>{t('common:signOut')}</span>
      </Button></div>
    </nav>
  </aside>
}
