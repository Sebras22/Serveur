import type { Person } from '@/interfaces/api/Person'
import type { TreeLinks } from '@/interfaces/api/TreeLinks'

export interface SharedTree {
  name: string
  persons: Person[]
  links: TreeLinks
}
