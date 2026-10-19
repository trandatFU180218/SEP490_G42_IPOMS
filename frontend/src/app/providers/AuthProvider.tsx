import { useQueryClient } from '@tanstack/react-query'
import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import { AuthContext } from '@/hooks/useAuth'
import { AUTH_EXPIRED_EVENT } from '@/services/apiClient'
import { tokenStorage } from '@/services/tokenStorage'
import type { AuthContextValue, AuthUser, LoginResponse } from '@/types/auth'

/** Holds the logged-in user; restored from storage on reload, cleared on logout or 401. */
export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient()
  const [user, setUser] = useState<AuthUser | null>(() => (tokenStorage.getToken() ? tokenStorage.getUser() : null))

  const login = useCallback((response: LoginResponse) => {
    tokenStorage.save(response.accessToken, response.user)
    setUser(response.user)
  }, [])

  const logout = useCallback(() => {
    tokenStorage.clear()
    queryClient.clear()
    setUser(null)
  }, [queryClient])

  useEffect(() => {
    window.addEventListener(AUTH_EXPIRED_EVENT, logout)
    return () => window.removeEventListener(AUTH_EXPIRED_EVENT, logout)
  }, [logout])

  const value = useMemo<AuthContextValue>(
    () => ({ user, isAuthenticated: user !== null, login, logout }),
    [user, login, logout],
  )

  return <AuthContext value={value}>{children}</AuthContext>
}
