import { lazy, Suspense } from 'react'
import { Navigate, Route, Routes, useLocation } from 'react-router-dom'
import { useAuth } from '@/shared/auth/AuthContext'
import { useBrandStyling } from '@/shared/theme/design'
import { useI18n } from '@/shared/i18n/i18n'
import NotFoundPage from '@/features/errors/pages/NotFoundPage'
import AuthPage from '@/features/auth/pages/AuthPage'
import TreesPage from '@/features/trees/pages/TreesPage'
import RouteFallback from './RouteFallback'
import type { RequireAuthProps } from '@/interfaces/components/RequireAuthProps'
import type { WaitSessionProps } from '@/interfaces/components/WaitSessionProps'

const AccountPage = lazy(() => import('@/features/account/pages/AccountPage'))
const InvitePage = lazy(() => import('@/features/sharing/pages/InvitePage'))
const PersonPage = lazy(() => import('@/features/persons/pages/PersonPage').then((m) => ({ default: m.PersonPage })))
const SharedPersonPage = lazy(() => import('@/features/persons/pages/PersonPage').then((m) => ({ default: m.SharedPersonPage })))
const PrivacyPage = lazy(() => import('@/features/account/pages/PrivacyPage'))
const SharedPage = lazy(() => import('@/features/sharing/pages/SharedPage'))
const TreePage = lazy(() => import('@/features/trees/pages/TreePage'))

function RequireAuth({ children }: RequireAuthProps) {
  const { user, loading } = useAuth()
  const { t } = useI18n()
  const location = useLocation()
  if (loading) return <p className="muted pad">{t('common.loading')}</p>
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname }} />
  return children
}

function WaitSession({ children }: WaitSessionProps) {
  const { loading } = useAuth()
  const { t } = useI18n()
  return loading ? <p className="muted pad">{t('common.loading')}</p> : children
}

export default function App() {
  useBrandStyling()
  return (
    <Suspense fallback={<RouteFallback />}>
      <Routes>
        <Route path="/login" element={<AuthPage mode="login" />} />
        <Route path="/register" element={<AuthPage mode="register" />} />
        <Route path="/privacy" element={<PrivacyPage />} />
        <Route path="/shared/:token" element={<WaitSession><SharedPage /></WaitSession>} />
        <Route path="/shared/:token/persons/:personId" element={<WaitSession><SharedPersonPage /></WaitSession>} />
        <Route path="/invite/:token" element={<WaitSession><InvitePage /></WaitSession>} />
        <Route path="/" element={<RequireAuth><TreesPage /></RequireAuth>} />
        <Route path="/account" element={<RequireAuth><AccountPage /></RequireAuth>} />
        <Route path="/trees/:treeId" element={<RequireAuth><TreePage /></RequireAuth>} />
        <Route path="/trees/:treeId/persons/:personId" element={<RequireAuth><PersonPage /></RequireAuth>} />
        <Route path="*" element={<NotFoundPage />} />
      </Routes>
    </Suspense>
  )
}
