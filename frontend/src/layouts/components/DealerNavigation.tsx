import { matchPath, NavLink, useLocation } from 'react-router'
import { useTranslation } from 'react-i18next'
import { ROUTES } from '@/constants/routes'
import { useAuth } from '@/hooks/useAuth'
import { canOpen, modulesFor } from '@/roles'
import { cn } from '@/utils/cn'

export function DealerNavigation() {
  const { user } = useAuth()
  const { pathname } = useLocation()
  const { t } = useTranslation('navigation')
  const screens = modulesFor(user?.roles).find(module => module.role === 'DEALER')?.screens ?? []

  return <nav aria-label={t('dealerNavigation')} className="overflow-x-auto">
    <div className="flex w-max min-w-full items-center gap-1">
      {screens.map(({ path, nav }) => {
        if (!nav || !canOpen(user, path)) return null
        const create = path === ROUTES.ORDER_CREATE
        const orderDetail = path === ROUTES.ORDERS && pathname !== ROUTES.ORDER_CREATE &&
          (matchPath(ROUTES.ORDER_DETAIL, pathname) || matchPath(ROUTES.ORDER_EDIT_RETURNED, pathname))
        return <NavLink key={path} to={path} end={path === ROUTES.ORDERS}
          aria-current={orderDetail ? 'location' : undefined}
          className={({ isActive }) => cn(
            'relative inline-flex h-12 shrink-0 items-center gap-2 whitespace-nowrap px-3 text-sm outline-none transition-colors focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-brand',
            create ? 'my-2 mr-2 h-9 rounded-md bg-brand font-medium text-white hover:bg-brand/90'
              : isActive || orderDetail ? 'font-medium text-brand after:absolute after:inset-x-3 after:bottom-0 after:h-0.5 after:rounded-full after:bg-brand' : 'text-muted-foreground hover:text-foreground',
          )}>
          <nav.icon size={16} aria-hidden="true" />{t(nav.labelKey)}
        </NavLink>
      })}
    </div>
  </nav>
}
