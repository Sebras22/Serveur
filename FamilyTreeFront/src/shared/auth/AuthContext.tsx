import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import { api, refreshSession, setAccessToken, setSessionLostHandler } from '@/shared/api/api'
import type { AuthResponse } from '@/interfaces/api/AuthResponse'
import type { AuthState } from '@/interfaces/state/AuthState'
import type { ChildrenProps } from '@/interfaces/components/ChildrenProps'
import type { User } from '@/interfaces/api/User'

const AuthContext = createContext<AuthState | null>(null)

export function AuthProvider({ children }: ChildrenProps) {
  const [user, setUser] = useState<User | null>(null)
  const [loading, setLoading] = useState(true)

  const open = useCallback((res: AuthResponse) => {
    setAccessToken(res.accessToken)
    setUser(res.user)
  }, [])

  useEffect(() => {
    setSessionLostHandler(() => setUser(null))
    let cancelled = false
    ;(async () => {
      if (await refreshSession()) {
        try {
          const me = await api.me()
          if (!cancelled) setUser(me)
        } catch {
        }
      }
      if (!cancelled) setLoading(false)
    })()
    return () => {
      cancelled = true
    }
  }, [])

  const value = useMemo<AuthState>(
    () => ({
      user,
      loading,
      setUser,
      login: async (email, password) => open(await api.login({ email, password })),
      register: async (email, password, displayName, locale) =>
        open(await api.register({ email, password, displayName, consent: true, locale })),
      google: async (credential, consent) => open(await api.google(credential, consent)),
      logout: async () => {
        try {
          await api.logout()
        } finally {
          setAccessToken(null)
          setUser(null)
        }
      },
    }),
    [user, loading, open],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth(): AuthState {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth doit être utilisé dans AuthProvider')
  return ctx
}
