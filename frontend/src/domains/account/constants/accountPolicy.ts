import type { StatusTone } from '@/components/common/StatusBadge'
import type { AccountStatus, EmployeeStatus, RoleResponse } from '@/types/account'

/** Field rules of the account screens (DB V11 user_account / employee / role); the server checks them again. */
export const USERNAME_PATTERN = /^[A-Za-z0-9._-]{3,50}$/
export const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
export const PHONE_PATTERN = /^0[0-9]{9}$/
export const EMPLOYEE_CODE_PATTERN = /^[A-Za-z0-9_-]{1,20}$/
/** BE CreateRoleRequest.code (user 26/11: FE follows the BE): starts with a capital letter, 3–30 capitals, digits or underscores. */
export const ROLE_CODE_PATTERN = /^[A-Z][A-Z0-9_]{2,29}$/
export const ACCOUNT_KEYWORD_MAX = 100

export const ACCOUNT_STATUSES: readonly AccountStatus[] = ['ACTIVE', 'LOCKED', 'INACTIVE']
export const ACCOUNT_STATUS_TONE: Record<AccountStatus, StatusTone> = { ACTIVE: 'success', LOCKED: 'warning', INACTIVE: 'neutral' }
export const EMPLOYEE_STATUS_TONE: Record<EmployeeStatus, StatusTone> = { ACTIVE: 'success', INACTIVE: 'neutral' }

/**
 * Departments of employee.department, the codes of the employee seed (docs/db Migrate_V11): BOARD = management,
 * QUALITY = quality control. PENDING: Report 3 does not list the reference values ("valid reference values", UC-SA-06).
 * The labels of the older codes MANAGEMENT / QC stay in i18n for rows saved before this list followed the seed.
 */
export const DEPARTMENTS = ['IT', 'BOARD', 'FINANCE', 'SALES', 'CUSTOMER_SERVICE', 'PRODUCTION', 'QUALITY'] as const

/** Roles of dealer accounts: Dealer / Branch accounts are created by the Sales screens, never here (UC-SA-02). */
export const DEALER_ROLE_CODES = ['DEALER', 'BRANCH']
/** Roles an internal account may hold: not deleted, not a dealer role (or a custom role based on one). */
export const internalRoles = (roles: RoleResponse[] | undefined) => (roles ?? []).filter(role => !DEALER_ROLE_CODES.includes(role.baseRole.code))
/** Module order of the permission groups (permission.permission_group). */
export const PERMISSION_GROUP_ORDER = ['ORDERS', 'DEALERS', 'FINANCE', 'PRODUCTION', 'QUALITY', 'WARRANTY', 'DELIVERY', 'REPORTS', 'ADMINISTRATION']
