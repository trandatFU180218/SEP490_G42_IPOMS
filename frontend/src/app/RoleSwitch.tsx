import { Suspense, type ComponentType, type LazyExoticComponent } from 'react'
import { Navigate } from 'react-router'
import { LoadingScreen } from '@/components/common/LoadingScreen'
import type { Role } from '@/constants/permissions'
import { ROUTES } from '@/constants/routes'
import { useAuth } from '@/hooks/useAuth'

export interface RoleVariant { roles: readonly Role[]; Page: LazyExoticComponent<ComponentType> }

/** Same path, different page per role: renders the page of the first role the user holds. */
export function RoleSwitch({ variants }: { variants: readonly RoleVariant[] }) {
  const { user } = useAuth()
  const match = variants.find(variant => user?.roles.some(role => variant.roles.includes(role)))
  if (!match) return <Navigate to={ROUTES.FORBIDDEN} replace />
  return <Suspense fallback={<LoadingScreen />}><match.Page /></Suspense>
}
