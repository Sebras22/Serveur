import type { Role } from '@/interfaces/api/Role'
import type { ShareMode } from '@/interfaces/api/ShareMode'

export interface Tree {
  id: number
  name: string
  role: Role
  shareMode: ShareMode
  personCount: number
  selfPersonId: number | null
}
