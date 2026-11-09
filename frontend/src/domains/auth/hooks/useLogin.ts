import { useMutation } from '@tanstack/react-query'
import type { ApiError } from '@/services/apiClient'
import type { LoginRequest, LoginResponse } from '@/types/auth'
import { authApi } from '../api/authApi'

export function useLogin() {
  return useMutation<LoginResponse, ApiError, LoginRequest>({
    mutationFn: authApi.login,
  })
}
