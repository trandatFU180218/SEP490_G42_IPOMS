import { useTranslation } from 'react-i18next'
import { BrandLogo, ManufacturerBrand } from '@/components/common/BrandLogo'
import { NavLink } from 'react-router'
import { hasPermission } from '@/constants/permissions'
import { ROUTES } from '@/constants/routes'
import { useAuth } from '@/hooks/useAuth'
import { cn } from '@/utils/cn'
import { NAV_ITEMS } from '../navigation'

export function Sidebar({ onNavigate }: { onNavigate?: () => void }) {
  const { t } = useTranslation('navigation')
  const { user } = useAuth()
  const items = NAV_ITEMS.filter((item) => hasPermission(user?.roles, item.permission))

  return (
    <aside className="flex h-full w-60 flex-col bg-sidebar text-sidebar-foreground">
      <NavLink to={ROUTES.HOME} className="flex min-h-20 items-center gap-3 border-b border-sidebar-foreground/15 px-5 py-3 font-heading text-lg font-semibold">
        <BrandLogo brand="zenoptic" onDark className="w-20 shrink-0" />
        IPOMS
      </NavLink>
      <nav className="flex-1 space-y-1 overflow-y-auto px-3 py-5">
        {items.map(({ labelKey, path, icon: Icon }) => (
          <NavLink
            key={path}
            to={path}
            onClick={onNavigate}
            className={({ isActive }) =>
              cn(
                'flex min-h-11 items-center gap-3 rounded-md border-l-2 border-transparent px-3 py-2 text-sm text-sidebar-foreground transition-colors hover:bg-sidebar-accent',
                isActive && 'border-l-highlight bg-sidebar-accent font-medium [&>svg]:text-highlight',
              )
            }
          >
            <Icon className="size-4" />
            {t(labelKey)}
          </NavLink>
        ))}
      </nav>
      <div className="mx-5 border-t border-sidebar-foreground/15 py-5"><ManufacturerBrand compact onDark /></div>
    </aside>
  )
}

