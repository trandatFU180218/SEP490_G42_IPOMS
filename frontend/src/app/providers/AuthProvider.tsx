import { useQueryClient } from '@tanstack/react-query'
import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import { AuthContext } from '@/hooks/useAuth'
import { AUTH_EXPIRED_EVENT } from '@/services/apiClient'
import { tokenStorage } from '@/services/tokenStorage'
import type { AuthContextValue, AuthUser, LoginResponse } from '@/types/auth'

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient()
  const [user, setUser] = useState<AuthUser | null>(() => tokenStorage.getToken() ? tokenStorage.getUser() : null)
  const [expiresAt, setExpiresAt] = useState(() => tokenStorage.getExpiresAt())
  const login = useCallback((response: LoginResponse) => {
    queryClient.clear()
    tokenStorage.save(response.accessToken, response.user, response.expiresIn)
    setExpiresAt(Date.now() + response.expiresIn * 1000)
    setUser(response.user)
  }, [queryClient])
  const logout = useCallback(() => {
    tokenStorage.clear(); queryClient.clear(); setUser(null); setExpiresAt(0)
  }, [queryClient])
  useEffect(() => {
    window.addEventListener(AUTH_EXPIRED_EVENT, logout)
    const sync = () => {
      if (!tokenStorage.getToken()) { logout(); return }
      setUser(tokenStorage.getUser()); setExpiresAt(tokenStorage.getExpiresAt()); queryClient.clear()
    }
    window.addEventListener('storage', sync)
    return () => { window.removeEventListener(AUTH_EXPIRED_EVENT, logout); window.removeEventListener('storage', sync) }
  }, [logout, queryClient])
  useEffect(() => {
    if (!user) return
    const delay = expiresAt - Date.now()
    const timer = setTimeout(logout, Math.min(Math.max(delay, 0), 2147483647))
    return () => clearTimeout(timer)
  }, [user, expiresAt, logout])
  const value = useMemo<AuthContextValue>(() => ({ user, isAuthenticated: user !== null, login, logout }), [user, login, logout])
  return <AuthContext value={value}>{children}</AuthContext>
}
