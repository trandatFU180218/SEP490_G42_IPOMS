import { useMutation } from '@tanstack/react-query'
import { useAuth } from '@/hooks/useAuth'
import type { ApiError } from '@/services/apiClient'
import type { LoginResponse, PinLoginRequest } from '@/types/auth'
import { authApi } from '../api/authApi'

export function useEmployeeLogin() {
  const { login } = useAuth()
  return useMutation<LoginResponse, ApiError, PinLoginRequest>({ mutationFn: authApi.employeeLogin, onSuccess: login })
}
