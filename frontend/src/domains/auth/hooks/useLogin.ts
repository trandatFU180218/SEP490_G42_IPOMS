import { useMutation } from '@tanstack/react-query'
import { useAuth } from '@/hooks/useAuth'
import type { ApiError } from '@/services/apiClient'
import type { LoginRequest, LoginResponse } from '@/types/auth'
import { authApi } from '../api/authApi'

export function useLogin() {
  const { login } = useAuth()
  return useMutation<LoginResponse, ApiError, LoginRequest>({
    mutationFn: authApi.login,
    onSuccess: login,
  })
}
