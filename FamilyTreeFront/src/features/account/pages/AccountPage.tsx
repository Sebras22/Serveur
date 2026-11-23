import { Button, NativeSelect, PasswordInput, TextInput } from '@mantine/core'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api, ApiError, setAccessToken } from '@/shared/api/api'
import { useAuth } from '@/shared/auth/AuthContext'
import AppHeader from '@/shared/layout/AppHeader'
import { useDialogs } from '@/shared/ui/Dialogs'
import { useI18n } from '@/shared/i18n/i18n'

export default function AccountPage() {
  const { user, setUser, logout } = useAuth()
  const { t, lang, setLang } = useI18n()
  const { notice } = useDialogs()
  const [displayName, setDisplayName] = useState(user?.displayName ?? '')
  const [currentPassword, setCurrentPassword] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [confirmEmail, setConfirmEmail] = useState('')
  const [message, setMessage] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)

  if (!user) return null

  const run = async (fn: () => Promise<void>, ok?: string) => {
    setError(null)
    setMessage(null)
    try {
      await fn()
      if (ok) setMessage(ok)
    } catch (e) {
      setError(e instanceof ApiError ? e.message : t('common.error'))
    }
  }

  const saveProfile = (e: React.FormEvent) => {
    e.preventDefault()
    run(async () => setUser(await api.updateProfile(displayName.trim(), lang)), t('account.saved'))
  }

  const changePassword = (e: React.FormEvent) => {
    e.preventDefault()
    run(async () => {
      await api.changePassword(user.hasPassword ? currentPassword : null, newPassword)
      await notice(t('account.passwordChanged'))
      await logout()
    })
  }

  const deleteAccount = () =>
    run(async () => {
      await api.deleteAccount()
      setAccessToken(null)
      setUser(null)
    })

  return (
    <>
      <AppHeader />
      <main className="page narrow">
        <p>
          <Link to="/">← {t('common.back')}</Link>
        </p>
        <h1>{t('account.title')}</h1>
        {message && <div className="success">{message}</div>}
        {error && <div className="error">{error}</div>}

        <form className="card stack" onSubmit={saveProfile}>
          <h2>{t('account.profile')}</h2>
          <TextInput label={t('auth.email')} value={user.email} disabled />
          <TextInput label={t('auth.displayName')} value={displayName} onChange={(e) => setDisplayName(e.target.value)} required maxLength={120} />
          <NativeSelect label={t('common.language')} value={lang} onChange={(e) => setLang(e.target.value as 'fr' | 'en')}>
              <option value="fr">Français</option>
              <option value="en">English</option>
            </NativeSelect>
          <Button type="submit">
            {t('common.save')}
          </Button>
        </form>

        <form className="card stack" onSubmit={changePassword}>
          <h2>{t('account.password')}</h2>
          {user.hasPassword && (
            <PasswordInput label={t('account.currentPassword')} value={currentPassword} onChange={(e) => setCurrentPassword(e.target.value)} required autoComplete="current-password" />
          )}
          <PasswordInput label={<>{t('account.newPassword')}<small className="muted">{t('auth.passwordHint')}</small></>} value={newPassword} onChange={(e) => setNewPassword(e.target.value)} required minLength={8} autoComplete="new-password" />
          <Button variant="default" type="submit">{t('account.changePassword')}</Button>
        </form>

        <section className="card stack">
          <h2>{t('account.privacy')}</h2>
          <p className="muted">{t('account.privacyText')}</p>
          <div className="row">
            <Button variant="default" onClick={() => run(() => api.exportAccount())}>{t('account.export')}</Button>
            <Button variant="subtle" color="gray" component={Link} to="/privacy">
              {t('privacy.link')}
            </Button>
          </div>
        </section>

        <section className="card stack danger-zone">
          <h2>{t('account.deleteTitle')}</h2>
          <p>{t('account.deleteText')}</p>
          <TextInput label={t('account.deleteConfirm', { email: user.email })} value={confirmEmail} onChange={(e) => setConfirmEmail(e.target.value)} />
          <Button color="red" disabled={confirmEmail.trim().toLowerCase() !== user.email.toLowerCase()} onClick={deleteAccount}>
            {t('account.delete')}
          </Button>
        </section>
      </main>
    </>
  )
}
