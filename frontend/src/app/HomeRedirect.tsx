import { Navigate, useLocation } from 'react-router'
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
  if (from && from !== ROUTES.HOME && canOpen(roles, from.split(/[?#]/)[0])) return <Navigate to={from} replace />

  const home = homeFor(roles) ?? getNavigationItems(roles)[0]?.path
  return <Navigate to={home ?? ROUTES.FORBIDDEN} replace />
}
