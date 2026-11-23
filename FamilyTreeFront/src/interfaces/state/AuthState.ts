import type { User } from '@/interfaces/api/User'

export interface AuthState {
  user: User | null
  loading: boolean
  login: (email: string, password: string) => Promise<void>
  register: (email: string, password: string, displayName: string, locale: string) => Promise<void>
  google: (credential: string, consent: boolean) => Promise<void>
  logout: () => Promise<void>
  setUser: (user: User | null) => void
}
