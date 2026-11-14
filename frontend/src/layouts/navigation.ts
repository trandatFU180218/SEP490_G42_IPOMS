import { isDealerAccount, type Role } from '@/constants/permissions'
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
const INTERNAL_ROLES: readonly Role[] = ['ADMIN', 'SALES', 'CS', 'LAB_LEADER', 'QC', 'WORKER', 'ACCOUNTANT', 'DIRECTOR']
export function hasInternalSidebar(roles: readonly Role[] = []): boolean {
  return !isDealerAccount(roles) && roles.some(role => INTERNAL_ROLES.includes(role))
}
/**
 * Menu entries of the signed-in roles, in each role's routes.ts order. Label, icon and group come from the user's own
 * role module: a path shared by several roles may carry a different label per role (e.g. /warranties is "Warranty
 * tickets" for CS and "Warranty requests" for the Lab Leader).
 */
function roleNavItems(roles: readonly Role[]): NavItem[] {
  const items = new Map<string, NavItem>()
  for (const module of ROLE_MODULES.filter(candidate => roles.includes(candidate.role))) {
    for (const screen of module.screens) {
      if (!screen.nav || items.has(screen.path)) continue
      const shared = NAV_ITEMS.find(item => item.path === screen.path)
      items.set(screen.path, { ...screen.nav, path: screen.path, roles: shared?.roles ?? [module.role] })
    }
  }
  return [...items.values()]
}

export function getNavigationItems(roles: readonly Role[] = []): NavItem[] {
  return hasInternalSidebar(roles) ? roleNavItems(roles) : []
}
