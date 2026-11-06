import { Navigate } from 'react-router'
import { hasPermission, type Role, type Permission } from '@/constants/permissions'
import { ROUTES } from '@/constants/routes'
import { useAuth } from '@/hooks/useAuth'
import { NAV_ITEMS } from '@/layouts/navigation'

/** "/" sends each role to its natural start page. */
export function HomeRedirect() {
  const { user } = useAuth()
  const roles = user?.roles

  const homePages: { role: Role; path: string; permission: Permission }[] = [
    { role: 'ADMIN', path: ROUTES.USERS, permission: 'USER_MANAGE' },
    { role: 'DIRECTOR', path: ROUTES.KPI_REPORTS, permission: 'REPORT_VIEW' },
    { role: 'LAB_LEAD', path: ROUTES.PRODUCTION, permission: 'PRODUCTION_VIEW' },
    { role: 'WORKER', path: ROUTES.STATION_PRODUCTION, permission: 'PRODUCTION_STATION' },
    { role: 'QC', path: ROUTES.STATION_QC, permission: 'QC_STATION' },
    { role: 'CS', path: ROUTES.ORDERS, permission: 'ORDER_VIEW' },
    { role: 'SALES', path: ROUTES.ORDERS, permission: 'ORDER_VIEW' },
    { role: 'ACCOUNTANT', path: ROUTES.DEALERS, permission: 'DEALER_VIEW' },
    { role: 'DEALER', path: ROUTES.ORDERS, permission: 'ORDER_VIEW' },
  ]
  const home = homePages.find(item => roles?.includes(item.role) && hasPermission(roles, item.permission))
  if (home) return <Navigate to={home.path} replace />

  const firstMenuItem = NAV_ITEMS.find((item) => hasPermission(roles, item.permission))
  if (firstMenuItem) return <Navigate to={firstMenuItem.path} replace />
  if (hasPermission(roles, 'PRODUCTION_STATION')) return <Navigate to={ROUTES.STATION_PRODUCTION} replace />
  if (hasPermission(roles, 'QC_STATION')) return <Navigate to={ROUTES.STATION_QC} replace />
  return <Navigate to={ROUTES.FORBIDDEN} replace />
}
