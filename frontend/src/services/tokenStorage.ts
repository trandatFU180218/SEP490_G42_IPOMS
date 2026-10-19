import { STORAGE_KEYS } from '@/constants/config'
import type { AuthUser } from '@/types/auth'

// localStorage can throw (private mode, blocked storage); auth then lasts only for the tab session.
function read(key: string): string | null {
  try {
    return localStorage.getItem(key)
  } catch {
    return null
  }
}

function write(key: string, value: string | null) {
  try {
    if (value === null) localStorage.removeItem(key)
    else localStorage.setItem(key, value)
  } catch {
    // ignore
  }
}

export const tokenStorage = {
  getToken: () => read(STORAGE_KEYS.ACCESS_TOKEN),

  getUser(): AuthUser | null {
    const raw = read(STORAGE_KEYS.AUTH_USER)
    if (!raw) return null
    try {
      return JSON.parse(raw) as AuthUser
    } catch {
      return null
    }
  },

  save(token: string, user: AuthUser) {
    write(STORAGE_KEYS.ACCESS_TOKEN, token)
    write(STORAGE_KEYS.AUTH_USER, JSON.stringify(user))
  },

  clear() {
    write(STORAGE_KEYS.ACCESS_TOKEN, null)
    write(STORAGE_KEYS.AUTH_USER, null)
  },
}
