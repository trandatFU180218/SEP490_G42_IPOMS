/** Role names as returned by the backend (without the "ROLE_" prefix). */
export const ROLES = {
  ADMIN: 'ADMIN',
  MANAGER: 'MANAGER',
  SALES: 'SALES',
  TECHNICIAN: 'TECHNICIAN',
  WORKER: 'WORKER',
  QC: 'QC',
  WAREHOUSE: 'WAREHOUSE',
  ACCOUNTANT: 'ACCOUNTANT',
  DEALER: 'DEALER',
} as const

export type Role = (typeof ROLES)[keyof typeof ROLES]

const { ADMIN, MANAGER, SALES, TECHNICIAN, WORKER, QC, WAREHOUSE, ACCOUNTANT, DEALER } = ROLES

/** Permission identifier -> roles allowed. Used by route guards and menu filtering. */
export const PERMISSIONS = {
  USER_MANAGE: [ADMIN],
  DEALER_VIEW: [ADMIN, MANAGER, SALES, ACCOUNTANT],
  ORDER_VIEW: [ADMIN, MANAGER, SALES, TECHNICIAN, DEALER],
  PRODUCTION_VIEW: [ADMIN, MANAGER, TECHNICIAN],
  PRODUCTION_STATION: [WORKER],
  QC_VIEW: [ADMIN, MANAGER, QC],
  QC_STATION: [QC],
  SHIPPING_VIEW: [ADMIN, MANAGER, SALES, WAREHOUSE],
  REPORT_VIEW: [ADMIN, MANAGER],
} as const satisfies Record<string, readonly Role[]>

export type Permission = keyof typeof PERMISSIONS

export function hasPermission(roles: readonly Role[] | undefined, permission: Permission): boolean {
  const allowed: readonly Role[] = PERMISSIONS[permission]
  return !!roles && roles.some((role) => allowed.includes(role))
}
