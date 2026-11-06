import type { ReactNode } from 'react'
import { Navigate, Outlet, useLocation } from 'react-router'
import { hasPermission, type Permission, type Role } from '@/constants/permissions'
import { ROUTES } from '@/constants/routes'
import { useAuth } from '@/hooks/useAuth'

interface ProtectedRouteProps {
  /** When set, the user must also hold this permission; otherwise only login is required. */
  permission?: Permission
  allowedRoles?: readonly Role[]
  children?: ReactNode
}

export function ProtectedRoute({ permission, allowedRoles, children }: ProtectedRouteProps) {
  const { user, isAuthenticated } = useAuth()
  const location = useLocation()

  if (!isAuthenticated) {
    return <Navigate to={ROUTES.LOGIN} replace state={{ from: location.pathname + location.search }} />
  }
  if (allowedRoles && !user?.roles.some(role => allowedRoles.includes(role))) return <Navigate to={ROUTES.FORBIDDEN} replace />
  if (permission && !hasPermission(user?.roles, permission)) {
    return <Navigate to={ROUTES.FORBIDDEN} replace />
  }
  return children ?? <Outlet />
}
