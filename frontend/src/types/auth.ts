import type { Role } from '@/constants/permissions'

export type { Role }

export interface AuthUser {
  id: number
  username: string
  fullName: string
  roles: Role[]
  /** Set only for dealer accounts. */
  dealerId?: number | null
}

export interface LoginRequest {
  username: string
  password: string
}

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
