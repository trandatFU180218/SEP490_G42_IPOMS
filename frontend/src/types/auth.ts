import type { Role } from '@/constants/permissions'
export type { Role }

export interface AuthUser {
  id: number
  username: string
  fullName: string
  roles: Role[]
  dealerId?: number | null
  branchId?: number | null
  employeeId?: number | null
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
  roles: string[]
  dealerId: number | null
  branchId: number | null
  employeeId: number | null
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
  login: (response: LoginResponse) => void
  logout: () => void
}
