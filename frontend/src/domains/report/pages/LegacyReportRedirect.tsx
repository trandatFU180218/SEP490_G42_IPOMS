import { Navigate, useLocation } from 'react-router'
import { ROUTES } from '@/constants/routes'

const TAB: Record<string, string> = { '/reports/overview': 'overview', '/reports/products': 'products', '/reports/blanks': 'blanks', '/reports/rx-technical': 'rx-technical' }

/** Old report URLs (menu before 16/11) open the matching tab of the one /dashboard route. */
export function LegacyReportRedirect() {
  const { pathname } = useLocation()
  const tab = TAB[pathname.replace(/\/$/, '')]
  return <Navigate to={tab ? `${ROUTES.DASHBOARD}?tab=${tab}` : ROUTES.DASHBOARD} replace />
}
