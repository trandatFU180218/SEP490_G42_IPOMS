import { STORAGE_KEYS } from '@/constants/config'
import type { AuthUser } from '@/types/auth'

const EXPIRY_KEY = STORAGE_KEYS.ACCESS_TOKEN_EXPIRES_AT
function read(key: string): string | null {
  try { return localStorage.getItem(key) } catch { return null }
}
function write(key: string, value: string | null) {
  try { if (value === null) localStorage.removeItem(key); else localStorage.setItem(key, value) } catch { /* Storage is optional. */ }
}
function clear() {
  for (const key of [STORAGE_KEYS.ACCESS_TOKEN, STORAGE_KEYS.AUTH_USER, EXPIRY_KEY]) write(key, null)
}
function expiresAt(): number { return Number(read(EXPIRY_KEY) ?? 0) }

export const tokenStorage = {
  getToken(): string | null {
    // Remove the retired JSON account database from earlier UI-only implementations.
    write('ipoms.authDatabase.v1', null)
    const token = read(STORAGE_KEYS.ACCESS_TOKEN)
    if (!token) return null
    if (token.split('.').length !== 3 || !Number.isFinite(expiresAt()) || expiresAt() <= Date.now()) { clear(); return null }
    return token
  },
  getExpiresAt: expiresAt,
  getUser(): AuthUser | null {
    const raw = read(STORAGE_KEYS.AUTH_USER)
    if (!raw) return null
    try { return JSON.parse(raw) as AuthUser } catch { return null }
  },
  save(token: string, user: AuthUser, expiresIn: number) {
    write(STORAGE_KEYS.ACCESS_TOKEN, token)
    write(STORAGE_KEYS.AUTH_USER, JSON.stringify(user))
    write(EXPIRY_KEY, String(Date.now() + expiresIn * 1000))
  },
  updateDisplayName(name: string, avatarUrl?: string) {
    const user = this.getUser()
    if (this.getToken() && user) write(STORAGE_KEYS.AUTH_USER, JSON.stringify({ ...user, fullName: name, avatarUrl }))
  },
  clear,
}
