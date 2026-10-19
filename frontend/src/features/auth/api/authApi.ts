import { http } from '@/services/apiClient'
import type { AuthUser, LoginRequest, LoginResponse } from '@/types/auth'

export const authApi = {
  login: (body: LoginRequest) => http.post<LoginResponse, LoginRequest>('/auth/login', body),
  me: () => http.get<AuthUser>('/auth/me'),
}
