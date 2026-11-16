/**
 * Role codes as returned by the backend (vn.ipoms.entity.enums.RoleCode, DB V11 table role: 10 roles). MANAGER, TECHNICIAN
 * and WAREHOUSE were removed on 14/11: the Manager dashboard belongs to DIRECTOR, the warehouse is outside the system.
 */
export const ROLES = {
  ADMIN: 'ADMIN',
  DIRECTOR: 'DIRECTOR',
  LAB_LEADER: 'LAB_LEADER',
  SALES: 'SALES',
  CS: 'CS',
  WORKER: 'WORKER',
  QC: 'QC',
  ACCOUNTANT: 'ACCOUNTANT',
  DEALER: 'DEALER',
  /** Branch account of a dealer (DB V11 role id 2); scoped to its branch by branchId. */
  BRANCH: 'BRANCH',
} as const

export type Role = (typeof ROLES)[keyof typeof ROLES]

/**
 * Which screens a role may open is declared in src/roles/<role>/routes.ts (route guard, sidebar and start page).
 * For an action inside a screen shared by several roles, check the roles with this helper; the backend checks again.
 */
/** Dealer accounts (DB V11): Head Office (DEALER) and Branch (BRANCH). They share the dealer screens; branchId limits the scope. */
export const DEALER_ACCOUNT_ROLES: readonly Role[] = ['DEALER', 'BRANCH']
export const isDealerAccount = (roles: readonly Role[] | undefined) => !!roles && roles.some(role => DEALER_ACCOUNT_ROLES.includes(role))

export function hasRole(roles: readonly Role[] | undefined, ...allowed: Role[]): boolean {
  return !!roles && roles.some(role => allowed.includes(role))
}
