import { Button, Checkbox, PasswordInput, TextInput } from '@mantine/core'
import { useEffect, useState } from 'react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom'
import { api, ApiError } from '@/shared/api/api'
import { useAuth } from '@/shared/auth/AuthContext'
import GoogleButton from '@/features/auth/components/GoogleButton'
import HeaderControls from '@/shared/layout/HeaderControls'
import { BRAND_NAME, Logo } from '@/shared/theme/design'
import { useI18n } from '@/shared/i18n/i18n'
import type { AuthPageProps } from '@/interfaces/components/AuthPageProps'

export default function AuthPage({ mode }: AuthPageProps) {
  const { user, login, register, google } = useAuth()
  const { t, lang } = useI18n()
  const navigate = useNavigate()
  const location = useLocation()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [displayName, setDisplayName] = useState('')
  const [consent, setConsent] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const [googleClientId, setGoogleClientId] = useState<string | null>(null)
  const [googleReady, setGoogleReady] = useState(false)

  const from = (location.state as { from?: string } | null)?.from ?? '/'

  useEffect(() => {
    api
      .authConfig()
      .then((c) => {
        setGoogleClientId(c.googleEnabled ? c.googleClientId : null)
        setGoogleReady(true)
      })
      .catch(() => {
        setGoogleClientId(null)
        setGoogleReady(true)
      })
  }, [])

  if (user) return <Navigate to={from} replace />

  const submit = async (e: React.FormEvent) => {
    e.preventDefault()
    setError(null)
    setBusy(true)
    try {
      if (mode === 'login') await login(email, password)
      else await register(email, password, displayName, lang)
      navigate(from, { replace: true })
    } catch (err) {
      setError(err instanceof ApiError ? err.message : t('common.error'))
    } finally {
      setBusy(false)
    }
  }

  const onGoogle = async (credential: string) => {
    setError(null)
    if (mode === 'register' && !consent) {
      setError(t('auth.consentRequired'))
      return
    }
    try {
      await google(credential, consent)
      navigate(from, { replace: true })
    } catch (err) {
      setError(err instanceof ApiError ? err.message : t('common.error'))
    }
  }

  return (
    <div className="auth-split">
      <aside className="auth-hero" style={{ backgroundImage: 'url(/images/embrace.jpg)' }}>
        <div className="hero-shade" />
        <div className="hero-brand">
          <Logo size={30} />
          <span>{BRAND_NAME}</span>
        </div>
        <div className="hero-copy">
          <h2>{t('hero.title')}</h2>
          <p>{t('hero.text')}</p>
        </div>
        <small className="hero-credit">Photo : Ekaterina Shakharova / Unsplash</small>
      </aside>

      <main className="auth-panel">
        <div className="auth-controls">
          <HeaderControls />
        </div>
        <form className="auth-form" onSubmit={submit}>
          <h1>{mode === 'login' ? t('auth.loginTitle') : t('auth.registerTitle')}</h1>
          <p className="muted">{mode === 'login' ? t('auth.loginSub') : t('auth.registerSub')}</p>
          {error && <div className="error">{error}</div>}

          {mode === 'register' && (
            <TextInput label={t('auth.displayName')} value={displayName} onChange={(e) => setDisplayName(e.target.value)} required maxLength={120} autoComplete="name" />
          )}
          <TextInput label={t('auth.email')} type="email" value={email} onChange={(e) => setEmail(e.target.value)} required autoComplete="email" />
          <PasswordInput label={<>{t('auth.password')}{mode === 'register' && <small className="muted">{t('auth.passwordHint')}</small>}</>} value={password} onChange={(e) => setPassword(e.target.value)} required minLength={mode === 'register' ? 8 : undefined} autoComplete={mode === 'login' ? 'current-password' : 'new-password'} />

          {mode === 'register' && (
            <Checkbox label={<><span> {t('auth.consent')} <Link to="/privacy">{t('privacy.link')}</Link> </span></>} checked={consent} onChange={(e) => setConsent(e.target.checked)} required />
          )}

          <Button size="lg" type="submit" disabled={busy}>
            {mode === 'login' ? t('auth.login') : t('auth.register')}
          </Button>

          {googleReady && (
            <>
              <div className="separator">{t('auth.or')}</div>
              {googleClientId ? (
                <GoogleButton clientId={googleClientId} onCredential={onGoogle} />
              ) : (
                <>
                  <Button variant="default" size="lg" type="button" disabled>
                    {mode === 'login' ? t('auth.googleLogin') : t('auth.googleRegister')}
                  </Button>
                  <p className="muted center">{t('auth.googleUnavailable')}</p>
                </>
              )}
            </>
          )}

          <p className="muted center">
            {mode === 'login' ? (
              <>
                {t('auth.noAccount')} <Link to="/register" state={{ from }}>{t('auth.register')}</Link>
              </>
            ) : (
              <>
                {t('auth.haveAccount')} <Link to="/login" state={{ from }}>{t('auth.login')}</Link>
              </>
            )}
          </p>
        </form>
      </main>
    </div>
  )
}
