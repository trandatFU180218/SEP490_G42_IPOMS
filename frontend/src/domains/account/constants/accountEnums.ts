/**
 * Enums of the account domain (one file per domain, docs/api-wiring-guide.md § Enum). Values are the backend enum names
 * (vn.ipoms.entity.enums) = DB V11 CHECK values; labels come from locales/<lang>/*.json, never from these codes.
 */
import type { EmployeeStatus } from '@/types/account'

export { ROLES, type Role } from '@/constants/permissions'
export { ACCOUNT_STATUSES } from './accountPolicy'

/** employee.status (backend ActiveStatus). */
export const EMPLOYEE_STATUSES = ['ACTIVE', 'INACTIVE'] as const satisfies readonly EmployeeStatus[]
/** auth_event.event_type (backend AuthEventType). */
export const AUTH_EVENT_TYPES = ['LOGIN_SUCCESS', 'LOGIN_FAILED', 'ACCOUNT_LOCKED', 'PASSWORD_CHANGED', 'PASSWORD_RESET', 'PIN_RESET', 'EXPORT'] as const
/** system_parameter.value_type (backend ParameterValueType). */
export const PARAMETER_VALUE_TYPES = ['INT', 'DECIMAL', 'STRING', 'BOOLEAN'] as const
