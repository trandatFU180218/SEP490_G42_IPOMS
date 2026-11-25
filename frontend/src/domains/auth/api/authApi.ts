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

/** PersonalProfileResponse of the BE (develop ecb45be). The id, avatar and dealer / branch ids come from the session. */
interface PersonalProfileDto {
  fullName: string; username: string; email: string | null; phone: string | null; roles: string[]
  employeeCode: string | null; department: string | null
  organizationName: string | null; organizationCode: string | null; organizationAddress: string | null; version: number
}
function toProfile(dto: PersonalProfileDto): PersonalProfile {
  const user = tokenStorage.getUser()
  return { id: user?.id ?? 0, fullName: dto.fullName, username: dto.username, email: dto.email ?? '', phone: dto.phone ?? '', avatarUrl: user?.avatarUrl ?? '',
    employeeCode: dto.employeeCode ?? '', dealerId: user?.dealerId ?? null, branchId: user?.branchId ?? null, roles: dto.roles, version: dto.version,
    department: dto.department, organizationName: dto.organizationName, organizationCode: dto.organizationCode, organizationAddress: dto.organizationAddress }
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
  // GET /api/v1/auth/profile | KHỚP BE (develop ecb45be: PersonalProfileResponse) | UC-AU-04
  async getPersonalProfile(): Promise<PersonalProfile> {
    if (import.meta.env.DEV && isMockedDomain('auth')) return (await profiles()).get()
    return toProfile(await http.get<PersonalProfileDto>('/auth/profile'))
  },
  // PATCH /api/v1/auth/profile | KHỚP BE (develop e8f908d: {phone, version}; GBR-AU-02 chỉ sửa SĐT) | UC-AU-05
  async savePersonalProfile(value: ProfileChanges): Promise<PersonalProfile> {
    if (import.meta.env.DEV && isMockedDomain('auth')) return (await profiles()).save(value)
    return toProfile(await http.patch<PersonalProfileDto, ProfileChanges>('/auth/profile', value))
  },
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
