import type { ReactNode } from 'react'
import { Navigate, Outlet, useLocation } from 'react-router'
import { hasRole, type Role } from '@/constants/permissions'
import { canOpen } from '@/roles'
import { ROUTES } from '@/constants/routes'
import { useAuth } from '@/hooks/useAuth'
import { isEmployeeLoginPreferred } from '@/services/loginPreference'

interface ProtectedRouteProps {
  /** When set, the user must hold one of these roles; otherwise only login is required. */
  allowedRoles?: readonly Role[]
  children?: ReactNode
}

export function ProtectedRoute({ allowedRoles, children }: ProtectedRouteProps) {
  const { user, isAuthenticated } = useAuth()
  const location = useLocation()

  if (!isAuthenticated) {
    return <Navigate to={ROUTES.LOGIN} replace state={{ from: location.pathname + location.search, employeeLogin: isEmployeeLoginPreferred() }} />
  }
  if (allowedRoles && (!hasRole(user?.roles, ...allowedRoles) || !canOpen(user, location.pathname))) return <Navigate to={ROUTES.FORBIDDEN} replace />
  return children ?? <Outlet />
}
