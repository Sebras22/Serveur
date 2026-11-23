import type { Role } from '@/interfaces/api/Role'

export interface MembersDialogProps {
  treeId: number
  role: Role
  onLeft: () => void
  onClose: () => void
}
