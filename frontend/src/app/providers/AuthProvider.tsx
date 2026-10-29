import { LOCAL_AUTH, isLocalAuthToken } from '@/constants/authFlow'
import { authApi } from '@/features/auth/api/authApi'
import { localAuthRepository } from '@/features/auth/data/localAuthRepository'
import { useQueryClient } from '@tanstack/react-query'
import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import { AuthContext } from '@/hooks/useAuth'
import { AUTH_EXPIRED_EVENT } from '@/services/apiClient'
import { tokenStorage } from '@/services/tokenStorage'
import type { AuthContextValue, AuthUser, LoginResponse } from '@/types/auth'

/** Holds the logged-in user; restored from storage on reload, cleared on logout or 401. */
export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient()
  const [user, setUser] = useState<AuthUser | null>(() => {
    const token = tokenStorage.getToken()
    if (!token) return null
    if (isLocalAuthToken(token) !== LOCAL_AUTH) { tokenStorage.clear(); return null }
    return tokenStorage.getUser()
  })

  const login = useCallback((response: LoginResponse) => {
    tokenStorage.save(response.accessToken, response.user)
    setUser(response.user)
  }, [])

  const logout = useCallback(() => {
    if (isLocalAuthToken(tokenStorage.getToken())) { try { localAuthRepository.logout() } catch { /* Session still clears if storage is unavailable. */ } }
    tokenStorage.clear()
    queryClient.clear()
    setUser(null)
  }, [queryClient])

  useEffect(() => {
    window.addEventListener(AUTH_EXPIRED_EVENT, logout)
    return () => window.removeEventListener(AUTH_EXPIRED_EVENT, logout)
  }, [logout, user?.id])

  useEffect(() => {
    if (!LOCAL_AUTH || !isLocalAuthToken(tokenStorage.getToken())) return
    let active = true
    const restore = () => { void authApi.me().then(restored => { if (active) setUser(restored) }).catch(() => { if (active) logout() }) }
    const sync = (event: StorageEvent) => { if (event.key === 'ipoms.authDatabase.v1') restore() }
    restore(); window.addEventListener('storage', sync)
    return () => { active = false; window.removeEventListener('storage', sync) }
  }, [logout, user?.id])

  const value = useMemo<AuthContextValue>(
    () => ({ user, isAuthenticated: user !== null, login, logout }),
    [user, login, logout],
  )

  return <AuthContext value={value}>{children}</AuthContext>
}
