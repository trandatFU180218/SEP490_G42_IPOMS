import { Dropdown } from '@heroui/react'
import { Menu } from 'lucide-react'
import { motion } from 'motion/react'
import { matchPath, NavLink, useLocation, useNavigate } from 'react-router'
import { useTranslation } from 'react-i18next'
import { ROUTES } from '@/constants/routes'
import { useAuth } from '@/hooks/useAuth'
import { canOpen, modulesFor } from '@/roles'
import { cn } from '@/utils/cn'

/** Shared Dealer/Branch menu: one header row, with a compact menu when links no longer fit. */
export function DealerNavigation() {
  const { user } = useAuth()
  const { pathname } = useLocation()
  const navigate = useNavigate()
  const { t } = useTranslation('navigation')
  const screens = (modulesFor(user?.roles).find(module => module.role === 'DEALER')?.screens ?? [])
    .filter(screen => screen.nav && canOpen(user, screen.path))
  const detailActive = (path: string) => path === ROUTES.ORDERS && pathname !== ROUTES.ORDER_CREATE &&
    !!(matchPath(ROUTES.ORDER_DETAIL, pathname) || matchPath(ROUTES.ORDER_EDIT_RETURNED, pathname))
  const active = (path: string) => path === pathname || detailActive(path)

  return <div className="flex min-w-0 flex-1 justify-end min-[1440px]:justify-center">
    <nav aria-label={t('dealerNavigation')} className="hidden min-[1440px]:block">
      <div className="flex items-center justify-center gap-1">
        {screens.map(({ path, nav }) => <NavLink key={path} to={path} end={path === ROUTES.ORDERS}
          aria-current={detailActive(path) ? 'location' : undefined}
          className={({ isActive }) => cn(
            'relative inline-flex h-14 shrink-0 items-center whitespace-nowrap px-2.5 text-[14px] outline-none transition-colors focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-focus',
            isActive || detailActive(path)
              ? 'font-medium text-accent'
              : 'font-normal text-muted hover:text-foreground',
          )}>{t(nav!.labelKey)}
          {/* Underline of the current item slides to the next one (motion layoutId). */}
          {active(path) && <motion.span layoutId="dealer-nav-underline" aria-hidden="true" className="absolute inset-x-2 bottom-0 h-0.5 rounded-full bg-accent"
            transition={{ type: 'spring', stiffness: 520, damping: 42 }} />}</NavLink>)}
      </div>
    </nav>
    <div className="min-[1440px]:hidden">
      <Dropdown>
        <Dropdown.Trigger aria-label={t('dealerNavigation')} className="flex size-10 items-center justify-center rounded-lg outline-none transition-colors hover:bg-default focus-visible:ring-2 focus-visible:ring-focus">
          <Menu size={20} aria-hidden="true" />
        </Dropdown.Trigger>
        <Dropdown.Popover placement="bottom end" className="w-72 max-w-[calc(100vw-32px)] p-2">
          <Dropdown.Menu aria-label={t('dealerNavigation')} onAction={key => navigate(String(key))}>
            {screens.map(({ path, nav }) => <Dropdown.Item key={path} id={path} textValue={t(nav!.labelKey)}
              className={active(path) ? 'bg-accent-soft font-medium text-accent' : 'font-normal'}>{t(nav!.labelKey)}</Dropdown.Item>)}
          </Dropdown.Menu>
        </Dropdown.Popover>
      </Dropdown>
    </div>
  </div>
}
