import { lazy } from 'react'
import type { RouteObject } from 'react-router'
import type { Role } from '@/constants/permissions'
import { ROLE_MODULES, type PageLoader, type ScreenLayout } from '@/roles'
import { ProtectedRoute } from './ProtectedRoute'
import { RoleSwitch } from './RoleSwitch'

/** Lazy-loads a page so each screen becomes its own JS chunk. */
export function page(load: PageLoader): Pick<RouteObject, 'lazy'> {
  return { lazy: async () => ({ Component: await load() }) }
}

const plannedPage: PageLoader = () => import('./pages/NavigationPage').then(m => m.NavigationPage)

interface Variant { roles: Role[]; load: PageLoader }

/**
 * Routes of one layout built from every role module. A path declared by several roles is allowed for all of them;
 * when they point to the same loader (e.g. a shared domain screen) a single lazy route is used,
 * otherwise RoleSwitch picks the page of the signed-in role.
 */
export function buildRoleRoutes(layout: ScreenLayout): RouteObject[] {
  const byPath = new Map<string, Variant[]>()
  for (const module of ROLE_MODULES) {
    for (const screen of module.screens) {
      if ((screen.layout ?? 'main') !== layout) continue
      const load = screen.load ?? plannedPage
      const variants = byPath.get(screen.path) ?? []
      // alsoFor: roles that share the module (BRANCH uses the dealer screens, DB V11).
      const roles = [module.role, ...(module.alsoFor ?? [])]
      const same = variants.find(variant => variant.load === load)
      if (same) same.roles.push(...roles)
      else variants.push({ roles, load })
      byPath.set(screen.path, variants)
    }
  }
  return [...byPath].map(([path, variants]) => ({
    element: <ProtectedRoute allowedRoles={variants.flatMap(variant => variant.roles)} />,
    children: [variants.length === 1
      ? { path, ...page(variants[0].load) }
      : { path, element: <RoleSwitch variants={variants.map(variant => ({ roles: variant.roles, Page: lazy(async () => ({ default: await variant.load() })) }))} /> }],
  }))
}
