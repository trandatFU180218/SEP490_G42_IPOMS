import type {
  AccountStatus, DataScope, PermissionResponse, RoleFilter, RoleResponse, SaveRoleRequest, UserAccountResponse,
} from '@/types/account'
import type { PageResponse } from '@/types/api'

/**
 * DTOs of the BE account controllers (develop 3abe8a3, UserAccountController / RoleController / PermissionController) and
 * their mapping to the types the System Admin screens use (UC-SA-01…05).
 */

export interface PermissionDto { id: number; code: string; name: string; permissionGroup: string }

export interface RoleDto {
  id: number
  /** null for a default role; a custom role points to its default base role. */
  baseRoleId: number | null
  baseRoleName: string | null
  code: string
  name: string
  description: string | null
  defaultRole: boolean
  active: boolean
  deletedAt: string | null
  version: number
  permissions: PermissionDto[]
}

export interface UserDto {
  id: number
  username: string
  email: string | null
  phone: string | null
  status: AccountStatus
  mustChangePassword: boolean
  employeeId: number | null
  employeeCode: string | null
  employeeName: string | null
  version: number
  roles: RoleDto[]
}

/**
 * TODO(CHECK): the BE requires a reason (≤ 500, audit) on update / role assignment / role save / role delete; no UC gives
 * one and the screens have no field for it, so a fixed text per action is sent. Add a field if the team wants it typed.
 */
export const ADMIN_REASON = {
  updateUser: 'Cập nhật thông tin tài khoản (UC-SA-02)',
  assignRoles: 'Phân quyền tài khoản (UC-SA-03)',
  saveRole: 'Lưu vai trò (UC-SA-01)',
  deleteRole: 'Xoá vai trò tuỳ chỉnh (UC-SA-01)',
} as const

/** Data scope comes from the base role (docs/conventions.md "Phạm vi dữ liệu"); the BE does not send it. */
const SCOPE_BY_BASE: Record<string, DataScope> = { BRANCH: 'OWN_BRANCH', DEALER: 'OWN_DEALER', SALES: 'ASSIGNED_DEALERS' }

export const toPermission = (dto: PermissionDto): PermissionResponse => ({ code: dto.code, name: dto.name, group: dto.permissionGroup })

/**
 * roles: every active role (to find the base role's code). assignedUsers: accounts per role id, counted from GET /users
 * (BE THIẾU FIELD assignedUsers); 0 when the admin cannot read the accounts.
 */
export function toRole(dto: RoleDto, roles: RoleDto[], assignedUsers: ReadonlyMap<number, number>): RoleResponse {
  const base = dto.baseRoleId == null ? dto : roles.find(role => role.id === dto.baseRoleId) ?? null
  const baseCode = base?.code ?? ''
  return {
    id: dto.id,
    code: dto.code,
    name: dto.name,
    description: dto.description,
    type: dto.defaultRole ? 'DEFAULT' : 'CUSTOM',
    baseRole: { id: base?.id ?? dto.baseRoleId ?? dto.id, code: baseCode, name: base?.name ?? dto.baseRoleName ?? '' },
    dataScope: SCOPE_BY_BASE[baseCode] ?? 'ALL',
    assignedUsers: assignedUsers.get(dto.id) ?? 0,
    permissionCodes: dto.permissions.map(permission => permission.code),
    version: dto.version,
  }
}

/** GET /roles returns every role in one list: keyword, type, base role and paging are applied here. */
export function toRolePage(rows: RoleResponse[], filter: RoleFilter): PageResponse<RoleResponse> {
  const keyword = filter.keyword?.trim().toLowerCase() ?? ''
  const matched = rows
    .filter(row => !keyword || row.code.toLowerCase().includes(keyword) || row.name.toLowerCase().includes(keyword))
    .filter(row => !filter.type || row.type === filter.type)
    .filter(row => filter.baseRoleId == null || row.baseRole.id === filter.baseRoleId)
  const page = filter.page ?? 0
  const size = filter.size ?? 20
  const totalPages = Math.ceil(matched.length / size)
  return { content: matched.slice(page * size, (page + 1) * size), page, size, totalElements: matched.length, totalPages, last: page >= totalPages - 1 }
}

export const countUsersByRole = (users: UserDto[]): Map<number, number> => {
  const counts = new Map<number, number>()
  users.forEach(user => user.roles.forEach(role => counts.set(role.id, (counts.get(role.id) ?? 0) + 1)))
  return counts
}

/** Screens send permission codes; the BE takes permission ids. */
export function toSaveRoleBody(body: SaveRoleRequest, permissions: PermissionDto[]) {
  const idByCode = new Map(permissions.map(permission => [permission.code, permission.id]))
  return {
    ...(body.code !== undefined && { code: body.code }),
    ...(body.baseRoleId !== undefined && { baseRoleId: body.baseRoleId }),
    name: body.name,
    description: body.description || null,
    permissionIds: body.permissionCodes.map(code => idByCode.get(code)).filter((id): id is number => id !== undefined),
    ...(body.version !== undefined && { version: body.version }),
    reason: ADMIN_REASON.saveRole,
  }
}

/** UserResponse has no last sign-in time nor employee department (BE THIẾU FIELD lastLoginAt, department). */
export function toUserAccount(dto: UserDto): UserAccountResponse {
  return {
    id: dto.id,
    username: dto.username,
    fullName: dto.employeeName ?? dto.username,
    email: dto.email,
    phone: dto.phone,
    status: dto.status,
    employee: dto.employeeId == null ? null : { id: dto.employeeId, employeeCode: dto.employeeCode ?? '', fullName: dto.employeeName ?? '', department: '' },
    roles: dto.roles.map(role => ({ id: role.id, code: role.code, name: role.name })),
    mustChangePassword: dto.mustChangePassword,
    lastLoginAt: null,
    version: dto.version,
  }
}
