import { useMutation } from '@tanstack/react-query'
import { LOCAL_AUTH } from '@/constants/authFlow'
import { useAuth } from '@/hooks/useAuth'
import type { LoginResponse } from '@/types/auth'
import { ApiError } from '@/services/apiClient'
import { localAuthRepository } from '../data/localAuthRepository'

function requireLocal() { if (!LOCAL_AUTH) throw new ApiError('AUTH_SERVICE_UNAVAILABLE', 503, 'AUTH_SERVICE_UNAVAILABLE') }
export function useEmployeeLogin() {
  const { login } = useAuth()
  return useMutation<LoginResponse, ApiError, { code: string; pin: string }>({ mutationFn: (body: { code: string; pin: string }) => { requireLocal(); return localAuthRepository.employeeLogin(body) }, onSuccess: login })
}
export function useRequestPasswordReset() {
  return useMutation({ mutationFn: (email: string) => { requireLocal(); return localAuthRepository.requestReset(email) } })
}
export function useResetPassword() {
  return useMutation({ mutationFn: (body: { token: string; password: string }) => { requireLocal(); return localAuthRepository.resetPassword(body) } })
}
