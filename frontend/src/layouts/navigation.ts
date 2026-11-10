import { matchPath } from 'react-router'
import type { Role } from '@/constants/permissions'
import { ROLE_MODULES, type NavigationGroup, type ScreenNav } from '@/roles'

export type { NavigationGroup } from '@/roles'
export interface NavItem extends ScreenNav { path: string; roles: readonly Role[] }

/**
 * Sidebar entries built from roles/<role>/routes.ts (screens that declare `nav`).
 * A path shared by several roles appears once with all of its roles. Edit the role module, not this file.
 */
export const NAV_ITEMS: readonly NavItem[] = (() => {
  const items = new Map<string, NavItem>()
  for (const module of ROLE_MODULES) {
    for (const screen of module.screens) {
      if (!screen.nav) continue
      const existing = items.get(screen.path)
      items.set(screen.path, existing ? { ...existing, roles: [...existing.roles, module.role] } : { ...screen.nav, path: screen.path, roles: [module.role] })
    }
  }
  return [...items.values()]
})()

export const NAVIGATION_GROUPS: readonly NavigationGroup[] = ['work', 'quality', 'finance', 'reports', 'admin', 'catalog']
const INTERNAL_ROLES: readonly Role[] = ['ADMIN', 'SALES', 'CS', 'LAB_LEAD', 'QC', 'WORKER', 'ACCOUNTANT', 'DIRECTOR']
export function hasInternalSidebar(roles: readonly Role[] = []): boolean {
  return !roles.includes('DEALER') && roles.some(role => INTERNAL_ROLES.includes(role))
}
export function getNavigationItems(roles: readonly Role[] = []): NavItem[] {
  if (!hasInternalSidebar(roles)) return []
  // Keep each role's own menu order (the order of its routes.ts).
  const ordered = ROLE_MODULES.filter(module => roles.includes(module.role)).flatMap(module => module.screens.map(screen => screen.path))
  const unique = [...new Set(ordered)]
  return unique.map(path => NAV_ITEMS.find(item => item.path === path)).filter((item): item is NavItem => !!item && roles.some(role => item.roles.includes(role)))
}

export interface ScreenTrail {
  /** Navigation group of the menu entry (label key "groups.<group>" in navigation.json). */
  group: NavigationGroup | null
  /** Menu entry the screen belongs to: the screen itself, or its parent list for a detail route. */
  parent: { path: string; labelKey: string } | null
  /** Label key (navigation.json) of a detail screen below the parent; null when the screen is the menu entry. */
  detailKey: string | null
}

/**
 * Breadcrumb data for the topbar, derived from roles/<role>/routes.ts: the matching menu entry, or for a screen without a
 * menu entry (detail routes such as /production/orders/:orderId) the menu entry with the longest matching path prefix.
 */
export function findScreenTrail(pathname: string, roles: readonly Role[] = []): ScreenTrail {
  const items = roles.includes('DEALER')
    ? NAV_ITEMS.filter(item => item.roles.includes('DEALER'))
    : getNavigationItems(roles)
  const exact = items.find(item => item.path === pathname)
  if (exact) return { group: exact.group, parent: { path: exact.path, labelKey: exact.labelKey }, detailKey: null }
  const screen = ROLE_MODULES.filter(module => roles.includes(module.role)).flatMap(module => module.screens)
    .find(candidate => matchPath({ path: candidate.path, end: true }, pathname))
  const parent = [...items].filter(item => item.path !== '/' && pathname.startsWith(`${item.path}/`)).sort((a, b) => b.path.length - a.path.length)[0]
  if (screen?.nav && !parent) return { group: screen.nav.group, parent: { path: screen.path, labelKey: screen.nav.labelKey }, detailKey: null }
  return { group: parent?.group ?? null, parent: parent ? { path: parent.path, labelKey: parent.labelKey } : null, detailKey: screen?.titleKey ?? 'detail' }
}
