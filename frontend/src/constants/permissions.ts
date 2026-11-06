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

const { ADMIN, DIRECTOR, LAB_LEAD, MANAGER, SALES, CS, TECHNICIAN, WORKER, QC, WAREHOUSE, ACCOUNTANT, DEALER } = ROLES

/** Permission identifier -> roles allowed. Used by route guards and menu filtering. */
export const PERMISSIONS = {
  USER_MANAGE: [ADMIN],
  DEALER_VIEW: [ADMIN, DIRECTOR, MANAGER, SALES, ACCOUNTANT],
  ORDER_VIEW: [ADMIN, DIRECTOR, LAB_LEAD, MANAGER, SALES, CS, TECHNICIAN, DEALER],
  PRODUCTION_VIEW: [ADMIN, DIRECTOR, LAB_LEAD, MANAGER, TECHNICIAN],
  PRODUCTION_STATION: [WORKER],
  QC_VIEW: [ADMIN, DIRECTOR, LAB_LEAD, MANAGER, QC],
  QC_STATION: [QC],
  SHIPPING_VIEW: [ADMIN, DIRECTOR, MANAGER, SALES, CS, WAREHOUSE],
  REPORT_VIEW: [ADMIN, DIRECTOR, MANAGER],
} as const satisfies Record<string, readonly Role[]>

export type Permission = keyof typeof PERMISSIONS

export function hasPermission(roles: readonly Role[] | undefined, permission: Permission): boolean {
  const allowed: readonly Role[] = PERMISSIONS[permission]
  return !!roles && roles.some((role) => allowed.includes(role))
}
