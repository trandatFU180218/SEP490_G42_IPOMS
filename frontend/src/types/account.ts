import type { PageParams } from './api/common'

/**
 * System Admin: internal accounts, roles and employees (UC-SA-01…06, DB V11 user_account / role / permission / employee).
 * docs/api-catalog.md § account.
 */

/** user_account.status (DB V11 CHECK). LOCKED is set by failed sign-ins (GBR-AU), not by the admin. */
export type AccountStatus = 'ACTIVE' | 'LOCKED' | 'INACTIVE'
export type EmployeeStatus = 'ACTIVE' | 'INACTIVE'
export type RoleType = 'DEFAULT' | 'CUSTOM'
/**
 * Data scope inherited from the base role (CLAUDE.md "Phạm vi dữ liệu"): Branch = own branch, Head Office = every branch
 * of its dealer, Sales = dealers assigned to it, factory staff = no dealer limit. Read-only (UC-SA-01).
 */
export type DataScope = 'OWN_BRANCH' | 'OWN_DEALER' | 'ASSIGNED_DEALERS' | 'ALL'

export interface RoleRef { id: number; code: string; name: string }

export interface UserAccountResponse {
  id: number
  username: string
  /** Name of the linked employee (user_account has no name column). */
  fullName: string
  email: string | null
  phone: string | null
  status: AccountStatus
  employee: { id: number; employeeCode: string; fullName: string; department: string } | null
  roles: RoleRef[]
  mustChangePassword: boolean
  version: number
}

export interface UserAccountFilter extends PageParams {
  /** Username, e-mail, phone or employee code / name (≤ 100). */
  keyword?: string
  roleId?: number
  status?: AccountStatus
}

/** UC-SA-02 flow 6.1: the name comes from the linked employee; the roles are the initial assignment. */
export interface CreateUserAccountRequest {
  username: string
  email: string
  phone: string
  employeeId: number
  roleIds: number[]
}

/** UC-SA-02 flow 6.2: username, account type and employee link stay read-only. */
export interface UpdateUserAccountRequest { email: string; phone: string; version: number }

export interface AssignRolesRequest { roleIds: number[]; version: number }

/**
 * Result of Reset PIN (UC-SA-05). PENDING: the PIN delivery mechanism is not decided ("configured mechanism"); the
 * mock returns the new PIN once so the admin can hand it over. A real backend may return null and send it instead.
 */
export interface ResetPinResponse { employeeCode: string; pin: string | null }

/** Result of Create account: the temporary password goes to the e-mail only (GBR-SA-04); the PIN like ResetPinResponse. */
export interface CreatedUserAccountResponse extends UserAccountResponse {
  pin: string | null
  /** Shown once to the Admin (nhóm chốt 25/11: IPOMS sends no e-mail); null while the BE still e-mails it. */
  temporaryPassword: string | null
}
/** Result of Reset Password (UC-SA-05): the new temporary password, shown once to the Admin; null while the BE e-mails it. */
export interface ResetPasswordResponse { temporaryPassword: string | null }

export interface PermissionResponse {
  code: string
  name: string
  /** Module the permission belongs to (permission.permission_group). */
  group: string
}

export interface RoleResponse {
  id: number
  code: string
  name: string
  description: string | null
  type: RoleType
  /** Default role: itself. Custom role: the immutable default base role (UC-SA-01). TODO(BE-V11): role has no base_role_id. */
  baseRole: RoleRef
  dataScope: DataScope
  /** Accounts holding the role, inactive ones included (they block deleting a custom role). */
  assignedUsers: number
  permissionCodes: string[]
  version: number
}

export interface RoleFilter extends PageParams {
  keyword?: string
  type?: RoleType
  baseRoleId?: number
}

export interface SaveRoleRequest {
  /** Create only; read-only afterwards. */
  code?: string
  name: string
  description: string
  /** Create only; immutable. */
  baseRoleId?: number
  permissionCodes: string[]
  version?: number
}

export interface EmployeeResponse {
  id: number
  employeeCode: string
  /** Sales only: used in the order code (GBR-CM-16). */
  salesCode: string | null
  fullName: string
  phone: string | null
  department: string
  position: string | null
  status: EmployeeStatus
  linkedUser: { id: number; username: string; status: AccountStatus } | null
  version: number
}

export interface EmployeeFilter extends PageParams {
  keyword?: string
  /** Employees whose account has this role (Reassign Sales in Charge: SALES, active only). */
  role?: string
  department?: string
  position?: string
  status?: EmployeeStatus
}

export interface SaveEmployeeRequest {
  /** Create only; unique, read-only afterwards. */
  employeeCode?: string
  fullName: string
  phone: string
  department: string
  position: string
  salesCode: string
  status: EmployeeStatus
  version?: number
}

export interface EmployeeLookupResponse {
  id: number
  employeeCode: string
  fullName: string
  role: string | null
}
