import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type {
  AssignRolesRequest, CreateUserAccountRequest, EmployeeFilter, RoleFilter, SaveEmployeeRequest, SaveRoleRequest, UpdateUserAccountRequest, UserAccountFilter,
} from '@/types/account'
import { accountApi } from '../api/accountApi'

/** Accounts, roles and employees of the System Admin (UC-SA-01…06). Every change refreshes the whole group. */
export function useUserAccounts(filter: UserAccountFilter) {
  return useQuery({ queryKey: QUERY_KEYS.account.users(filter), queryFn: () => accountApi.getUsers(filter), placeholderData: keepPreviousData })
}
export function useUserAccount(id: number | null) {
  return useQuery({ queryKey: QUERY_KEYS.account.user(id ?? 0), queryFn: () => accountApi.getUser(id ?? 0), enabled: !!id })
}
/**
 * One employee (Employee detail). TODO(BE): no GET /employees/{id}; read from the list endpoint (≤ 1000 rows, as the
 * update already does) and pick the row.
 */
export function useEmployee(id: number | null) {
  return useQuery({ queryKey: QUERY_KEYS.account.employees(ALL_EMPLOYEES), queryFn: () => accountApi.getEmployees(ALL_EMPLOYEES), enabled: !!id,
    select: page => page.content.find(row => row.id === id) ?? null })
}
const ALL_EMPLOYEES = { page: 0, size: 1000 }
export function useRoles(filter: RoleFilter = { page: 0, size: 100 }) {
  return useQuery({ queryKey: QUERY_KEYS.account.roles(filter), queryFn: () => accountApi.getRoles(filter), placeholderData: keepPreviousData })
}
export function usePermissions() {
  return useQuery({ queryKey: QUERY_KEYS.account.permissions, queryFn: accountApi.getPermissions, staleTime: 30 * 60_000 })
}
export function useEmployees(filter: EmployeeFilter) {
  return useQuery({ queryKey: QUERY_KEYS.account.employees(filter), queryFn: () => accountApi.getEmployees(filter), placeholderData: keepPreviousData })
}

function useInvalidate() {
  const client = useQueryClient()
  // The production employee picker reads GET /employees/lookup?department=PRODUCTION.
  return () => Promise.all([client.invalidateQueries({ queryKey: QUERY_KEYS.account.all }), client.invalidateQueries({ queryKey: QUERY_KEYS.quality.productionEmployees })])
}

export function useCreateUser() {
  const invalidate = useInvalidate()
  return useMutation({ mutationFn: (body: CreateUserAccountRequest) => accountApi.createUser(body), onSuccess: invalidate })
}
export function useUpdateUser() {
  const invalidate = useInvalidate()
  return useMutation({ mutationFn: ({ id, body }: { id: number; body: UpdateUserAccountRequest }) => accountApi.updateUser(id, body), onSuccess: invalidate })
}
export function useAssignRoles() {
  const invalidate = useInvalidate()
  return useMutation({ mutationFn: ({ id, body }: { id: number; body: AssignRolesRequest }) => accountApi.assignRoles(id, body), onSuccess: invalidate })
}
export type AccountAction = 'activate' | 'deactivate' | 'reset-password'
export function useAccountAction() {
  const invalidate = useInvalidate()
  return useMutation({
    mutationFn: ({ id, version, action }: { id: number; version: number; action: AccountAction }) =>
      action === 'activate' ? accountApi.activateUser(id, version) : action === 'deactivate' ? accountApi.deactivateUser(id, version) : accountApi.resetPassword(id, version),
    onSuccess: invalidate,
  })
}
export function useResetPin() {
  const invalidate = useInvalidate()
  return useMutation({ mutationFn: ({ id, version }: { id: number; version: number }) => accountApi.resetPin(id, version), onSuccess: invalidate })
}
export function useSaveRole() {
  const invalidate = useInvalidate()
  return useMutation({ mutationFn: ({ id, body }: { id?: number; body: SaveRoleRequest }) => (id ? accountApi.updateRole(id, body) : accountApi.createRole(body)), onSuccess: invalidate })
}
export function useDeleteRole() {
  const invalidate = useInvalidate()
  return useMutation({ mutationFn: (id: number) => accountApi.deleteRole(id), onSuccess: invalidate })
}
export function useSaveEmployee() {
  const invalidate = useInvalidate()
  return useMutation({ mutationFn: ({ id, body }: { id?: number; body: SaveEmployeeRequest }) => (id ? accountApi.updateEmployee(id, body) : accountApi.createEmployee(body)), onSuccess: invalidate })
}
