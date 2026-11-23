import { errorStatus } from '@/shared/api/errorStatus'
import ErrorPage from '@/shared/ui/ErrorPage'
import { Button, PasswordInput } from '@mantine/core'
import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { api, ApiError } from '@/shared/api/api'
import { useAuth } from '@/shared/auth/AuthContext'
import AppHeader from '@/shared/layout/AppHeader'
import TreeWorkspace from '@/features/trees/components/TreeWorkspace'
import { buildGraph } from '@/domain/graph'
import { useI18n } from '@/shared/i18n/i18n'
import type { SharedTree } from '@/interfaces/api/SharedTree'

export default function SharedPage() {
  const { token = '' } = useParams()
  const { t } = useI18n()
  const { user } = useAuth()
  const [data, setData] = useState<SharedTree | null>(null)
  const [needPassword, setNeedPassword] = useState(false)
  const [input, setInput] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [failure, setFailure] = useState<number | null>(null)
  const [loading, setLoading] = useState(true)

  const load = useCallback(
    async (pwd?: string) => {
      setLoading(true)
      setError(null)
      try {
        setData(await api.sharedTree(token, pwd))
        try {
          if (pwd) sessionStorage.setItem(`share:${token}`, pwd)
          else sessionStorage.removeItem(`share:${token}`)
        } catch {
        }
        setNeedPassword(false)
      } catch (e) {
        if (e instanceof ApiError && e.status === 401) setNeedPassword(true)
        else if (e instanceof ApiError && e.status === 403) {
          setNeedPassword(true)
          setError(t('shared.wrongPassword'))
        } else {
          setError(e instanceof ApiError ? e.message : t('common.error'))
          setFailure(errorStatus(e))
        }
      } finally {
        setLoading(false)
      }
    },
    [token, t],
  )

  useEffect(() => {
    load()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [token])

  const persons = useMemo(() => data?.persons ?? [], [data])
  const graph = useMemo(() => buildGraph(persons, data?.links ?? { parentChild: [], couples: [], relations: [] }), [persons, data])

  if (needPassword) {
    return (
      <>
        <AppHeader />
        <main className="auth-page">
          <form
            className="card auth-card"
            onSubmit={(e) => {
              e.preventDefault()
              load(input)
            }}
          >
            <h1>{t('shared.protected')}</h1>
            {error && <div className="error">{error}</div>}
            <PasswordInput label={t('share.password')} value={input} onChange={(e) => setInput(e.currentTarget.value)} required data-autofocus />
            <Button type="submit">{t('shared.open')}</Button>
          </form>
        </main>
      </>
    )
  }

  return (
    <div className="tree-page">
      <AppHeader>
        {!user && (
          <Button variant="subtle" color="gray" component={Link} to="/register">
            {t('shared.createOwn')}
          </Button>
        )}
      </AppHeader>
      {data && (
        <section className="showcase" style={{ backgroundImage: 'url(/images/golden.jpg)' }}>
          <div className="hero-shade" />
          <div className="showcase-text">
            <span className="chip">{t('shared.readOnly')}</span>
            <h1>{data.name}</h1>
            <p>{t('shared.subtitle', { n: data.persons.length })}</p>
          </div>
        </section>
      )}
      {failure != null && !loading && !data && <ErrorPage status={failure} text={failure === 404 ? t('err.sharedMissing') : undefined} />}
      {data && (
        <TreeWorkspace
          treeId={null}
          role={null}
          graph={graph}
          persons={persons}
          loading={loading}
          loadingMore={false}
          reload={async () => {}}
          personUrl={(id) => `/shared/${token}/persons/${id}`}
        />
      )}
      {!data && loading && <p className="muted pad">{t('common.loading')}</p>}
    </div>
  )
}
