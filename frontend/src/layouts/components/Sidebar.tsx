import { useTranslation } from 'react-i18next'
import { Glasses } from 'lucide-react'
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
    <aside className="flex h-full w-64 flex-col bg-sidebar text-sidebar-foreground">
      <NavLink to={ROUTES.HOME} className="flex h-16 items-center gap-2 px-5 text-lg font-semibold">
        <Glasses className="size-6" />
        IPOMS
      </NavLink>
      <nav className="flex-1 space-y-1 overflow-y-auto px-3 py-2">
        {items.map(({ labelKey, path, icon: Icon }) => (
          <NavLink
            key={path}
            to={path}
            onClick={onNavigate}
            className={({ isActive }) =>
              cn(
                'flex items-center gap-3 rounded-md px-3 py-2 text-sm text-sidebar-foreground transition-colors hover:bg-sidebar-accent',
                isActive && 'bg-sidebar-accent font-medium',
              )
            }
          >
            <Icon className="size-4" />
            {t(labelKey)}
          </NavLink>
        ))}
      </nav>
    </aside>
  )
}

