import type { StatusTone } from '@/components/common/StatusBadge'
import { i18n } from '@/services/i18n'
import type { AccountStatus, EmployeeStatus, RoleResponse } from '@/types/account'

/** The 10 default roles: seeded with English names, fixed and read-only (UC-SA-01, user 28/11: show them in the UI language). */
export const DEFAULT_ROLE_CODES = ['ADMIN', 'DIRECTOR', 'ACCOUNTANT', 'SALES', 'CS', 'LAB_LEADER', 'QC', 'WORKER', 'DEALER', 'BRANCH'] as const
const isDefaultRole = (code: string | undefined) => !!code && (DEFAULT_ROLE_CODES as readonly string[]).includes(code)
/** Name of a role for display: a default role by its code (navigation:roles), a custom role as the Admin named it. */
export const roleLabel = (role: { code?: string; name: string }) => isDefaultRole(role.code) ? i18n.t(`navigation:roles.${role.code}`, { defaultValue: role.name }) : role.name
/** Description of a role for display: a default role by its code (admin:roleDescriptions), a custom role as entered. */
export const roleDescription = (role: { code?: string; description?: string | null }) =>
  isDefaultRole(role.code) ? i18n.t(`admin:roleDescriptions.${role.code}`, { defaultValue: role.description ?? '' }) : role.description ?? null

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
/** Module order of the permission groups (permission.permission_group): the BE seed groups first, then the older mock groups. */
export const PERMISSION_GROUP_ORDER = ['ACCOUNT', 'DEALER', 'FINANCE', 'APPROVAL', 'CATALOG', 'PRODUCTION_CONFIG', 'SYSTEM', 'REPORT', 'DASHBOARD',
  'ORDERS', 'DEALERS', 'PRODUCTION', 'QUALITY', 'WARRANTY', 'DELIVERY', 'REPORTS', 'ADMINISTRATION']
/** Label of a permission group; a group without a translation shows its code, never the i18n key. */
export const permissionGroupLabel = (group: string) => i18n.t(`admin:permissionGroups.${group}`, { defaultValue: group })
/** Name of a permission: fixed seed rows by code (admin:permissionNames), the BE name when the FE has no translation. */
export const permissionLabel = (permission: { code: string; name: string }) => i18n.t(`admin:permissionNames.${permission.code}`, { defaultValue: permission.name })
