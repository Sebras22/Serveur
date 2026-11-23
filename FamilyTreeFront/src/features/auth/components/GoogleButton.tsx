import { useEffect, useRef } from 'react'
import { useI18n } from '@/shared/i18n/i18n'
import type { GoogleButtonProps } from '@/interfaces/components/GoogleButtonProps'

const SCRIPT = 'https://accounts.google.com/gsi/client'

function loadScript(): Promise<void> {
  return new Promise((resolve, reject) => {
    if (window.google) return resolve()
    const existing = document.querySelector<HTMLScriptElement>(`script[src="${SCRIPT}"]`)
    const script = existing ?? document.createElement('script')
    script.addEventListener('load', () => resolve())
    script.addEventListener('error', () => reject(new Error('Google script failed')))
    if (!existing) {
      script.src = SCRIPT
      script.async = true
      document.head.appendChild(script)
    }
  })
}

export default function GoogleButton({ clientId, onCredential }: GoogleButtonProps) {
  const ref = useRef<HTMLDivElement>(null)
  const callback = useRef(onCredential)
  const { lang } = useI18n()
  useEffect(() => {
    callback.current = onCredential
  }, [onCredential])

  useEffect(() => {
    let cancelled = false
    loadScript()
      .then(() => {
        if (cancelled || !ref.current || !window.google) return
        window.google.accounts.id.initialize({
          client_id: clientId,
          callback: (r) => callback.current(r.credential),
        })
        window.google.accounts.id.renderButton(ref.current, { theme: 'outline', size: 'large', width: 280, locale: lang })
      })
      .catch(() => {
      })
    return () => {
      cancelled = true
    }
  }, [clientId, lang])

  return <div ref={ref} className="google-button" />
}
