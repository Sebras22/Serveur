import type { Role } from '@/interfaces/api/Role'

export interface Member {
  userId: number
  email: string
  displayName: string
  role: Role
}
