import { useMutation } from '@tanstack/react-query'
import { useAuth } from '@/hooks/useAuth'
import { ApiError } from '@/services/apiClient'
import type { LoginRequest, LoginResponse } from '@/types/auth'
import { authApi } from '../api/authApi'
import { PIN_ONLY_ROLES, WORKER_PIN_ONLY } from '../constants/authPolicy'

export function useLogin() {
  const { login } = useAuth()
  return useMutation<LoginResponse, ApiError, LoginRequest>({
    mutationFn: async request => {
      const response = await authApi.login(request)
      // PENDING: chờ DN chốt – xem authPolicy.ts (WORKER_PIN_ONLY)
      if (WORKER_PIN_ONLY && response.user.roles.some(role => PIN_ONLY_ROLES.includes(role))) {
        throw new ApiError('Worker accounts sign in at the station with employee code and PIN.', 403, 'PIN_LOGIN_REQUIRED')
      }
      return response
    },
    onSuccess: login,
  })
}
