import { createContext, useContext } from 'react'
import type { AuthContextValue } from '@/types/auth'

/** Provided by app/providers/AuthProvider; lives in the shared layer so features and layouts can read it. */
export const AuthContext = createContext<AuthContextValue | null>(null)

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext)
  if (!context) {
    throw new Error('useAuth must be used inside <AuthProvider>')
  }
  return context
}
