import { Button } from '@mantine/core'
import { Link } from 'react-router-dom'
import { useAuth } from '@/shared/auth/AuthContext'
import { BRAND_NAME, Logo } from '@/shared/theme/design'
import { useI18n } from '@/shared/i18n/i18n'
import HeaderControls from './HeaderControls'
import type { AppHeaderProps } from '@/interfaces/components/AppHeaderProps'

export default function AppHeader({ children }: AppHeaderProps) {
  const { user, logout } = useAuth()
  const { t } = useI18n()

  return (
    <header className="app-header">
      <Link to="/" className="brand">
        <Logo size={26} /> <span>{BRAND_NAME}</span>
      </Link>
      <div className="header-extra">{children}</div>
      <div className="header-actions">
        <HeaderControls />
        {user && (
          <>
            <Button variant="subtle" color="gray" component={Link} to="/account">
              {user.displayName}
            </Button>
            <Button variant="subtle" color="gray" onClick={() => logout()}>
              {t('auth.logout')}
            </Button>
          </>
        )}
      </div>
    </header>
  )
}
