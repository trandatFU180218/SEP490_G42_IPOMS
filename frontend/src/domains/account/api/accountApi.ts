import { http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type {
  AssignRolesRequest, CreateUserAccountRequest, CreatedUserAccountResponse, EmployeeFilter, EmployeeLookupResponse, EmployeeResponse, PermissionResponse, ResetPasswordResponse, ResetPinResponse, RoleFilter,
  RoleResponse, SaveEmployeeRequest, SaveRoleRequest, UpdateUserAccountRequest, UserAccountFilter, UserAccountResponse,
} from '@/types/account'
import {
  toPermission, toRole, toRolePage, toSaveRoleBody, toUserAccount, type PermissionDto, type RoleDto, type UserDto,
} from '../mappers/accountMapper'
import { toEmployee, toEmployeePage, toEmployeeQuery, toSaveEmployeeBody, type EmployeeDto } from '../mappers/employeeMapper'
import { isMockedDomain } from '@/constants/config'

const mocked = () => isMockedDomain('account')
const activeRoles = async () => (await http.get<RoleDto[]>('/roles')).filter(role => role.active && !role.deletedAt)

/**
 * Internal accounts, roles and employees (System Admin, UC-SA-01…06; docs/api-catalog.md § account). Status changes are
 * action endpoints: the server checks eligibility and the last active System Admin (GBR-SA-02) before writing.
 * BE: UserAccountController / RoleController / PermissionController / EmployeeController (develop 3abe8a3).
 */
export const accountApi = {
  // GET /api/v1/users | KHỚP BE | UC-SA-02
  getUsers: async (filter: UserAccountFilter) => {
    const page = await http.get<PageResponse<UserDto>>('/users', { params: filter })
    return { ...page, content: page.content.map(toUserAccount) }
  },
  // GET /api/v1/users/{id} | KHỚP BE | UC-SA-02
  getUser: async (id: number): Promise<UserAccountResponse> =>
    toUserAccount(await http.get<UserDto>(`/users/${id}`)),
  // POST /api/v1/users | KHỚP BE (develop 5dd11ca: CreatedUserResponse { account, pin, temporaryPassword }) | UC-SA-02
  createUser: async (body: CreateUserAccountRequest): Promise<CreatedUserAccountResponse> => {
    if (mocked()) return http.post<CreatedUserAccountResponse>('/users', body)
    const { account, pin, temporaryPassword } = await http.post<{ account: UserDto; pin: string | null; temporaryPassword?: string | null }>('/users', { ...body, phone: body.phone || null })
    return { ...toUserAccount(account), pin, temporaryPassword: temporaryPassword ?? null }
  },
  // PUT /api/v1/users/{id} | KHỚP BE (không gửi lý do: UC-SA-02 không yêu cầu) | UC-SA-02
  updateUser: async (id: number, body: UpdateUserAccountRequest): Promise<UserAccountResponse> => {
    if (mocked()) return http.put<UserAccountResponse, UpdateUserAccountRequest>(`/users/${id}`, body)
    return toUserAccount(await http.put<UserDto>(`/users/${id}`, { ...body, phone: body.phone || null }))
  },
  // PUT /api/v1/users/{id}/roles | KHỚP BE (không gửi lý do: UC-SA-03 không yêu cầu) | UC-SA-03, GBR-SA-02
  assignRoles: async (id: number, body: AssignRolesRequest): Promise<UserAccountResponse> => {
    if (mocked()) return http.put<UserAccountResponse, AssignRolesRequest>(`/users/${id}/roles`, body)
    return toUserAccount(await http.put<UserDto>(`/users/${id}/roles`, body))
  },
  // POST /api/v1/users/{id}/activate | KHỚP BE | UC-SA-02, UC-SA-03, GBR-SA-02
  activateUser: async (id: number, version: number): Promise<UserAccountResponse> =>
    mocked() ? http.post<UserAccountResponse>(`/users/${id}/activate`, { version }) : toUserAccount(await http.post<UserDto>(`/users/${id}/activate`, { version })),
  // POST /api/v1/users/{id}/deactivate | KHỚP BE | UC-SA-02, UC-SA-03, GBR-SA-02
  deactivateUser: async (id: number, version: number): Promise<UserAccountResponse> =>
    mocked() ? http.post<UserAccountResponse>(`/users/${id}/deactivate`, { version }) : toUserAccount(await http.post<UserDto>(`/users/${id}/deactivate`, { version })),
  // POST /api/v1/users/{id}/reset-password | KHỚP BE (develop 5dd11ca: ResetPasswordResponse { temporaryPassword }, không gửi mail) | UC-SA-05, GBR-SA-04
  /**
   * Temporary password, must change at next sign-in; sessions end. Nhóm chốt 25/11: IPOMS sends no e-mail, the BE returns the
   * password once for the Admin to hand over.
   */
  resetPassword: async (id: number, version: number): Promise<ResetPasswordResponse> =>
    ({ temporaryPassword: (await http.post<{ temporaryPassword?: string | null } | null>(`/users/${id}/reset-password`, { version }))?.temporaryPassword ?? null }),
  // POST /api/v1/users/{id}/reset-pin | KHỚP BE | UC-SA-05
  resetPin: (id: number, version: number) => http.post<ResetPinResponse>(`/users/${id}/reset-pin`, { version }),

  // GET /api/v1/roles | KHỚP BE (BE trả cả danh sách, không phân trang / lọc: lọc ở mapper; dataScope suy từ base role) | UC-SA-01
  getRoles: async (filter: RoleFilter): Promise<PageResponse<RoleResponse>> => {
    if (mocked()) return http.get<PageResponse<RoleResponse>>('/roles', { params: filter })
    const roles = await activeRoles()
    return toRolePage(roles.map(role => toRole(role, roles)), filter)
  },
  // POST /api/v1/roles | KHỚP BE (permissionIds lấy từ GET /permissions) | UC-SA-01
  createRole: async (body: SaveRoleRequest): Promise<RoleResponse> => {
    if (mocked()) return http.post<RoleResponse, SaveRoleRequest>('/roles', body)
    const [permissions, roles] = await Promise.all([http.get<PermissionDto[]>('/permissions'), activeRoles()])
    return toRole(await http.post<RoleDto>('/roles', toSaveRoleBody(body, permissions)), roles)
  },
  // PUT /api/v1/roles/{id} | KHỚP BE (permissionIds lấy từ GET /permissions) | UC-SA-01
  updateRole: async (id: number, body: SaveRoleRequest): Promise<RoleResponse> => {
    if (mocked()) return http.put<RoleResponse, SaveRoleRequest>(`/roles/${id}`, body)
    const [permissions, roles] = await Promise.all([http.get<PermissionDto[]>('/permissions'), activeRoles()])
    return toRole(await http.put<RoleDto>(`/roles/${id}`, toSaveRoleBody(body, permissions)), roles)
  },
  // DELETE /api/v1/roles/{id}?version= | KHỚP BE (xoá mềm; version đọc lại từ GET /roles) | UC-SA-01
  /** Soft delete; only a custom role without any account (inactive ones included). */
  deleteRole: async (id: number) => {
    if (mocked()) return http.delete<null>(`/roles/${id}`)
    const role = (await activeRoles()).find(row => row.id === id)
    return http.delete<null>(`/roles/${id}`, { params: { version: role?.version } })
  },
  // GET /api/v1/permissions | KHỚP BE (permissionGroup → group) | UC-SA-01
  getPermissions: async (): Promise<PermissionResponse[]> =>
    mocked() ? http.get<PermissionResponse[]>('/permissions') : (await http.get<PermissionDto[]>('/permissions')).map(toPermission),

  // GET /api/v1/employees/lookup | KHỚP BE | UC-CS-08, UC-QC-02, UC-WK-03
  lookupEmployees: (params?: { department?: 'PRODUCTION' }): Promise<EmployeeLookupResponse[]> =>
    http.get<EmployeeLookupResponse[]>('/employees/lookup', params ? { params } : undefined),
  // GET /api/v1/employees | KHỚP BE | UC-SA-06, AC-04
  // Also: role=SALES&status=ACTIVE for the Accountant (Reassign Sales in Charge, AC-04); linkedUser stays null for that caller.
  getEmployees: async (filter: EmployeeFilter): Promise<PageResponse<EmployeeResponse>> => {
    if (mocked()) return http.get<PageResponse<EmployeeResponse>>('/employees', { params: filter })
    const page = await http.get<PageResponse<EmployeeDto>>('/employees', { params: toEmployeeQuery(filter) })
    return toEmployeePage(page)
  },
  // GET /api/v1/employees/{id} | KHỚP BE | UC-SA-06
  getEmployee: async (id: number): Promise<EmployeeResponse> =>
    toEmployee(await http.get<EmployeeDto>(`/employees/${id}`)),
  // POST /api/v1/employees | KHỚP BE | UC-SA-06
  createEmployee: async (body: SaveEmployeeRequest): Promise<EmployeeResponse> => {
    if (mocked()) return http.post<EmployeeResponse, SaveEmployeeRequest>('/employees', body)
    const saved = await http.post<EmployeeDto>('/employees', toSaveEmployeeBody(body, body.employeeCode ?? ''))
    return toEmployee(saved)
  },
  // PUT /api/v1/employees/{id} | KHỚP BE | UC-SA-06
  updateEmployee: async (id: number, body: SaveEmployeeRequest): Promise<EmployeeResponse> => {
    if (mocked()) return http.put<EmployeeResponse, SaveEmployeeRequest>(`/employees/${id}`, body)
    const code = body.employeeCode || (await accountApi.getEmployee(id)).employeeCode
    const saved = await http.put<EmployeeDto>(`/employees/${id}`, toSaveEmployeeBody(body, code))
    return toEmployee(saved)
  },
}
