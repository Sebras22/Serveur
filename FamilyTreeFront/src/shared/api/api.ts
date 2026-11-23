import type { AuthResponse } from '@/interfaces/api/AuthResponse'
import type { CommentItem } from '@/interfaces/api/CommentItem'
import type { Couple } from '@/interfaces/api/Couple'
import type { CoupleInput } from '@/interfaces/api/CoupleInput'
import type { DuplicateGroup } from '@/interfaces/api/DuplicateGroup'
import type { HistoryItem } from '@/interfaces/api/HistoryItem'
import type { Invitation } from '@/interfaces/api/Invitation'
import type { LinkType } from '@/interfaces/api/LinkType'
import type { Member } from '@/interfaces/api/Member'
import type { Page } from '@/interfaces/api/Page'
import type { ParentLink } from '@/interfaces/api/ParentLink'
import type { Person } from '@/interfaces/api/Person'
import type { PersonInput } from '@/interfaces/api/PersonInput'
import type { Relation } from '@/interfaces/api/Relation'
import type { RelationType } from '@/interfaces/api/RelationType'
import type { Role } from '@/interfaces/api/Role'
import type { Share } from '@/interfaces/api/Share'
import type { ShareMode } from '@/interfaces/api/ShareMode'
import type { SharedTree } from '@/interfaces/api/SharedTree'
import type { Tree } from '@/interfaces/api/Tree'
import type { TreeLinks } from '@/interfaces/api/TreeLinks'
import type { User } from '@/interfaces/api/User'


export class ApiError extends Error {
  status: number
  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

let accessToken: string | null = null
let refreshing: Promise<boolean> | null = null
let onSessionLost: () => void = () => {}

export const setAccessToken = (token: string | null) => {
  accessToken = token
}
export const setSessionLostHandler = (handler: () => void) => {
  onSessionLost = handler
}

async function parseError(res: Response): Promise<ApiError> {
  let message = `${res.status} ${res.statusText}`
  try {
    const body = await res.json()
    if (body?.message) message = body.message
  } catch {
  }
  return new ApiError(res.status, message)
}

export function refreshSession(): Promise<boolean> {
  if (!refreshing) {
    refreshing = fetch('/api/auth/refresh', { method: 'POST' })
      .then(async (res) => {
        if (!res.ok) return false
        const data: AuthResponse = await res.json()
        accessToken = data.accessToken
        return true
      })
      .catch(() => false)
      .finally(() => {
        refreshing = null
      })
  }
  return refreshing
}

async function send(path: string, init: RequestInit, auth: boolean, retry = true): Promise<Response> {
  const headers = new Headers(init.headers)
  if (auth && accessToken) headers.set('Authorization', `Bearer ${accessToken}`)
  const res = await fetch(`/api${path}`, { ...init, headers })
  if (res.status === 401 && auth && retry) {
    if (await refreshSession()) return send(path, init, auth, false)
    accessToken = null
    onSessionLost()
  }
  return res
}

async function request<T>(path: string, init: RequestInit = {}, auth = true): Promise<T> {
  const headers = new Headers(init.headers)
  if (init.body && !(init.body instanceof FormData)) headers.set('Content-Type', 'application/json')
  const res = await send(path, { ...init, headers }, auth)
  if (!res.ok) throw await parseError(res)
  if (res.status === 204) return undefined as T
  return res.json()
}

const json = (method: string, body?: unknown): RequestInit => ({
  method,
  body: body === undefined ? undefined : JSON.stringify(body),
})

async function blob(path: string): Promise<Blob> {
  const res = await send(path, {}, true)
  if (!res.ok) throw await parseError(res)
  return res.blob()
}

async function download(path: string, filename: string) {
  const data = await blob(path)
  const url = URL.createObjectURL(data)
  const a = document.createElement('a')
  a.href = url
  a.download = filename
  a.click()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}

const form = (file: File) => {
  const data = new FormData()
  data.append('file', file)
  return data
}

export const api = {
  authConfig: () => request<{ googleEnabled: boolean; googleClientId: string }>('/auth/config', {}, false),
  register: (b: { email: string; password: string; displayName: string; consent: boolean; locale: string }) =>
    request<AuthResponse>('/auth/register', json('POST', b), false),
  login: (b: { email: string; password: string }) => request<AuthResponse>('/auth/login', json('POST', b), false),
  google: (credential: string, consent: boolean) =>
    request<AuthResponse>('/auth/google', json('POST', { credential, consent }), false),
  logout: () => request<void>('/auth/logout', { method: 'POST' }, false),

  me: () => request<User>('/me'),
  updateProfile: (displayName: string, locale: string) => request<User>('/me', json('PUT', { displayName, locale })),
  changePassword: (currentPassword: string | null, newPassword: string) =>
    request<void>('/me/password', json('POST', { currentPassword, newPassword })),
  exportAccount: () => download('/me/export', 'familytree-export.json'),
  deleteAccount: () => request<void>('/me', { method: 'DELETE' }),

  listTrees: () => request<Tree[]>('/trees'),
  createTree: (name: string) => request<Tree>('/trees', json('POST', { name })),
  renameTree: (id: number, name: string) => request<Tree>(`/trees/${id}`, json('PUT', { name })),
  deleteTree: (id: number) => request<void>(`/trees/${id}`, { method: 'DELETE' }),
  setSelf: (id: number, personId: number | null) => request<Tree>(`/trees/${id}/me`, json('PUT', { personId })),
  importGedcom: (file: File, name: string) =>
    request<{ treeId: number; persons: number; couples: number; parentLinks: number }>(
      `/trees/import?name=${encodeURIComponent(name)}`,
      { method: 'POST', body: form(file) },
    ),
  exportGedcom: (id: number, name: string) => download(`/trees/${id}/gedcom`, `${name}.ged`),

  listPersons: (treeId: number, page: number, size = 500) =>
    request<Page<Person>>(`/trees/${treeId}/persons?page=${page}&size=${size}`),
  searchPersons: (treeId: number, q: string) =>
    request<Person[]>(`/trees/${treeId}/persons/search?q=${encodeURIComponent(q)}`),
  createPerson: (treeId: number, p: PersonInput) => request<Person>(`/trees/${treeId}/persons`, json('POST', p)),
  createPersons: (treeId: number, persons: PersonInput[]) =>
    request<Person[]>(`/trees/${treeId}/persons/bulk`, json('POST', { persons })),
  updatePerson: (id: number, p: PersonInput) => request<Person>(`/persons/${id}`, json('PUT', p)),
  deletePerson: (id: number) => request<void>(`/persons/${id}`, { method: 'DELETE' }),
  deletePersons: (treeId: number, ids: number[]) =>
    request<void>(`/trees/${treeId}/persons/bulk-delete`, json('POST', { ids })),
  restorePerson: (id: number) => request<Person>(`/persons/${id}/restore`, { method: 'POST' }),
  purgePerson: (id: number) => request<void>(`/persons/${id}/purge`, { method: 'DELETE' }),
  mergePersons: (keepId: number, removeId: number) =>
    request<Person>(`/persons/${keepId}/merge/${removeId}`, { method: 'POST' }),
  trash: (treeId: number) => request<Person[]>(`/trees/${treeId}/trash`),
  emptyTrash: (treeId: number) => request<void>(`/trees/${treeId}/trash`, { method: 'DELETE' }),
  duplicates: (treeId: number) => request<DuplicateGroup[]>(`/trees/${treeId}/duplicates`),
  history: (treeId: number) => request<HistoryItem[]>(`/trees/${treeId}/history`),


  links: (treeId: number) => request<TreeLinks>(`/trees/${treeId}/links`),
  addParentLink: (treeId: number, parentId: number, childId: number, linkType: LinkType) =>
    request<ParentLink>(`/trees/${treeId}/parent-links`, json('POST', { parentId, childId, linkType })),
  updateParentLink: (treeId: number, id: number, linkType: LinkType) =>
    request<ParentLink>(`/trees/${treeId}/parent-links/${id}`, json('PUT', { linkType })),
  deleteParentLink: (treeId: number, id: number) =>
    request<void>(`/trees/${treeId}/parent-links/${id}`, { method: 'DELETE' }),
  addCouple: (treeId: number, c: CoupleInput) => request<Couple>(`/trees/${treeId}/couples`, json('POST', c)),
  updateCouple: (treeId: number, id: number, c: CoupleInput) =>
    request<Couple>(`/trees/${treeId}/couples/${id}`, json('PUT', c)),
  deleteCouple: (treeId: number, id: number) => request<void>(`/trees/${treeId}/couples/${id}`, { method: 'DELETE' }),
  addRelation: (treeId: number, personId: number, relatedId: number, type: RelationType, note: string | null) =>
    request<Relation>(`/trees/${treeId}/relations`, json('POST', { personId, relatedId, type, note })),
  deleteRelation: (treeId: number, id: number) =>
    request<void>(`/trees/${treeId}/relations/${id}`, { method: 'DELETE' }),

  comments: (personId: number) => request<CommentItem[]>(`/persons/${personId}/comments`),
  addComment: (personId: number, content: string) =>
    request<CommentItem>(`/persons/${personId}/comments`, json('POST', { content })),
  deleteComment: (personId: number, id: number) =>
    request<void>(`/persons/${personId}/comments/${id}`, { method: 'DELETE' }),

  share: (treeId: number) => request<Share>(`/trees/${treeId}/share`),
  configureShare: (treeId: number, mode: ShareMode, password?: string) =>
    request<Share>(`/trees/${treeId}/share`, json('PUT', { mode, password: password || null })),
  regenerateShare: (treeId: number) => request<Share>(`/trees/${treeId}/share/regenerate`, { method: 'POST' }),
  members: (treeId: number) => request<Member[]>(`/trees/${treeId}/members`),
  setMemberRole: (treeId: number, userId: number, role: Role) =>
    request<void>(`/trees/${treeId}/members/${userId}`, json('PATCH', { role })),
  removeMember: (treeId: number, userId: number) =>
    request<void>(`/trees/${treeId}/members/${userId}`, { method: 'DELETE' }),
  invitations: (treeId: number) => request<Invitation[]>(`/trees/${treeId}/invitations`),
  invite: (treeId: number, email: string, role: Role) =>
    request<Invitation>(`/trees/${treeId}/invitations`, json('POST', { email, role })),
  cancelInvitation: (treeId: number, id: number) =>
    request<void>(`/trees/${treeId}/invitations/${id}`, { method: 'DELETE' }),
  invitationPreview: (token: string) =>
    request<{ treeName: string; email: string; role: Role }>(`/invitations/${token}/preview`, {}, false),
  acceptInvitation: (token: string) => request<{ treeId: number }>(`/invitations/${token}/accept`, { method: 'POST' }),

  sharedTree: (token: string, password?: string) =>
    request<SharedTree>(
      `/shared/${token}`,
      { headers: password ? { 'X-Share-Password': password } : undefined },
      false,
    ),
}
