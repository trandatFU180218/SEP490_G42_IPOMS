/** Role names as returned by the backend (without the "ROLE_" prefix). */
export const ROLES = {
  ADMIN: 'ADMIN',
  DIRECTOR: 'DIRECTOR',
  LAB_LEAD: 'LAB_LEAD',
  MANAGER: 'MANAGER',
  SALES: 'SALES',
  CS: 'CS',
  TECHNICIAN: 'TECHNICIAN',
  WORKER: 'WORKER',
  QC: 'QC',
  WAREHOUSE: 'WAREHOUSE',
  ACCOUNTANT: 'ACCOUNTANT',
  DEALER: 'DEALER',
} as const

export type Role = (typeof ROLES)[keyof typeof ROLES]

/**
 * Which screens a role may open is declared in src/roles/<role>/routes.ts (route guard, sidebar and start page).
 * For an action inside a screen shared by several roles, check the roles with this helper; the backend checks again.
 */
export function hasRole(roles: readonly Role[] | undefined, ...allowed: Role[]): boolean {
  return !!roles && roles.some(role => allowed.includes(role))
}
