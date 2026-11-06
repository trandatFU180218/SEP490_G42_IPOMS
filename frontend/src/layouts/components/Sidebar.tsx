import { useTranslation } from 'react-i18next'
import { NavLink, useLocation } from 'react-router'
import { useAuth } from '@/hooks/useAuth'
import { cn } from '@/utils/cn'
import { getNavigationItems, NAVIGATION_GROUPS } from '../navigation'

export function Sidebar({ collapsed = false, onNavigate }: { collapsed?: boolean; onNavigate?: () => void }) {
  const { t } = useTranslation('navigation'); const { user } = useAuth()
  const { pathname } = useLocation()
  const items = getNavigationItems(user?.roles)
  const roleLabel = user?.roles.map(role => t(`roles.${role}`, { defaultValue: role })).join(' + ') ?? ''
  const areaLabel = t(pathname === '/account' ? 'footer.account' : pathname.startsWith('/station/') || pathname === '/production/packing' ? 'footer.station' : 'footer.office')
  const statusLabel = t('footer.active')
  const labelClass = cn('transition-opacity duration-100 motion-reduce:transition-none motion-reduce:delay-0', collapsed ? 'opacity-0 delay-0' : 'opacity-100 delay-100')
  return <aside id="workspace-sidebar" aria-label={t('sidebar')} data-collapsed={collapsed} className={cn('flex h-full shrink-0 flex-col overflow-hidden bg-sidebar text-sidebar-foreground transition-[width] duration-[280ms] ease-[cubic-bezier(0.22,1,0.36,1)] motion-reduce:transition-none', collapsed ? 'w-[72px]' : 'w-64')}>
    <nav aria-label={t('sidebar')} className="min-h-0 flex-1 overflow-x-hidden overflow-y-auto px-3.5 py-4">
      {NAVIGATION_GROUPS.map(group => {
        const entries = items.filter(item => item.group === group); if (!entries.length) return null
        return <div key={group} className="mb-4 last:mb-0">
          <p aria-hidden={collapsed} className={cn('mb-2 flex h-4 items-center whitespace-nowrap px-3 text-[10px] font-semibold uppercase tracking-wider text-sidebar-muted', labelClass)}>{t(`groups.${group}`)}</p>
          <div className="space-y-1">{entries.map(({ labelKey, path, icon: Icon }) => <NavLink key={path} to={path} end onClick={onNavigate} aria-label={t(labelKey)} title={collapsed ? t(labelKey) : undefined}
            className={({ isActive }) => cn('relative flex h-11 items-center gap-3 overflow-hidden whitespace-nowrap rounded-md px-[13px] text-sm outline-none transition-colors hover:bg-sidebar-accent focus-visible:ring-2 focus-visible:ring-highlight', isActive ? 'bg-sidebar-selected font-semibold text-sidebar-foreground before:absolute before:inset-y-2 before:left-0 before:w-0.5 before:bg-highlight [&>svg]:text-highlight' : 'text-sidebar-muted')}>
              <Icon className="size-[18px] shrink-0" aria-hidden="true" /><span aria-hidden={collapsed} className={cn('shrink-0 leading-5', labelClass)}>{t(labelKey)}</span>
            </NavLink>)}</div>
        </div>
      })}
    </nav>
    <div className="mx-3.5 h-[84px] shrink-0 overflow-hidden py-4" title={collapsed ? `${statusLabel} · ${roleLabel} · ${areaLabel}` : undefined}>
      <div className="border-t border-sidebar-border pt-4">
        <div className="flex h-4 items-center whitespace-nowrap">
          <span className="flex w-11 shrink-0 justify-center" aria-hidden="true"><span className="size-[5px] rounded-full bg-teal ring-1 ring-sidebar-muted/50" /></span>
          <span aria-hidden={collapsed} className={cn('text-[10px] leading-4 text-sidebar-muted', labelClass)}>{statusLabel}</span>
        </div>
        <p aria-hidden={collapsed} className={cn('mt-2 whitespace-nowrap pl-11 text-[9px] leading-4 text-sidebar-muted', labelClass)}>{roleLabel} · {areaLabel}</p>
        {collapsed && <span className="sr-only">{statusLabel} · {roleLabel} · {areaLabel}</span>}
      </div>
    </div>
  </aside>
}
