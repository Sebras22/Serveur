import { ActionIcon, Button, NativeSelect, PasswordInput, TextInput } from '@mantine/core'
import { Copy } from 'lucide-react'
import { useCallback, useEffect, useState } from 'react'
import { api, ApiError } from '@/shared/api/api'
import { useAuth } from '@/shared/auth/AuthContext'
import { useI18n } from '@/shared/i18n/i18n'
import { useDialogs } from '@/shared/ui/Dialogs'
import Modal from '@/shared/ui/Modal'
import type { Invitation } from '@/interfaces/api/Invitation'
import type { Member } from '@/interfaces/api/Member'
import type { MembersDialogProps } from '@/interfaces/components/MembersDialogProps'
import type { Role } from '@/interfaces/api/Role'
import type { Share } from '@/interfaces/api/Share'
import type { ShareDialogProps } from '@/interfaces/components/ShareDialogProps'
import type { ShareMode } from '@/interfaces/api/ShareMode'

const errorText = (e: unknown, fallback: string) => (e instanceof ApiError ? e.message : fallback)

export function ShareDialog({ treeId, onClose }: ShareDialogProps) {
  const { t } = useI18n()
  const { confirm } = useDialogs()
  const [share, setShare] = useState<Share | null>(null)
  const [mode, setMode] = useState<ShareMode>('NONE')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [saved, setSaved] = useState(false)

  useEffect(() => {
    api
      .share(treeId)
      .then((s) => {
        setShare(s)
        setMode(s.mode)
      })
      .catch((e) => setError(errorText(e, t('common.error'))))
  }, [treeId, t])

  const save = async (e: React.FormEvent) => {
    e.preventDefault()
    setError(null)
    setSaved(false)
    try {
      setShare(await api.configureShare(treeId, mode, password))
      setPassword('')
      setSaved(true)
    } catch (err) {
      setError(errorText(err, t('common.error')))
    }
  }

  const regenerate = async () => {
    if (!(await confirm({ message: t('share.regenerateConfirm'), confirmLabel: t('share.regenerate'), danger: true }))) return
    try {
      setShare(await api.regenerateShare(treeId))
    } catch (err) {
      setError(errorText(err, t('common.error')))
    }
  }

  return (
    <Modal title={t('share.title')} onClose={onClose}>
      <form className="stack" onSubmit={save}>
        <p className="muted">{t('share.help')}</p>
        {error && <div className="error">{error}</div>}
        {saved && <div className="success">{t('account.saved')}</div>}
        <NativeSelect label={t('share.mode')} value={mode} onChange={(e) => setMode(e.target.value as ShareMode)}>
            <option value="NONE">{t('share.NONE')}</option>
            <option value="PUBLIC">{t('share.PUBLIC')}</option>
            <option value="PASSWORD">{t('share.PASSWORD')}</option>
          </NativeSelect>
        {mode === 'PASSWORD' && (
          <PasswordInput label={t('share.password')} value={password} minLength={6} onChange={(e) => setPassword(e.target.value)} placeholder={share?.mode === 'PASSWORD' ? t('share.keepPassword') : ''} autoComplete="new-password" />
        )}
        <p className="muted small">{t('share.privacyNote')}</p>
        <Button type="submit">
          {t('common.save')}
        </Button>
        {share?.url && (
          <div className="stack tight">
            <TextInput label={t('share.link')} readOnly value={share.url} onFocus={(e) => e.target.select()} />
            <div className="row">
              <Button variant="default" type="button" onClick={() => navigator.clipboard?.writeText(share.url!)}>
                {t('share.copy')}
              </Button>
              <Button variant="subtle" color="red" type="button" onClick={regenerate}>
                {t('share.regenerate')}
              </Button>
            </div>
          </div>
        )}
      </form>
    </Modal>
  )
}

export function MembersDialog({ treeId, role, onLeft, onClose }: MembersDialogProps) {
  const { t } = useI18n()
  const { confirm } = useDialogs()
  const { user } = useAuth()
  const isOwner = role === 'OWNER'
  const [members, setMembers] = useState<Member[]>([])
  const [invitations, setInvitations] = useState<Invitation[]>([])
  const [email, setEmail] = useState('')
  const [inviteRole, setInviteRole] = useState<Role>('EDITOR')
  const [lastLink, setLastLink] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)

  const load = useCallback(async () => {
    try {
      setMembers(await api.members(treeId))
      if (isOwner) setInvitations(await api.invitations(treeId))
    } catch (e) {
      setError(errorText(e, t('common.error')))
    }
  }, [treeId, isOwner, t])

  useEffect(() => {
    load()
  }, [load])

  const act = async (fn: () => Promise<unknown>) => {
    setError(null)
    try {
      await fn()
      await load()
    } catch (e) {
      setError(errorText(e, t('common.error')))
    }
  }

  const invite = (e: React.FormEvent) => {
    e.preventDefault()
    act(async () => {
      const created = await api.invite(treeId, email.trim(), inviteRole)
      setLastLink(created.link)
      setEmail('')
    })
  }

  return (
    <Modal title={t('members.title')} onClose={onClose} wide>
      <div className="stack">
        {error && <div className="error">{error}</div>}
        <ul className="links">
          {members.map((m) => (
            <li key={m.userId}>
              <span>
                <strong>{m.displayName}</strong> <span className="muted">{m.email}</span>
              </span>
              {isOwner ? (
                <NativeSelect size="xs" value={m.role} onChange={(e) => act(() => api.setMemberRole(treeId, m.userId, e.target.value as Role))}>
                  <option value="VIEWER">{t('role.VIEWER')}</option>
                  <option value="EDITOR">{t('role.EDITOR')}</option>
                  <option value="OWNER">{t('role.OWNER')}</option>
                </NativeSelect>
              ) : (
                <span className="muted">{t(`role.${m.role}`)}</span>
              )}
              {isOwner && m.userId !== user?.id && (
                <ActionIcon variant="subtle" color="red" size="lg" title={t('members.remove')} onClick={async () => (await confirm({ message: t('members.removeConfirm', { name: m.displayName }), confirmLabel: t('members.remove'), danger: true })) && act(() => api.removeMember(treeId, m.userId))}>
                  ×
                </ActionIcon>
              )}
            </li>
          ))}
        </ul>

        {!isOwner && user && (
          <Button variant="subtle" color="red"

            onClick={async () => {
              if (!(await confirm({ message: t('members.leaveConfirm'), confirmLabel: t('members.leave'), danger: true }))) return
              try {
                await api.removeMember(treeId, user.id)
                onLeft()
              } catch (e) {
                setError(errorText(e, t('common.error')))
              }
            }}
          >
            {t('members.leave')}
          </Button>
        )}

        {isOwner && (
          <>
            <h3>{t('members.invite')}</h3>
            <form className="row wrap" onSubmit={invite}>
              <TextInput type="email" required value={email} onChange={(e) => setEmail(e.target.value)} placeholder={t('auth.email')} />
              <NativeSelect value={inviteRole} onChange={(e) => setInviteRole(e.target.value as Role)}>
                <option value="VIEWER">{t('role.VIEWER')}</option>
                <option value="EDITOR">{t('role.EDITOR')}</option>
              </NativeSelect>
              <Button type="submit">
                {t('members.send')}
              </Button>
            </form>
            <p className="muted small">{t('members.inviteHelp')}</p>
            {lastLink && (
              <TextInput label={t('members.linkCreated')} readOnly value={lastLink} onFocus={(e) => e.target.select()} />
            )}
            {invitations.length > 0 && (
              <>
                <h3>{t('members.pending')}</h3>
                <ul className="links">
                  {invitations.map((i) => (
                    <li key={i.id}>
                      <span>
                        {i.email} <span className="muted">({t(`role.${i.role}`)})</span>
                      </span>
                      <ActionIcon variant="subtle" color="gray" size="lg" title={t('share.copy')} onClick={() => navigator.clipboard?.writeText(i.link)}>
                        <Copy size={14} />
                      </ActionIcon>
                      <ActionIcon variant="subtle" color="red" size="lg" title={t('common.delete')} onClick={() => act(() => api.cancelInvitation(treeId, i.id))}>
                        ×
                      </ActionIcon>
                    </li>
                  ))}
                </ul>
              </>
            )}
          </>
        )}
      </div>
    </Modal>
  )
}
