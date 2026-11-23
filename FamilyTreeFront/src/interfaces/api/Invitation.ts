import type { Role } from '@/interfaces/api/Role'

export interface Invitation {
  id: number
  email: string
  role: Role
  expiresAt: string
  link: string
}
