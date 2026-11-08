import { useMutation, useQuery } from '@tanstack/react-query'
import { authApi } from '../api/authApi'

export function useForgotPassword() {
  return useMutation({ mutationFn: (email: string) => authApi.requestPasswordReset(email) })
}
export function useResetToken(token: string) {
  return useQuery({ queryKey: ['auth', 'reset-token', token], queryFn: () => authApi.validateResetToken(token),
    enabled: !!token, retry: false, staleTime: 0, gcTime: 0 })
}
export function useResetPassword() {
  return useMutation({ mutationFn: ({ token, password }: { token: string; password: string }) => authApi.resetPassword(token, password) })
}
