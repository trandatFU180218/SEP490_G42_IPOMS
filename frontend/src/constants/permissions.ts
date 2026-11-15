/** Role names as returned by the backend (without the "ROLE_" prefix). */
export const ROLES = {
  ADMIN: 'ADMIN',
  DIRECTOR: 'DIRECTOR',
  LAB_LEADER: 'LAB_LEADER',
  // TODO(BE-V11): MANAGER, TECHNICIAN, WAREHOUSE are not roles of DB V11 (table role); remove once the team confirms (gap B18).
  MANAGER: 'MANAGER',
  SALES: 'SALES',
  CS: 'CS',
  TECHNICIAN: 'TECHNICIAN',
  WORKER: 'WORKER',
  QC: 'QC',
  WAREHOUSE: 'WAREHOUSE',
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
