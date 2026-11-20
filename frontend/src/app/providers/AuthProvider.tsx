import { useQueryClient } from '@tanstack/react-query'
import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import { AuthContext } from '@/hooks/useAuth'
import { AUTH_EXPIRED_EVENT } from '@/services/apiClient'
import { tokenStorage } from '@/services/tokenStorage'
import { STORAGE_KEYS } from '@/constants/config'
import type { AuthContextValue, AuthUser, LoginResponse } from '@/types/auth'
import { rememberLoginMode } from '@/services/loginPreference'
import { isDealerAccount } from '@/constants/permissions'
import { authApi } from '@/domains/auth/api/authApi'

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient()
  const [initial] = useState(() => {
    const savedUser = tokenStorage.getUser(); const token = tokenStorage.getToken()
    return { user: token ? savedUser : null, token, expiresAt: tokenStorage.getExpiresAt(), expired: !!savedUser && !token }
  })
  const [user, setUser] = useState<AuthUser | null>(initial.user)
  const [expiresAt, setExpiresAt] = useState(initial.expiresAt)
  const [sessionExpired, setSessionExpired] = useState(initial.expired)
  const activeToken = useRef(initial.token)
  const clearSession = useCallback(() => {
    activeToken.current = null; tokenStorage.clear(); queryClient.clear(); setUser(null); setExpiresAt(0)
  }, [queryClient])
  const logout = useCallback(() => {
    void authApi.logout().catch(() => undefined)
    clearSession()
    setSessionExpired(false)
  }, [clearSession])
  const expireSession = useCallback(() => {
    if (!activeToken.current) return
    clearSession(); setSessionExpired(true)
  }, [clearSession])
  const dismissSessionExpired = useCallback(() => setSessionExpired(false), [])
  const login = useCallback((response: LoginResponse) => {
    rememberLoginMode(!isDealerAccount(response.user.roles))
    queryClient.clear(); activeToken.current = response.accessToken; setSessionExpired(false)
    tokenStorage.save(response.accessToken, response.user, response.expiresIn)
    setExpiresAt(Date.now() + response.expiresIn * 1000); setUser(response.user)
  }, [queryClient])
  useEffect(() => {
    const rejected = (event: Event) => {
      const token = (event as CustomEvent<{ token?: string }>).detail?.token
      if (!token || token === activeToken.current) expireSession()
    }
    const sync = (event: StorageEvent) => {
      if (event.key && !Object.values(STORAGE_KEYS).some(key => key === event.key)) return
      const token = tokenStorage.getToken()
      if (!token) { if (activeToken.current && expiresAt <= Date.now()) expireSession(); else logout(); return }
      activeToken.current = token; setUser(tokenStorage.getUser()); setExpiresAt(tokenStorage.getExpiresAt()); queryClient.clear()
    }
    window.addEventListener(AUTH_EXPIRED_EVENT, rejected); window.addEventListener('storage', sync)
    return () => { window.removeEventListener(AUTH_EXPIRED_EVENT, rejected); window.removeEventListener('storage', sync) }
  }, [expireSession, logout, queryClient, expiresAt])
  useEffect(() => {
    if (!user) return
    const timer = setTimeout(expireSession, Math.min(Math.max(expiresAt - Date.now(), 0), 2147483647))
    const visible = () => { if (document.visibilityState === 'visible' && expiresAt <= Date.now()) expireSession() }
    document.addEventListener('visibilitychange', visible)
    return () => { clearTimeout(timer); document.removeEventListener('visibilitychange', visible) }
  }, [user, expiresAt, expireSession])
  const updateDisplayName = useCallback((name: string, avatarUrl?: string) => {
    if (!tokenStorage.getToken()) { expireSession(); return }
    tokenStorage.updateDisplayName(name, avatarUrl)
    setUser(current => current ? { ...current, fullName: name, avatarUrl } : null)
  }, [expireSession])
  const value = useMemo<AuthContextValue>(() => ({ user, isAuthenticated: user !== null, login, logout, updateDisplayName, sessionExpired, dismissSessionExpired }), [user, login, logout, updateDisplayName, sessionExpired, dismissSessionExpired])
  return <AuthContext value={value}>{children}</AuthContext>
}
