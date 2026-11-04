import { http } from '@/services/apiClient'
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

export const authApi = {
  async login(body: LoginRequest): Promise<LoginResponse> {
    return toSession(await http.post<AuthResponse, LoginRequest>('/auth/login', body))
  },
  async employeeLogin(body: PinLoginRequest): Promise<LoginResponse> {
    return toSession(await http.post<AuthResponse, PinLoginRequest>('/auth/pin-login', body))
  },
}
