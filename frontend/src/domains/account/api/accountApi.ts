import { http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type {
  AssignRolesRequest, CreateUserAccountRequest, CreatedUserAccountResponse, EmployeeFilter, EmployeeResponse, PermissionResponse, ResetPinResponse, RoleFilter,
  RoleResponse, SaveEmployeeRequest, SaveRoleRequest, UpdateUserAccountRequest, UserAccountFilter, UserAccountResponse,
} from '@/types/account'
import { toEmployeePage, toEmployeeQuery, type EmployeeDto } from '../mappers/employeeMapper'
import { isMockedDomain } from '@/constants/config'

type UserAccountDto = Omit<UserAccountResponse, 'employee' | 'fullName' | 'lastLoginAt'> & {
  employeeId: number | null
  employeeCode: string | null
  employeeName: string | null
}

function toUserAccount(dto: UserAccountDto): UserAccountResponse {
  return { ...dto, fullName: dto.employeeName ?? dto.username, lastLoginAt: null,
    employee: dto.employeeId == null ? null : {
      id: dto.employeeId, employeeCode: dto.employeeCode ?? '', fullName: dto.employeeName ?? '', department: '',
    } }
}

/**
 * Internal accounts, roles and employees (System Admin, UC-SA-01…06; docs/api-catalog.md § account). Status changes are
 * action endpoints: the server checks eligibility and the last active System Admin (GBR-SA-02) before writing.
 */
export const accountApi = {
  // GET /api/v1/users | BE THIẾU FIELD: department, lastLoginAt | UC-SA-02
  getUsers: async (filter: UserAccountFilter) => {
    if (isMockedDomain('account')) return http.get<PageResponse<UserAccountResponse>>('/users', { params: filter })
    const page = await http.get<PageResponse<UserAccountDto>>('/users', { params: filter })
    return { ...page, content: page.content.map(toUserAccount) }
  },
  // POST /api/v1/users | KHỚP BE | UC-SA-02
  createUser: async (body: CreateUserAccountRequest): Promise<CreatedUserAccountResponse> => {
    if (isMockedDomain('account')) return http.post<CreatedUserAccountResponse>('/users', body)
    const { account, pin } = await http.post<{ account: UserAccountDto; pin: string }>('/users', body)
    return { ...toUserAccount(account), pin }
  },
  // PUT /api/v1/users/{id} | BE-MISSING | UC-SA-02
  updateUser: (id: number, body: UpdateUserAccountRequest) => http.put<UserAccountResponse, UpdateUserAccountRequest>(`/users/${id}`, body),
  // PUT /api/v1/users/{id}/roles | BE-MISSING | UC-SA-03, GBR-SA-02
  assignRoles: (id: number, body: AssignRolesRequest) => http.put<UserAccountResponse, AssignRolesRequest>(`/users/${id}/roles`, body),
  // POST /api/v1/users/{id}/activate | BE-MISSING | UC-SA-02, UC-SA-03, GBR-SA-02 (theo resource)
  activateUser: (id: number, version: number) => http.post<UserAccountResponse>(`/users/${id}/activate`, { version }),
  // POST /api/v1/users/{id}/deactivate | BE-MISSING | UC-SA-02, UC-SA-03, GBR-SA-02 (theo resource)
  deactivateUser: (id: number, version: number) => http.post<UserAccountResponse>(`/users/${id}/deactivate`, { version }),
  // POST /api/v1/users/{id}/reset-password | BE-MISSING | UC-SA-05, GBR-SA-04
  /** GBR-SA-04: temporary password to the verified e-mail, must change at next sign-in; sessions end. */
  resetPassword: (id: number, version: number) => http.post<UserAccountResponse>(`/users/${id}/reset-password`, { version }),
  // POST /api/v1/users/{id}/reset-pin | KHỚP BE | UC-SA-05
  resetPin: (id: number, version: number) => http.post<ResetPinResponse>(`/users/${id}/reset-pin`, { version }),

  // GET /api/v1/roles | BE-MISSING | UC-SA-01
  getRoles: (filter: RoleFilter) => http.get<PageResponse<RoleResponse>>('/roles', { params: filter }),
  // POST /api/v1/roles | BE-MISSING | UC-SA-01
  createRole: (body: SaveRoleRequest) => http.post<RoleResponse, SaveRoleRequest>('/roles', body),
  // PUT /api/v1/roles/{id} | BE-MISSING | UC-SA-01
  updateRole: (id: number, body: SaveRoleRequest) => http.put<RoleResponse, SaveRoleRequest>(`/roles/${id}`, body),
  // TODO(CHECK): DB V11 seeds 10 fixed roles; proposal: no delete (docs/be-missing-for-review.md § D).
  // DELETE /api/v1/roles/{id} | BE-MISSING | UC-SA-01
  /** Soft delete; only a custom role without any account (inactive ones included). */
  deleteRole: (id: number) => http.delete<null>(`/roles/${id}`),
  // GET /api/v1/permissions | BE-MISSING | UC-SA-01
  getPermissions: () => http.get<PermissionResponse[]>('/permissions'),

  // GET /api/v1/employees | BE THIẾU FIELD: linkedUser; filter role, keyword, position; phân trang (BE trả mọi nhân viên) | UC-SA-06
  /** Same endpoint as the production employee picker (quality employeeMapper), with the admin filters. */
  // Also: role=SALES&status=ACTIVE for the Accountant (Reassign Sales in Charge, AC-04).
  /** TODO(BE-BUSINESS): the BE checks no role (develop 634b9c8): every signed-in user reads the employee list. */
  getEmployees: async (filter: EmployeeFilter): Promise<PageResponse<EmployeeResponse>> => {
    const page = await http.get<PageResponse<EmployeeDto>>('/employees', { params: toEmployeeQuery(filter) })
    return toEmployeePage(page.content, filter)
  },
  // POST /api/v1/employees | BE-MISSING | UC-SA-06
  createEmployee: (body: SaveEmployeeRequest) => http.post<EmployeeResponse, SaveEmployeeRequest>('/employees', body),
  // PUT /api/v1/employees/{id} | BE-MISSING | UC-SA-06 (theo resource)
  updateEmployee: (id: number, body: SaveEmployeeRequest) => http.put<EmployeeResponse, SaveEmployeeRequest>(`/employees/${id}`, body),
}
