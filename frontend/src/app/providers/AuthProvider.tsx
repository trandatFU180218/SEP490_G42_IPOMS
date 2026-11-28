import { useQueryClient } from '@tanstack/react-query'
import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import { AuthContext } from '@/hooks/useAuth'
import { AUTH_EXPIRED_EVENT } from '@/services/apiClient'
import { tokenStorage } from '@/services/tokenStorage'
import { STORAGE_KEYS, isMockedDomain } from '@/constants/config'
import type { AuthContextValue, AuthUser, LoginResponse } from '@/types/auth'
import { rememberLoginMode } from '@/services/loginPreference'
import { isDealerAccount } from '@/constants/permissions'
import { authApi } from '@/domains/auth/api/authApi'

/** The session is renewed this long before the access token expires. */
const RENEW_BEFORE_MS = 60_000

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
  /**
   * Refresh token (BE develop 9f4d54b): a new access token from the httpOnly refresh cookie, without signing in again.
   * One request at a time; false when it fails (no cookie: station PIN session, revoked, expired) or in the auth mock.
   */
  const renewing = useRef<Promise<boolean> | null>(null)
  const renew = useCallback(() => {
    if (isMockedDomain('auth') || !activeToken.current) return Promise.resolve(false)
    renewing.current ??= authApi.refresh().then(session => {
      activeToken.current = session.accessToken
      tokenStorage.save(session.accessToken, session.user, session.expiresIn)
      setExpiresAt(Date.now() + session.expiresIn * 1000); setUser(session.user)
      return true
    }, () => false).finally(() => { renewing.current = null })
    return renewing.current
  }, [])
  const login = useCallback((response: LoginResponse) => {
    rememberLoginMode(!isDealerAccount(response.user.roles))
    queryClient.clear(); activeToken.current = response.accessToken; setSessionExpired(false)
    tokenStorage.save(response.accessToken, response.user, response.expiresIn)
    setExpiresAt(Date.now() + response.expiresIn * 1000); setUser(response.user)
  }, [queryClient])
  useEffect(() => {
    const rejected = (event: Event) => {
      const token = (event as CustomEvent<{ token?: string }>).detail?.token
      // An unexpected 401 of the current session: try the refresh cookie once before signing out.
      if (!token || token === activeToken.current) void renew().then(ok => { if (!ok) expireSession() })
    }
    const sync = (event: StorageEvent) => {
      if (event.key && !Object.values(STORAGE_KEYS).some(key => key === event.key)) return
      const token = tokenStorage.getToken()
      if (!token) { if (activeToken.current && expiresAt <= Date.now()) expireSession(); else logout(); return }
      activeToken.current = token; setUser(tokenStorage.getUser()); setExpiresAt(tokenStorage.getExpiresAt()); queryClient.clear()
    }
    window.addEventListener(AUTH_EXPIRED_EVENT, rejected); window.addEventListener('storage', sync)
    return () => { window.removeEventListener(AUTH_EXPIRED_EVENT, rejected); window.removeEventListener('storage', sync) }
  }, [expireSession, logout, queryClient, expiresAt, renew])
  useEffect(() => {
    if (!user) return
    const delay = (at: number) => Math.min(Math.max(at - Date.now(), 0), 2147483647)
    // Renew one minute before the access token expires; if renewing fails, the session still ends at expiresAt.
    const renewTimer = setTimeout(() => void renew(), delay(expiresAt - RENEW_BEFORE_MS))
    const timer = setTimeout(() => void renew().then(ok => { if (!ok) expireSession() }), delay(expiresAt))
    const visible = () => { if (document.visibilityState === 'visible' && expiresAt <= Date.now()) void renew().then(ok => { if (!ok) expireSession() }) }
    document.addEventListener('visibilitychange', visible)
    return () => { clearTimeout(renewTimer); clearTimeout(timer); document.removeEventListener('visibilitychange', visible) }
  }, [user, expiresAt, expireSession, renew])
  const updateDisplayName = useCallback((name: string, avatarUrl?: string) => {
    if (!tokenStorage.getToken()) { expireSession(); return }
    tokenStorage.updateDisplayName(name, avatarUrl)
    setUser(current => current ? { ...current, fullName: name, avatarUrl } : null)
  }, [expireSession])
  const value = useMemo<AuthContextValue>(() => ({ user, isAuthenticated: user !== null, login, logout, updateDisplayName, sessionExpired, dismissSessionExpired }), [user, login, logout, updateDisplayName, sessionExpired, dismissSessionExpired])
  return <AuthContext value={value}>{children}</AuthContext>
}
