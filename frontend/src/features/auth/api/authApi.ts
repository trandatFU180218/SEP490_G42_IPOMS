import { LOCAL_AUTH } from '@/constants/authFlow'
import { localAuthRepository } from '../data/localAuthRepository'
import { ApiError, http } from '@/services/apiClient'
import type { AuthUser, LoginRequest, LoginResponse } from '@/types/auth'

export const authApi = {
  async login(body: LoginRequest): Promise<LoginResponse> {
    const response = LOCAL_AUTH ? await localAuthRepository.login(body) : await http.post<LoginResponse, LoginRequest>('/auth/login', body)
    if (!response.user.roles.includes('DEALER')) throw new ApiError('DEALER_ONLY', 403, 'DEALER_ONLY')
    return response
  },
  me: () => LOCAL_AUTH ? localAuthRepository.me() : http.get<AuthUser>('/auth/me'),
}
