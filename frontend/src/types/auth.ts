import type { Role } from '@/constants/permissions'
export type { Role }

export interface AuthUser {
  id: number
  username: string
  fullName: string
  avatarUrl?: string
  roles: Role[]
  dealerId?: number | null
  branchId?: number | null
  employeeId?: number | null
  mustChangePassword?: boolean
}
/** Backend LoginRequest. */
export interface LoginRequest { login: string; password: string }
/** Backend PinLoginRequest. */
export interface PinLoginRequest { employeeCode: string; pin: string }
/** Flat backend AuthResponse shared by both login endpoints. */
export interface AuthResponse {
  accessToken: string
  tokenType: string
  expiresIn: number
  userId: number
  userName: string
  fullName: string
  avatarUrl?: string
  roles: string[]
  dealerId: number | null
  branchId: number | null
  employeeId: number | null
  mustChangePassword?: boolean
}
/** Frontend session model, adapted from AuthResponse in the API module. */
export interface LoginResponse {
  accessToken: string
  tokenType: string
  expiresIn: number
  user: AuthUser
}
export interface AuthContextValue {
  user: AuthUser | null
  isAuthenticated: boolean
  sessionExpired: boolean
  dismissSessionExpired: () => void
  login: (response: LoginResponse) => void
  logout: () => void
  updateDisplayName: (name: string, avatarUrl?: string) => void
}
