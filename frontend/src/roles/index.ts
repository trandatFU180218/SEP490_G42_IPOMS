import { matchPath } from 'react-router'
import type { Role } from '@/constants/permissions'
import type { AuthUser } from '@/types/auth'
import { accountantModule } from './accountant/routes'
import { adminModule } from './admin/routes'
import { csModule } from './cs/routes'
import { dealerModule } from './dealer/routes'
import { directorModule } from './director/routes'
import { labLeadModule } from './lab-lead/routes'
import { qcModule } from './qc/routes'
import { salesModule } from './sales/routes'
import { workerModule } from './worker/routes'
import type { RoleModule } from './types'

export { commonScreens } from './common/routes'
export { publicScreens } from './public/routes'
export type { NavigationGroup, PageLoader, RoleModule, RoleScreen, ScreenLayout, ScreenNav } from './types'

/**
 * Registry of every role module. Only app/ and layouts/ import this file; a role folder never imports another role.
 * The order decides the start page when an account holds several roles.
 */
export const ROLE_MODULES: readonly RoleModule[] = [
  adminModule, directorModule, labLeadModule, workerModule, qcModule, csModule, salesModule, accountantModule, dealerModule,
]

export function modulesFor(roles: readonly Role[] = []): RoleModule[] {
  return ROLE_MODULES.filter(module => roles.includes(module.role) || !!module.alsoFor?.some(role => roles.includes(role)))
}

/** Start page of the first matching role module. */
export function homeFor(roles: readonly Role[] = []): string | undefined {
  return modulesFor(roles)[0]?.home
}

/** Whether any of the roles declares a screen matching the pathname (route params allowed). */
export function canOpen(user: AuthUser | null, pathname: string): boolean {
  return modulesFor(user?.roles).some(module => module.screens.some(screen =>
    (!screen.headOfficeOnly || (user?.dealerId != null && user.branchId === null)) &&
    matchPath({ path: screen.path, end: true }, pathname),
  ))
}
