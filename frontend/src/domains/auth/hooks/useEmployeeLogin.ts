import { useMutation } from '@tanstack/react-query'
import type { ApiError } from '@/services/apiClient'
import type { LoginResponse, PinLoginRequest } from '@/types/auth'
import { authApi } from '../api/authApi'

export function useEmployeeLogin() {
  return useMutation<LoginResponse, ApiError, PinLoginRequest>({ mutationFn: authApi.employeeLogin })
}
