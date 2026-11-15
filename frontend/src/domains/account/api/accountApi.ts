import { http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type {
  AssignRolesRequest, CreateUserAccountRequest, CreatedUserAccountResponse, EmployeeFilter, EmployeeResponse, PermissionResponse, ResetPinResponse, RoleFilter,
  RoleResponse, SaveEmployeeRequest, SaveRoleRequest, UpdateUserAccountRequest, UserAccountFilter, UserAccountResponse,
} from '@/types/account'

/**
 * Internal accounts, roles and employees (System Admin, UC-SA-01…06; docs/api-catalog.md § account). Status changes are
 * action endpoints: the server checks eligibility and the last active System Admin (GBR-SA-02) before writing.
 */
export const accountApi = {
  getUsers: (filter: UserAccountFilter) => http.get<PageResponse<UserAccountResponse>>('/users', { params: filter }),
  createUser: (body: CreateUserAccountRequest) => http.post<CreatedUserAccountResponse, CreateUserAccountRequest>('/users', body),
  updateUser: (id: number, body: UpdateUserAccountRequest) => http.put<UserAccountResponse, UpdateUserAccountRequest>(`/users/${id}`, body),
  assignRoles: (id: number, body: AssignRolesRequest) => http.put<UserAccountResponse, AssignRolesRequest>(`/users/${id}/roles`, body),
  activateUser: (id: number, version: number) => http.post<UserAccountResponse>(`/users/${id}/activate`, { version }),
  deactivateUser: (id: number, version: number) => http.post<UserAccountResponse>(`/users/${id}/deactivate`, { version }),
  /** GBR-SA-04: temporary password to the verified e-mail, must change at next sign-in; sessions end. */
  resetPassword: (id: number, version: number) => http.post<UserAccountResponse>(`/users/${id}/reset-password`, { version }),
  resetPin: (id: number, version: number) => http.post<ResetPinResponse>(`/users/${id}/reset-pin`, { version }),

  getRoles: (filter: RoleFilter) => http.get<PageResponse<RoleResponse>>('/roles', { params: filter }),
  createRole: (body: SaveRoleRequest) => http.post<RoleResponse, SaveRoleRequest>('/roles', body),
  updateRole: (id: number, body: SaveRoleRequest) => http.put<RoleResponse, SaveRoleRequest>(`/roles/${id}`, body),
  /** Soft delete; only a custom role without any account (inactive ones included). */
  deleteRole: (id: number) => http.delete<null>(`/roles/${id}`),
  getPermissions: () => http.get<PermissionResponse[]>('/permissions'),

  /** Same endpoint as the production employee picker (defectApi.getProductionEmployees), with the admin filters. */
  getEmployees: (filter: EmployeeFilter) => http.get<PageResponse<EmployeeResponse>>('/employees', { params: filter }),
  createEmployee: (body: SaveEmployeeRequest) => http.post<EmployeeResponse, SaveEmployeeRequest>('/employees', body),
  updateEmployee: (id: number, body: SaveEmployeeRequest) => http.put<EmployeeResponse, SaveEmployeeRequest>(`/employees/${id}`, body),
}
