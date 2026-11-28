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
    // The BE clears the refresh cookie after a password change (develop 9f4d54b).
    await http.post('/auth/change-password', { currentPassword: current, newPassword: next }, { withCredentials: true })
  },
  // POST /api/v1/auth/logout | KHỚP BE | UC-AU
  async logout(): Promise<void> {
    const token = tokenStorage.getToken()
    if (!isMockedDomain('auth') && token) {
      await http.post('/auth/logout', undefined, { headers: { Authorization: `Bearer ${token}` }, withCredentials: true })
    }
  },
  // ---- Forgotten password by e-mail link (nhóm khôi phục 26/11; Report 3 backlog "Reset Password (e-mail link)", chưa có UC).
  // Only Dealer / Branch accounts; staff ask the System Admin (UC-SA-05). Paths proposed by FE; mockDomains BE_MISSING keeps them on the mock.
  // POST /api/v1/auth/password-reset/request | BE-MISSING | UC-AU (chưa có số) — public; same answer whether the e-mail exists or not
  async requestPasswordReset(email: string): Promise<void> { await http.post<null, { email: string }>('/auth/password-reset/request', { email: email.trim() }) },
  // GET /api/v1/auth/password-reset/validate?token= | BE-MISSING | UC-AU (chưa có số) — public; one-use link, expires (PENDING: 15 phút)
  async validateResetToken(token: string): Promise<boolean> {
    return (await http.get<{ valid: boolean }>('/auth/password-reset/validate', { params: { token } })).valid
  },
  // POST /api/v1/auth/password-reset/confirm | BE-MISSING | UC-AU (chưa có số) — public; 400 RESET_LINK_INVALID / RESET_PASSWORD_INVALID / RESET_PASSWORD_UNCHANGED
  async resetPassword(token: string, password: string): Promise<void> {
    await http.post<null, { token: string; newPassword: string }>('/auth/password-reset/confirm', { token, newPassword: password })
  },
  // POST /api/v1/auth/refresh | KHỚP BE (develop 9f4d54b: cookie httpOnly refresh_token, path /api/v1/auth; trả AuthResponse mới, đặt lại cookie) | UC-AU-01
  /** New access token from the refresh cookie (web sign-in only; a station PIN session has no cookie and fails → sign in again). */
  async refresh(): Promise<LoginResponse> {
    return toSession(await http.post<AuthResponse>('/auth/refresh', undefined, { withCredentials: true }))
  },
  // POST /api/v1/auth/login | KHỚP BE | UC-AU-01
  async login(body: LoginRequest): Promise<LoginResponse> {
    // withCredentials: the BE sets the httpOnly refresh_token cookie (develop 9f4d54b); needed when FE and BE are on different origins.
    return toSession(await http.post<AuthResponse, LoginRequest>('/auth/login', body, { withCredentials: true }))
  },
  // POST /api/v1/auth/pin-login | KHỚP BE | UC-AU-01, GBR-WK-02
  async employeeLogin(body: PinLoginRequest): Promise<LoginResponse> {
    return toSession(await http.post<AuthResponse, PinLoginRequest>('/auth/pin-login', body))
  },
}
