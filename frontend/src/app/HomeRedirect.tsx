import { Navigate, useLocation } from 'react-router'
import { LoadingScreen } from '@/components/common/LoadingScreen'
import { ROUTES } from '@/constants/routes'
import { useAuth } from '@/hooks/useAuth'
import { getNavigationItems } from '@/layouts/navigation'
import { canOpen, homeFor } from '@/roles'

/**
 * "/" sends each role to its start page (roles/<role>/routes.ts → home).
 * After login, a page requested before signing in (`state.from`) wins when the role may open it.
 */
export function HomeRedirect() {
  const { user } = useAuth()
  const roles = user?.roles
  const from = (useLocation().state as { from?: string } | null)?.from
  const destination = from && from !== ROUTES.HOME && canOpen(roles, from.split(/[?#]/)[0])
    ? from
    : homeFor(roles) ?? getNavigationItems(roles)[0]?.path ?? ROUTES.FORBIDDEN
  return <><LoadingScreen /><Navigate to={destination} replace /></>
}
