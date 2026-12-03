import { LogOut, PanelLeftClose, PanelLeftOpen } from 'lucide-react'
import { motion } from 'motion/react'
import { useId } from 'react'
import { useTranslation } from 'react-i18next'
import { NavLink } from 'react-router'
import { BrandLogo } from '@/components/common/BrandLogo'
import { UserAvatar } from '@/components/common/UserAvatar'
import { ROUTES } from '@/constants/routes'
import { useAuth } from '@/hooks/useAuth'
import { getNavigationItems, NAVIGATION_GROUPS } from '../navigation'

/**
 * Navigation for internal roles: brand, grouped menu (from roles/<role>/routes.ts), account and
 * sign-out at the bottom (the same two actions are also in the avatar menu in the top-right corner, see AppShell).
 * `collapsed` shows the 72px rail with icons only (labels stay available to assistive tech and as tooltips); AppShell
 * expands it on hover / focus and collapses it again when the pointer leaves or a screen is chosen. `onTogglePin` adds the
 * pin button at the right of the brand: pinned keeps the sidebar open and the content narrows beside it.
 */
export function Sidebar({ collapsed = false, onNavigate, onLogout, pinned = false, onTogglePin }: {
  collapsed?: boolean
  onNavigate?: () => void
  onLogout: () => void
  pinned?: boolean
  /** Desktop only; omitted in the phone drawer and on touch screens, where the sidebar is always open. */
  onTogglePin?: () => void
}) {
  const { t } = useTranslation('navigation'); const { user } = useAuth()
  // One layout id per sidebar instance, so the desktop rail and the phone drawer never animate into each other.
  const layoutId = useId()
  const items = getNavigationItems(user?.roles)
  const name = user?.fullName || user?.username || ''
  return <aside id="workspace-sidebar" aria-label={t('sidebar')} className="flex h-full min-w-0 flex-col">
    <div className="relative flex h-[var(--sidebar-header)] shrink-0 items-center px-3">
      <NavLink to={ROUTES.HOME} onClick={onNavigate} aria-label={t('common:home')} className="flex min-w-0 flex-1 items-center gap-2.5 rounded-md px-1 outline-none focus-visible:ring-2 focus-visible:ring-brand">
        <BrandLogo brand="zenoptic" withoutSlogan removeWhite className="w-10 shrink-0" />
        <span className="nav-fade truncate font-heading text-[17px] font-semibold tracking-tight">IPOMS</span>
      </NavLink>
      {/* Positioned over the header so that, collapsed, it takes no room from the home link. */}
      {onTogglePin && <button type="button" onClick={onTogglePin} className="nav-fade sidebar-pin"
        aria-label={pinned ? t('common:unpinSidebar') : t('common:pinSidebar')} aria-pressed={pinned}
        aria-hidden={collapsed || undefined} tabIndex={collapsed ? -1 : undefined}>
        {pinned ? <PanelLeftClose size={18} aria-hidden="true" /> : <PanelLeftOpen size={18} aria-hidden="true" />}
      </button>}
    </div>

    <nav aria-label={t('sidebar')} className="min-h-0 flex-1 overflow-y-auto overflow-x-hidden px-3 pb-3 pt-2">
      {NAVIGATION_GROUPS.map(group => {
        const entries = items.filter(item => item.group === group); if (!entries.length) return null
        return <div key={group} className="nav-group">
          <span className="nav-rail-divider" aria-hidden="true" />
          <p aria-hidden={collapsed} className="nav-group-label nav-fade mb-1 flex items-center">{t(`groups.${group}`)}</p>
          <ul className="grid grid-cols-[minmax(0,1fr)] gap-0.5">{entries.map(({ labelKey, path, icon: Icon }) => <li key={path}>
            <NavLink to={path} end onClick={onNavigate} title={collapsed ? t(labelKey) : undefined} aria-label={collapsed ? t(labelKey) : undefined} className="nav-link">
              {({ isActive }) => <>
                {/* Background of the current item slides to the next one (motion layoutId), so the eye follows the move. */}
                {isActive && <motion.span layoutId={`sidebar-active-${layoutId}`} className="nav-link__active" aria-hidden="true"
                  transition={{ type: 'spring', stiffness: 520, damping: 42 }} />}
                <Icon className="size-[18px] shrink-0" aria-hidden="true" />
                <span className="nav-fade truncate">{t(labelKey)}</span>
              </>}
            </NavLink>
          </li>)}</ul>
        </div>
      })}
    </nav>

    <div className="shrink-0 border-t border-sidebar-border px-3 py-3">
      <NavLink to={ROUTES.ACCOUNT} onClick={onNavigate} title={collapsed ? t('common:manageAccount') : undefined}
        aria-label={`${t('common:manageAccount')} · ${name}`} className="nav-link sidebar-account">
        <UserAvatar className="size-8 rounded-full bg-ice" size={17} />
        <span className="nav-fade grid min-w-0 text-start">
          <span className="truncate text-sm font-medium text-foreground">{name}</span>
          <span className="truncate text-xs text-sidebar-muted">{user?.roles.map(role => t(`roles.${role}`, { defaultValue: role })).join(' · ')}</span>
        </span>
      </NavLink>
      <button type="button" onClick={onLogout} title={collapsed ? t('common:signOut') : undefined} aria-label={t('common:signOut')}
        className="nav-link sidebar-signout mt-1 w-full">
        <LogOut className="size-[18px] shrink-0" aria-hidden="true" /><span className="nav-fade">{t('common:signOut')}</span>
      </button>
    </div>
  </aside>
}
