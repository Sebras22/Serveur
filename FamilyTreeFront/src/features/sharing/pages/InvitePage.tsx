import ErrorPage from '@/shared/ui/ErrorPage'
import { Button } from '@mantine/core'
import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api, ApiError } from '@/shared/api/api'
import { useAuth } from '@/shared/auth/AuthContext'
import AppHeader from '@/shared/layout/AppHeader'
import { useI18n } from '@/shared/i18n/i18n'
import type { Role } from '@/interfaces/api/Role'

export default function InvitePage() {
  const { token = '' } = useParams()
  const { user } = useAuth()
  const { t } = useI18n()
  const navigate = useNavigate()
  const [preview, setPreview] = useState<{ treeName: string; email: string; role: Role } | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [previewFailed, setPreviewFailed] = useState(false)

  useEffect(() => {
    api
      .invitationPreview(token)
      .then(setPreview)
      .catch(() => setPreviewFailed(true))
  }, [token])

  const accept = async () => {
    setError(null)
    try {
      const { treeId } = await api.acceptInvitation(token)
      navigate(`/trees/${treeId}`, { replace: true })
    } catch (e) {
      setError(e instanceof ApiError ? e.message : t('common.error'))
    }
  }

  const from = `/invite/${token}`

  if (previewFailed) {
    return (
      <>
        <AppHeader />
        <ErrorPage status={404} text={t('err.inviteMissing')} />
      </>
    )
  }

  return (
    <>
      <AppHeader />
      <main className="auth-page">
        <div className="card auth-card">
          <h1>{t('invite.title')}</h1>
          {error && <div className="error">{error}</div>}
          {preview && (
            <>
              <p>{t('invite.text', { tree: preview.treeName, role: t(`role.${preview.role}`) })}</p>
              <p className="muted">{t('invite.for', { email: preview.email })}</p>
              {user ? (
                <Button onClick={accept}>
                  {t('invite.accept')}
                </Button>
              ) : (
                <div className="row">
                  <Button component={Link} to="/login" state={{ from }}>
                    {t('auth.login')}
                  </Button>
                  <Button variant="default" component={Link} to="/register" state={{ from }}>
                    {t('auth.register')}
                  </Button>
                </div>
              )}
            </>
          )}
        </div>
      </main>
    </>
  )
}
