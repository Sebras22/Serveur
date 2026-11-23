import type { ShareMode } from '@/interfaces/api/ShareMode'

export interface Share {
  mode: ShareMode
  token: string | null
  url: string | null
}
