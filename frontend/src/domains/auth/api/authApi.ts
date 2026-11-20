import { http, ApiError } from '@/services/apiClient'
import { tokenStorage } from '@/services/tokenStorage'
import type { PersonalProfile, ProfileChanges } from '@/types/profile'
import { isMockedDomain } from '@/constants/config'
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
      avatarUrl: response.avatarUrl,
      roles: response.roles as Role[],
      dealerId: response.dealerId,
      branchId: response.branchId,
      employeeId: response.employeeId,
      mustChangePassword: response.mustChangePassword,
    },
  }
}

// No recovery HTTP endpoint exists yet. Development recovery never falls through to backend.
async function recovery() {
  if (import.meta.env.DEV && isMockedDomain('auth')) return (await import('@/services/mock/mockRecovery')).mockRecovery
  throw new ApiError('Password recovery is not available yet.', 501, 'RECOVERY_UNAVAILABLE')
}

async function profiles() {
  if (import.meta.env.DEV && isMockedDomain('auth')) return (await import('@/services/mock/mockProfile')).mockProfile
  throw new ApiError('Profile editing is not available.', 501, 'PROFILE_UNAVAILABLE')
}

export const authApi = {
  // - (no HTTP) | BE-MISSING | UC-AU, GBR-AU-01, auth_event
  async getPersonalProfile(): Promise<PersonalProfile> {
    if (import.meta.env.DEV && isMockedDomain('auth')) return (await profiles()).get()
    const user = tokenStorage.getToken() ? tokenStorage.getUser() : null
    if (!user) throw new ApiError('Session expired.', 401, 'PROFILE_SESSION')
    return { id: user.id, fullName: user.fullName ?? '', username: user.username ?? '', email: '', phone: '', avatarUrl: '',
      employeeCode: '', roles: user.roles, dealerId: user.dealerId ?? null, branchId: user.branchId ?? null, version: 0 }
  },
  // - (no HTTP) | BE-MISSING | UC-AU, GBR-AU-01, auth_event
  async savePersonalProfile(value: ProfileChanges): Promise<PersonalProfile> { return (await profiles()).save(value) },
  // POST /api/v1/auth/change-password | KHỚP BE | UC-AU-01
  async changeOwnPassword(current: string, next: string): Promise<void> {
    if (isMockedDomain('auth')) { (await profiles()).changePassword(current, next); return }
    await http.post('/auth/change-password', { currentPassword: current, newPassword: next })
  },
  // POST /api/v1/auth/logout | KHỚP BE | UC-AU
  async logout(): Promise<void> {
    const token = tokenStorage.getToken()
    if (!isMockedDomain('auth') && token) {
      await http.post('/auth/logout', undefined, { headers: { Authorization: `Bearer ${token}` } })
    }
  },
  // - (no HTTP) | BE-MISSING | UC-AU, GBR-AU-01, auth_event
  async requestPasswordReset(email: string): Promise<void> { (await recovery()).request(email.trim()) },
  // - (no HTTP) | BE-MISSING | UC-AU, GBR-AU-01, auth_event
  async validateResetToken(token: string): Promise<boolean> { return (await recovery()).valid(token) },
  // - (no HTTP) | BE-MISSING | UC-AU, GBR-AU-01, auth_event
  async resetPassword(token: string, password: string): Promise<void> { (await recovery()).reset(token, password) },
  // POST /api/v1/auth/login | KHỚP BE | UC-AU-01
  async login(body: LoginRequest): Promise<LoginResponse> {
    return toSession(await http.post<AuthResponse, LoginRequest>('/auth/login', body))
  },
  // POST /api/v1/auth/pin-login | KHỚP BE | UC-AU-01, GBR-WK-02
  async employeeLogin(body: PinLoginRequest): Promise<LoginResponse> {
    return toSession(await http.post<AuthResponse, PinLoginRequest>('/auth/pin-login', body))
  },
}
