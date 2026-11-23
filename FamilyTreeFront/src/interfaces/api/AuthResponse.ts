import type { User } from '@/interfaces/api/User'

export interface AuthResponse {
  accessToken: string
  expiresIn: number
  user: User
}
