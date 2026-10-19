import type { ReactNode } from 'react'
import { Navigate, Outlet, useLocation } from 'react-router'
import { hasPermission, type Permission } from '@/constants/permissions'
import { ROUTES } from '@/constants/routes'
import { useAuth } from '@/hooks/useAuth'

interface ProtectedRouteProps {
  /** When set, the user must also hold this permission; otherwise only login is required. */
  permission?: Permission
  children?: ReactNode
}

export function ProtectedRoute({ permission, children }: ProtectedRouteProps) {
  const { user, isAuthenticated } = useAuth()
  const location = useLocation()

  if (!isAuthenticated) {
    return <Navigate to={ROUTES.LOGIN} replace state={{ from: location.pathname + location.search }} />
  }
  if (permission && !hasPermission(user?.roles, permission)) {
    return <Navigate to={ROUTES.FORBIDDEN} replace />
  }
  return children ?? <Outlet />
}
