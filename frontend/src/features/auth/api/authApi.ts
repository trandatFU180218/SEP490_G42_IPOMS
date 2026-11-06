import { http, ApiError } from '@/services/apiClient'
import { IS_MOCK_MODE } from '@/constants/config'
import type { AuthResponse, LoginRequest, LoginResponse, PinLoginRequest, Role } from '@/types/auth'

function toSession(response: AuthResponse): LoginResponse {
  return {
    accessToken: response.accessToken,
    tokenType: response.tokenType,
    expiresIn: response.expiresIn,
    user: {
      id: response.userId,
      username: response.userName,
      fullName: response.fullName,
      roles: response.roles as Role[],
      dealerId: response.dealerId,
      branchId: response.branchId,
      employeeId: response.employeeId,
    },
  }
}

// No recovery HTTP endpoint exists yet. Development recovery never falls through to backend.
async function recovery() {
  if (import.meta.env.DEV && IS_MOCK_MODE) return (await import('@/services/mock/mockRecovery')).mockRecovery
  throw new ApiError('Password recovery is not available yet.', 501, 'RECOVERY_UNAVAILABLE')
}

export const authApi = {
  async requestPasswordReset(email: string): Promise<void> { (await recovery()).request(email.trim()) },
  async validateResetToken(token: string): Promise<boolean> { return (await recovery()).valid(token) },
  async resetPassword(token: string, password: string): Promise<void> { (await recovery()).reset(token, password) },
  async login(body: LoginRequest): Promise<LoginResponse> {
    return toSession(await http.post<AuthResponse, LoginRequest>('/auth/login', body))
  },
  async employeeLogin(body: PinLoginRequest): Promise<LoginResponse> {
    return toSession(await http.post<AuthResponse, PinLoginRequest>('/auth/pin-login', body))
  },
}
