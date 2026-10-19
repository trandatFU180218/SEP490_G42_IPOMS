import { Navigate } from 'react-router'
import { hasPermission } from '@/constants/permissions'
import { ROUTES } from '@/constants/routes'
import { useAuth } from '@/hooks/useAuth'
import { NAV_ITEMS } from '@/layouts/navigation'

/** "/" sends each role to its natural start page. */
export function HomeRedirect() {
  const { user } = useAuth()
  const roles = user?.roles

  const firstMenuItem = NAV_ITEMS.find((item) => hasPermission(roles, item.permission))
  if (firstMenuItem) return <Navigate to={firstMenuItem.path} replace />
  if (hasPermission(roles, 'PRODUCTION_STATION')) return <Navigate to={ROUTES.STATION_PRODUCTION} replace />
  if (hasPermission(roles, 'QC_STATION')) return <Navigate to={ROUTES.STATION_QC} replace />
  return <Navigate to={ROUTES.FORBIDDEN} replace />
}
